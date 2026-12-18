package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import com.path.player.core.io.AtomicFileWriter
import java.io.IOException

class TranscriptFileSetTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `replace writes more than five hundred transcripts`() {
        val directory = File(temporaryFolder.root, "many").apply { mkdirs() }
        val contents = (0 until 600).associate { index ->
            File(directory, "t-$index.json") to "{\"index\":$index}"
        }

        TranscriptFileSet.replace(directory, contents)

        assertEquals(600, directory.listFiles().orEmpty().count { it.isFile && it.name.endsWith(".json") })
        assertEquals("{\"index\":599}", File(directory, "t-599.json").readText())
    }

    @Test
    fun `a failed replace restores every previous transcript`() {
        val directory = File(temporaryFolder.root, "transcripts").apply { mkdirs() }
        val first = File(directory, "a.json").apply { writeText("old-a") }
        val second = File(directory, "b.json").apply { writeText("old-b") }
        val originalFactory = AtomicFileWriter.temporaryFileFactory
        AtomicFileWriter.temporaryFileFactory = { target, parent ->
            if (target.name == "b.json") throw IOException("disk full")
            originalFactory(target, parent)
        }
        try {
            assertThrows(IOException::class.java) {
                TranscriptFileSet.replace(
                    directory,
                    linkedMapOf(first to "new-a", second to "new-b")
                )
            }
        } finally {
            AtomicFileWriter.temporaryFileFactory = originalFactory
        }

        assertEquals("old-a", first.readText())
        assertEquals("old-b", second.readText())
        assertTrue(directory.listFiles().orEmpty().none { it.name == "a.json.bak" })
    }

    @Test
    fun `null entries are preserved without being rewritten`() {
        val directory = File(temporaryFolder.root, "preserve").apply { mkdirs() }
        val keep = File(directory, "keep.json").apply { writeText("original") }
        val replace = File(directory, "replace.json").apply { writeText("old") }

        TranscriptFileSet.replace(directory, linkedMapOf(keep to null, replace to "new"))

        assertEquals("original", keep.readText())
        assertEquals("new", replace.readText())
    }

    @Test
    fun `recover restores a backup left before the replacement was written`() {
        val directory = File(temporaryFolder.root, "recover").apply { mkdirs() }
        val backup = File(directory, "lost.json.bak").apply { writeText("previous") }

        TranscriptFileSet.recover(directory)

        val restored = File(directory, "lost.json")
        assertEquals("previous", restored.readText())
        assertTrue(!backup.exists())
    }

    @Test
    fun `recover rolls back a batch interrupted after the first replacement`() {
        val directory = File(temporaryFolder.root, "journal").apply { mkdirs() }
        val existing = File(directory, "a.json").apply { writeText("new-a") }
        File(directory, "a.json.bak").writeText("old-a")
        File(directory, "b.json").writeText("new-b")
        File(directory, ".replace-journal").writeText(
            """[{"name":"a.json","hadPrevious":true},{"name":"b.json","hadPrevious":false}]"""
        )

        TranscriptFileSet.recover(directory)

        assertEquals("old-a", existing.readText())
        assertTrue(!File(directory, "b.json").exists())
        assertTrue(!File(directory, ".replace-journal").exists())
    }

    @Test
    fun `recover drops a stale backup when the replacement committed`() {
        val directory = File(temporaryFolder.root, "committed").apply { mkdirs() }
        val target = File(directory, "kept.json").apply { writeText("new") }
        val backup = File(directory, "kept.json.bak").apply { writeText("old") }

        TranscriptFileSet.recover(directory)

        assertEquals("new", target.readText())
        assertTrue(!backup.exists())
    }

    @Test
    fun `a corrupt journal is quarantined instead of overwritten by the next replace`() {
        val directory = File(temporaryFolder.root, "corrupt-journal").apply { mkdirs() }
        val journal = File(directory, ".replace-journal").apply { writeText("{broken") }

        TranscriptFileSet.replace(directory, mapOf(File(directory, "a.json") to "{}"))

        assertTrue(!journal.exists())
        assertTrue(directory.listFiles().orEmpty().any { it.name.startsWith(".replace-journal.corrupt-") })
        assertEquals("{}", File(directory, "a.json").readText())
    }
}
