package com.path.player.core.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AtomicFileWriterTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `writes new content and leaves no temporary file`() {
        val target = File(temporaryFolder.root, "nested/data.json")
        AtomicFileWriter.writeText(target, "سلام")

        assertEquals("سلام", target.readText())
        assertFalse(File(target.parentFile, target.name + ".tmp").exists())
    }

    @Test
    fun `replaces existing content atomically`() {
        val target = File(temporaryFolder.root, "data.txt")
        target.writeText("old")
        AtomicFileWriter.writeText(target, "new")

        assertEquals("new", target.readText())
    }

    @Test
    fun `a failed write leaves the previous file untouched`() {
        val parent = File(temporaryFolder.root, "blocked")
        assertTrue(parent.mkdirs())
        val target = File(parent, "data.txt")
        target.writeText("previous")
        // A directory named like the temporary file makes the write fail before replacement.
        assertTrue(File(parent, "data.txt.tmp").mkdirs())

        val failed = runCatching { AtomicFileWriter.writeText(target, "new") }
        assertTrue(failed.isFailure)
        assertEquals("previous", target.readText())
    }
}
