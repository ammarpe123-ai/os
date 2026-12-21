package com.path.player.studio

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import com.path.player.testutil.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BackupRestoreJournalTest {
    private class FakeContext(
        val preferences: MutableMap<String, FakeSharedPreferences>,
        private val files: File
    ) : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getFilesDir(): File = files
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
            preferences.getOrPut(name.orEmpty()) { FakeSharedPreferences() }
    }

    private fun context(): Pair<FakeContext, File> {
        val files = Files.createTempDirectory("backup-journal").toFile()
        return FakeContext(mutableMapOf(), files) to files
    }

    private fun backup(uri: String, name: String, playedAt: Long) = OsBackup(
        createdAtMs = 1L,
        appVersion = "4.1.0",
        history = listOf(BackupHistoryEntry(uri, name, 10L, 20L, playedAt)),
        settings = mapOf("theme" to "dark")
    )

    @Test
    fun `recovery rolls a multi-store restore back to the pre-restore snapshot`() {
        val (context, _) = context()
        val repository = SharedPreferencesMediaLibraryRepository(context)
        val old = backup("content://video/old", "Old", 100L)
        BackupRestoreJournal.write(context, old)
        repository.replaceAll(listOf(MediaLibraryEntry("content://video/new", "New", 1L, 2L, 200L)))

        assertTrue(BackupRestoreJournal.recoverIfNeeded(context))

        assertEquals(listOf("content://video/old"), repository.all().map { it.uri })
        assertFalse(BackupRestoreJournal.file(context).exists())
    }

    @Test
    fun `a corrupt journal is quarantined and never treated as an empty restore`() {
        val (context, _) = context()
        val repository = SharedPreferencesMediaLibraryRepository(context)
        repository.replaceAll(listOf(MediaLibraryEntry("content://video/keep", "Keep", 1L, 2L, 1L)))
        val journal = BackupRestoreJournal.file(context).apply {
            parentFile?.mkdirs()
            writeText("{not-json")
        }

        assertFalse(BackupRestoreJournal.recoverIfNeeded(context))

        assertEquals(listOf("content://video/keep"), repository.all().map { it.uri })
        assertFalse(journal.exists())
        assertTrue(journal.parentFile?.listFiles().orEmpty().any { it.name.startsWith("backup-restore.journal.corrupt-") })
    }

    @Test
    fun `a failed rollback keeps the journal for the next start`() {
        val (context, _) = context()
        val repository = SharedPreferencesMediaLibraryRepository(context)
        repository.replaceAll(listOf(MediaLibraryEntry("content://video/keep", "Keep", 1L, 2L, 1L)))
        BackupRestoreJournal.write(
            context,
            backup("content://video/old", "Old", 100L)
        )
        context.preferences.values.forEach { it.failCommits = true }

        assertFalse(BackupRestoreJournal.recoverIfNeeded(context))

        assertTrue(BackupRestoreJournal.file(context).isFile)
        assertEquals(listOf("content://video/keep"), repository.all().map { it.uri })
    }
}
