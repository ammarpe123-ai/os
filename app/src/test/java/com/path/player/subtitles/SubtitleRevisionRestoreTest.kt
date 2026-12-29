package com.path.player.subtitles

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The revision restore seam used by Subtitle Studio.
 *
 * The screen used to copy and read the restored file inside a click handler on the main
 * thread. The seam exists so that work is always requested from a background dispatcher and so
 * the contract (which bytes, which file name, which failure) is pinned here instead of in
 * Compose.
 */
class SubtitleRevisionRestoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class MemoryIndex : SubtitleAttachmentIndex {
        var records: Map<String, SubtitleAttachmentRecord> = emptyMap()
        override fun load(): Map<String, SubtitleAttachmentRecord> = records
        override fun save(records: Map<String, SubtitleAttachmentRecord>): Boolean {
            this.records = records.toMap()
            return true
        }
    }

    private fun store() = SubtitleAttachmentStore(temporaryFolder.root, MemoryIndex())

    private val mediaUri = "content://media/external/video/7"

    private fun twoRevisions(store: SubtitleAttachmentStore) {
        store.saveCues(mediaUri, listOf(SubtitleCue(0L, 1_000L, "نسخهٔ اول")))
        store.saveCues(mediaUri, listOf(SubtitleCue(0L, 1_000L, "نسخهٔ دوم")))
    }

    @Test
    fun `restore returns the revision bytes under a display name`() {
        val store = store()
        twoRevisions(store)
        val version = store.versions(mediaUri).single()

        val restored = SubtitleRevisionRestore.restore(store, mediaUri, version.id)

        assertTrue(restored.fileName.endsWith(".srt"))
        assertTrue(restored.fileName.startsWith("بازیابی‌شده"))
        val text = restored.bytes.toString(Charsets.UTF_8)
        assertTrue("the restored revision must carry the older text", text.contains("نسخهٔ اول"))
        assertFalse(text.contains("نسخهٔ دوم"))
        // The restored revision is now the current attachment, so the player can resolve it.
        val current = store.load(mediaUri)
        assertNotNull(current)
        assertEquals(restored.fileName, "${current!!.displayName}.${current.extension}")
        assertEquals(current.file.readText(), text)
    }

    @Test
    fun `restoring an unknown revision reports a readable failure`() {
        val store = store()
        twoRevisions(store)

        val failure = assertThrows(IOException::class.java) {
            SubtitleRevisionRestore.restore(store, mediaUri, "missing-version")
        }

        assertTrue(failure.message.orEmpty().isNotBlank())
        // The current attachment must survive a failed restore.
        assertNotNull(store.load(mediaUri))
    }

    @Test
    fun `delete removes only the requested revision`() {
        val store = store()
        twoRevisions(store)
        val version = store.versions(mediaUri).single()

        assertTrue(SubtitleRevisionRestore.delete(store, mediaUri, version.id))

        assertTrue(store.versions(mediaUri).isEmpty())
        assertNotNull(store.load(mediaUri))
        assertFalse(SubtitleRevisionRestore.delete(store, mediaUri, version.id))
    }

    @Test
    fun `the subtitle studio screen reaches revisions only through this seam`() {
        val screen = mainSourceFile("ui/studio/SubtitleStudioScreen.kt").readText()
        assertFalse(
            "SubtitleStudioScreen must not call the blocking store revision APIs directly; " +
                "use SubtitleRevisionRestore inside withContext(Dispatchers.IO)",
            screen.contains("restoreVersion(") || screen.contains("deleteVersion(")
        )
        assertTrue(screen.contains("SubtitleRevisionRestore.restore("))
        assertTrue(screen.contains("SubtitleRevisionRestore.delete("))
    }

    /** Locates `app/src/main/java/com/path/player` regardless of the test working directory. */
    private fun mainSourceFile(relativePath: String): File {
        val relative = "app/src/main/java/com/path/player"
        var candidate: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (candidate != null) {
            val direct = File(candidate, relative)
            if (direct.isDirectory) return File(direct, relativePath)
            val local = File(candidate, "src/main/java/com/path/player")
            if (local.isDirectory) return File(local, relativePath)
            candidate = candidate.parentFile
        }
        throw AssertionError("could not locate $relative from ${System.getProperty("user.dir")}")
    }
}
