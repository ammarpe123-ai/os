package com.path.player.library

import com.path.player.studio.StudioStore
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import com.path.player.testutil.FakeSharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Phase 2 makes no persisted-schema change: series grouping and the media-intelligence index are
 * pure runtime derivations. This test records that decision by proving the *existing* persisted
 * shapes still load without a destructive reset — legacy transcript JSON, unknown fields, malformed
 * files, and vault rows all behave as before.
 */
class LibraryMigrationTest {

    private fun newStore(directory: File = Files.createTempDirectory("library-migration").toFile()) =
        StudioStore(FakeSharedPreferences(), directory)

    private fun legacyTranscriptJson(
        mediaUri: String,
        vararg cues: Pair<Long, String>,
        extra: JSONObject.() -> Unit = {}
    ): String = JSONObject().apply {
        put("mediaUri", mediaUri)
        put("languageTag", "fa")
        put("source", "LOCAL_ASR")
        put("updatedAtMs", 1_000L)
        put(
            "cues",
            JSONArray().apply {
                cues.forEach { (start, text) ->
                    put(
                        JSONObject().apply {
                            put("startMs", start)
                            put("endMs", start + 1_000L)
                            put("text", text)
                        }
                    )
                }
            }
        )
        extra()
    }.toString()

    @Test
    fun `legacy transcript without provenance fields still loads`() {
        val directory = Files.createTempDirectory("library-migration").toFile()
        File(directory, "legacy.json").writeText(legacyTranscriptJson("content://legacy", 0L to "سلام"))
        val store = newStore(directory)

        val transcript = store.transcripts().getValue("content://legacy")

        assertEquals("fa", transcript.languageTag)
        assertEquals(TranscriptSource.LOCAL_ASR, transcript.source)
        assertEquals(1, transcript.cues.size)
        assertEquals("سلام", transcript.cues.single().text)
        assertNull(transcript.cues.single().sourceText)
        assertNull(transcript.providerId)
        assertNull(transcript.detectionEvidence)
    }

    @Test
    fun `unknown forward-compatible fields are ignored instead of failing`() {
        val directory = Files.createTempDirectory("library-migration").toFile()
        File(directory, "forward.json").writeText(
            legacyTranscriptJson("content://forward", 0L to "متن") {
                put("futureField", "ignored")
                put("schemaVersion", 99)
            }
        )
        val store = newStore(directory)

        assertEquals(1, store.transcripts().size)
        assertEquals("متن", store.transcripts().getValue("content://forward").cues.single().text)
    }

    @Test
    fun `malformed file is skipped without deleting good transcripts`() {
        val directory = Files.createTempDirectory("library-migration").toFile()
        val good = File(directory, "good.json").apply {
            writeText(legacyTranscriptJson("content://good", 0L to "خوب"))
        }
        File(directory, "broken.json").writeText("{ this is not json")
        val store = newStore(directory)

        val loaded = store.transcripts()

        assertEquals(setOf("content://good"), loaded.keys)
        // No destructive reset: the good file is untouched and still parses on a second read.
        assertTrue(good.isFile)
        assertEquals("خوب", store.transcripts().getValue("content://good").cues.single().text)
    }

    @Test
    fun `vault transcript files are never loaded from plaintext storage`() {
        val directory = Files.createTempDirectory("library-migration").toFile()
        File(directory, "vault.json").writeText(legacyTranscriptJson("osvault://secret", 0L to "راز"))
        File(directory, "plain.json").writeText(legacyTranscriptJson("content://plain", 0L to "عمومی"))
        val store = newStore(directory)

        val loaded = store.transcripts()

        assertFalse(loaded.containsKey("osvault://secret"))
        assertTrue(loaded.containsKey("content://plain"))
    }

    @Test
    fun `unsupported source enum falls back to imported`() {
        val directory = Files.createTempDirectory("library-migration").toFile()
        File(directory, "source.json").writeText(
            JSONObject().apply {
                put("mediaUri", "content://src")
                put("languageTag", "en")
                put("source", "FROM_THE_FUTURE")
                put("updatedAtMs", 1L)
                put("cues", JSONArray())
            }.toString()
        )
        val store = newStore(directory)

        assertEquals(TranscriptSource.IMPORTED, store.transcripts().getValue("content://src").source)
    }

    @Test
    fun `saving a new transcript keeps legacy files intact`() {
        val directory = Files.createTempDirectory("library-migration").toFile()
        val legacy = File(directory, "legacy.json").apply {
            writeText(legacyTranscriptJson("content://legacy", 0L to "قدیمی"))
        }
        val store = newStore(directory)

        store.saveTranscript(
            VideoTranscript(
                mediaUri = "content://new",
                languageTag = "fa",
                cues = listOf(
                    com.path.player.studio.TranscriptCue(0L, 1_000L, "جدید")
                ),
                source = TranscriptSource.MANUAL,
                updatedAtMs = 2L
            )
        )

        assertTrue(legacy.isFile)
        val loaded = store.transcripts()
        assertEquals(setOf("content://legacy", "content://new"), loaded.keys)
        assertEquals("قدیمی", loaded.getValue("content://legacy").cues.single().text)
    }

    @Test
    fun `series grouping needs no persisted fields`() {
        // The grouping inputs are the library list and file names; nothing is read from or written
        // to disk, so the same library always yields the same groups across process restarts.
        val entries = listOf("Show.S01E01.mkv", "Show.S01E02.mkv").map { name ->
            ClassifiedLibraryVideo(
                LibraryVideo("content://media/$name", name, 100L, 0L),
                MediaTitleParser.parse(name)
            )
        }

        val first = SeriesModel.groupSeries(entries)
        val second = SeriesModel.groupSeries(entries.reversed())

        assertEquals(first.map { it.key }, second.map { it.key })
        assertEquals(2, first.single().episodes.size)
    }
}
