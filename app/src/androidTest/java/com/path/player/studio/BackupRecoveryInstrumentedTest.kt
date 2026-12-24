package com.path.player.studio

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * OS 6.0 Phase 5 — backup limits and corrupt-entry reporting on a device.
 *
 * Uses the real `org.json` implementation and real SharedPreferences. Only the library
 * history store is touched, and its previous contents are restored afterwards; no journal
 * snapshot is ever applied, so the device's studio data is never replaced.
 *
 * Authored with the phase and deliberately **not executed** in this increment: the user
 * deferred every Gradle task, test, lint, instrumentation run and device check until the
 * complete OS 6.0 build.
 */
@RunWith(AndroidJUnit4::class)
class BackupRecoveryInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var repository: SharedPreferencesMediaLibraryRepository
    private lateinit var originalHistory: List<MediaLibraryEntry>

    @Before
    fun setUp() {
        repository = SharedPreferencesMediaLibraryRepository(context)
        originalHistory = repository.all()
        BackupRestoreJournal.clear(context)
    }

    @After
    fun tearDown() {
        repository.replaceAll(originalHistory)
        BackupRestoreJournal.clear(context)
    }

    private fun entry(uri: String) = BackupHistoryEntry(uri, "Name", 10L, 20L, 1L)

    private fun backup(history: List<BackupHistoryEntry>) = OsBackup(
        createdAtMs = 1L,
        appVersion = "4.1.0",
        history = history
    )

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
    fun corruptRecordIsReportedAndValidRecordSurvives() {
        val encoded = BackupCodec.encode(
            backup(listOf(entry("content://video/keep"), entry("content://video/secret-uri")))
        )
        val root = JSONObject(encoded)
        val history = root.getJSONArray("history")
        val broken = JSONObject(history.getJSONObject(1).toString())
        broken.remove("uri")
        history.put(1, broken)

        val report = BackupCodec.decodeReporting(reSign(root))

        assertEquals(listOf("content://video/keep"), report.backup.history.map { it.uri })
        assertEquals(BackupSection.HISTORY, report.skipped.single().section)
        assertEquals(BackupSkipReason.MISSING_URI, report.skipped.single().reason)
        assertFalse(
            "skipped records must not carry record content",
            report.skipped.single().toString().contains("secret-uri")
        )
    }

    @Test
    fun survivingRecordsAreRestoredIntoTheRealStore() {
        val encoded = BackupCodec.encode(
            backup(listOf(entry("content://video/keep"), entry("content://video/broken")))
        )
        val root = JSONObject(encoded)
        val broken = JSONObject(root.getJSONArray("history").getJSONObject(1).toString())
        broken.remove("uri")
        root.getJSONArray("history").put(1, broken)

        val report = BackupCodec.decodeReporting(reSign(root))
        repository.replaceAll(report.backup.history.map { it.toEntry() })

        assertEquals(listOf("content://video/keep"), repository.all().map { it.uri })
    }

    @Test
    fun corruptJournalIsQuarantinedAndCurrentDataIsKept() {
        repository.replaceAll(
            listOf(MediaLibraryEntry("content://video/current", "Current", 1L, 2L, 3L))
        )
        val journal = BackupRestoreJournal.file(context).apply {
            parentFile?.mkdirs()
            writeText("{not-json")
        }

        assertFalse(BackupRestoreJournal.recoverIfNeeded(context))

        assertEquals(listOf("content://video/current"), repository.all().map { it.uri })
        assertFalse(journal.exists())
        assertTrue(
            journal.parentFile?.listFiles().orEmpty()
                .any { it.name.startsWith("backup-restore.journal.corrupt-") }
        )
    }

    @Test
    fun sectionOverItsLimitRejectsTheWholeFile() {
        val encoded = BackupCodec.encode(
            backup((0 until 1_000).map { entry("content://video/$it") })
        )
        val root = JSONObject(encoded)
        val history = root.getJSONArray("history")
        history.put(history.getJSONObject(0))

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decodeReporting(reSign(root))
        }
    }

    @Test
    fun checksumMismatchRejectsTheWholeFile() {
        val encoded = BackupCodec.encode(backup(listOf(entry("content://video/a"))))
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decodeReporting(encoded.replace("content://video/a", "content://video/b"))
        }
    }
}
