package com.path.player.studio

import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OS 6.0 Phase 5 — tolerant backup decode.
 *
 * Authored with the phase and deliberately **not executed** in this increment: the user
 * deferred every Gradle task, test, lint and device check until the complete OS 6.0 build.
 */
class BackupCodecReportingTest {

    private fun entry(uri: String, playedAt: Long = 1L) =
        BackupHistoryEntry(uri, "Name $uri", 10L, 20L, playedAt)

    private fun backup(
        history: List<BackupHistoryEntry> = emptyList(),
        collections: List<SmartCollection> = emptyList(),
        transcripts: List<BackupTranscript> = emptyList()
    ) = OsBackup(
        createdAtMs = 1L,
        appVersion = "4.1.0",
        history = history,
        collections = collections,
        transcripts = transcripts
    )

    /** Re-signs an edited document exactly like [BackupCodec.encode] does. */
    private fun reSign(root: JSONObject): String {
        root.remove("checksum")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonicalJson(root).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        root.put("checksum", digest)
        return root.toString()
    }

    private fun canonicalJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { key ->
            JSONObject.quote(key) + ":" + canonicalJson(value.get(key))
        }
        is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { index ->
            canonicalJson(value.get(index))
        }
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> JSONObject.quote(value.toString())
    }

    @Test
    fun `a malformed record is skipped while valid records are kept`() {
        val encoded = BackupCodec.encode(
            backup(history = listOf(entry("content://video/a"), entry("content://video/b")))
        )
        val root = JSONObject(encoded)
        val history = root.getJSONArray("history")
        val broken = JSONObject(history.getJSONObject(0).toString())
        broken.remove("uri")
        history.put(0, broken)

        val report = BackupCodec.decodeReporting(reSign(root))

        assertEquals(listOf("content://video/b"), report.backup.history.map { it.uri })
        assertTrue(report.hasSkipped)
        assertEquals(1, report.skipped.size)
        assertEquals(BackupSection.HISTORY, report.skipped.single().section)
        assertEquals(0, report.skipped.single().index)
        assertEquals(BackupSkipReason.MISSING_URI, report.skipped.single().reason)
    }

    @Test
    fun `strict decode still rejects the same malformed record`() {
        val encoded = BackupCodec.encode(backup(history = listOf(entry("content://video/a"))))
        val root = JSONObject(encoded)
        val broken = JSONObject(root.getJSONArray("history").getJSONObject(0).toString())
        broken.remove("uri")
        root.getJSONArray("history").put(0, broken)

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(reSign(root))
        }
    }

    @Test
    fun `an unknown collection rule is reported with its own reason`() {
        val encoded = BackupCodec.encode(
            backup(
                collections = listOf(
                    SmartCollection("c1", "Favorites", SmartCollectionRule.FAVORITES)
                )
            )
        )
        val root = JSONObject(encoded)
        root.getJSONArray("collections").getJSONObject(0).put("rule", "NOT_A_RULE")

        val report = BackupCodec.decodeReporting(reSign(root))

        assertTrue(report.backup.collections.isEmpty())
        assertEquals(BackupSkipReason.UNKNOWN_RULE, report.skipped.single().reason)
        assertEquals(BackupSection.COLLECTIONS, report.skipped.single().section)
    }

    @Test
    fun `a transcript with an invalid cue is skipped whole instead of partially restored`() {
        val encoded = BackupCodec.encode(
            backup(
                transcripts = listOf(
                    BackupTranscript(
                        mediaUri = "content://video/t",
                        languageTag = "fa",
                        source = TranscriptSource.IMPORTED,
                        updatedAtMs = 1L,
                        cues = listOf(TranscriptCue(0L, 1_000L, "یک"), TranscriptCue(1_000L, 2_000L, "دو"))
                    )
                )
            )
        )
        val root = JSONObject(encoded)
        root.getJSONArray("transcripts").getJSONObject(0).getJSONArray("cues").put(1, "not-a-cue")

        val report = BackupCodec.decodeReporting(reSign(root))

        assertTrue(report.backup.transcripts.isEmpty())
        assertEquals(BackupSection.TRANSCRIPTS, report.skipped.single().section)
        assertEquals(BackupSkipReason.INVALID_RECORD, report.skipped.single().reason)
    }

    @Test
    fun `a transcript without a media uri is reported as missing uri`() {
        val encoded = BackupCodec.encode(
            backup(
                transcripts = listOf(
                    BackupTranscript(
                        mediaUri = "content://video/t",
                        languageTag = "fa",
                        source = TranscriptSource.IMPORTED,
                        updatedAtMs = 1L,
                        cues = listOf(TranscriptCue(0L, 10L, "x"))
                    )
                )
            )
        )
        val root = JSONObject(encoded)
        val transcript = JSONObject(root.getJSONArray("transcripts").getJSONObject(0).toString())
        transcript.remove("mediaUri")
        root.getJSONArray("transcripts").put(0, transcript)

        val report = BackupCodec.decodeReporting(reSign(root))

        assertTrue(report.backup.transcripts.isEmpty())
        assertEquals(BackupSkipReason.MISSING_URI, report.skipped.single().reason)
    }

    @Test
    fun `a checksum or schema violation rejects the whole file even in reporting mode`() {
        val encoded = BackupCodec.encode(backup(history = listOf(entry("content://video/a"))))

        val tampered = encoded.replace("content://video/a", "content://video/z")
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decodeReporting(tampered)
        }

        val wrongSchema = JSONObject(encoded).put("schemaVersion", 99)
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decodeReporting(reSign(wrongSchema))
        }
    }

    @Test
    fun `a section over its limit rejects the whole file instead of silently truncating`() {
        val encoded = BackupCodec.encode(
            backup(history = (0 until 1_000).map { entry("content://video/$it") })
        )
        val root = JSONObject(encoded)
        val history = root.getJSONArray("history")
        history.put(history.getJSONObject(0))

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decodeReporting(reSign(root))
        }
    }

    @Test
    fun `a clean round trip reports nothing skipped`() {
        val report = BackupCodec.decodeReporting(
            BackupCodec.encode(
                backup(
                    history = listOf(entry("content://video/a")),
                    collections = listOf(
                        SmartCollection("c1", "Movies", SmartCollectionRule.MOVIES)
                    )
                )
            )
        )

        assertFalse(report.hasSkipped)
        assertEquals(1, report.backup.history.size)
        assertEquals(1, report.backup.collections.size)
        assertEquals(0, report.skippedIn(BackupSection.HISTORY))
    }

    @Test
    fun `a non-object record is skipped and counted`() {
        val encoded = BackupCodec.encode(backup(history = listOf(entry("content://video/a"))))
        val root = JSONObject(encoded)
        root.getJSONArray("history").put("not-an-object")

        val report = BackupCodec.decodeReporting(reSign(root))

        assertEquals(1, report.backup.history.size)
        assertEquals(BackupSkipReason.INVALID_RECORD, report.skipped.single().reason)
    }

    @Test
    fun `skipped records carry only a section, an index and a reason code`() {
        val encoded = BackupCodec.encode(backup(history = listOf(entry("content://video/secret-path"))))
        val root = JSONObject(encoded)
        val broken = JSONObject(root.getJSONArray("history").getJSONObject(0).toString())
        broken.remove("uri")
        root.getJSONArray("history").put(0, broken)

        val report = BackupCodec.decodeReporting(reSign(root))

        val skipped = report.skipped.single()
        assertFalse(skipped.toString().contains("secret-path"))
        assertEquals(BackupSkipReason.MISSING_URI, skipped.reason)
        assertEquals(0, skipped.index)
    }
}
