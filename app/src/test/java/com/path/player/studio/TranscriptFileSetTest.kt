package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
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
        val second = File(directory, "b.json")
        assertTrue(second.mkdirs())
        // A directory at the atomic writer's temporary path makes the second write fail.
        assertTrue(File(directory, "b.json.tmp").mkdirs())

        assertThrows(IOException::class.java) {
            TranscriptFileSet.replace(
                directory,
                linkedMapOf(first to "new-a", second to "new-b")
            )
        }

        assertEquals("old-a", first.readText())
        assertTrue(second.isDirectory)
        assertTrue(directory.listFiles().orEmpty().none { it.name == "a.json.bak" })
    }
}
