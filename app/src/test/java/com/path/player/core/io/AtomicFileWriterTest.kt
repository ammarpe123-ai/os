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
        assertTrue(
            target.parentFile!!.listFiles().orEmpty().none { it.name.endsWith(".tmp") || it.name.endsWith(".swap-bak") }
        )
    }

    @Test
    fun `replaces existing content atomically`() {
        val target = File(temporaryFolder.root, "data.txt")
        target.writeText("old")
        AtomicFileWriter.writeText(target, "new")

        assertEquals("new", target.readText())
    }

    @Test
    fun `concurrent writers never produce a partial file`() {
        val target = File(temporaryFolder.root, "shared.txt")
        target.writeText("initial")
        val values = (0 until 8).map { index -> "value-$index-".repeat(2_000) }
        val threads = values.map { value ->
            Thread { repeat(5) { AtomicFileWriter.writeText(target, value) } }
        }
        threads.forEach(Thread::start)
        threads.forEach(Thread::join)

        assertTrue(values.contains(target.readText()))
    }

    @Test
    fun `a failed staging write leaves the previous file untouched`() {
        val parent = File(temporaryFolder.root, "blocked")
        assertTrue(parent.mkdirs())
        val target = File(parent, "data.txt")
        target.writeText("previous")
        val original = AtomicFileWriter.temporaryFileFactory
        AtomicFileWriter.temporaryFileFactory = { _, _ -> throw java.io.IOException("disk full") }
        try {
            val failed = runCatching { AtomicFileWriter.writeText(target, "new") }
            assertTrue(failed.isFailure)
            assertEquals("previous", target.readText())
        } finally {
            AtomicFileWriter.temporaryFileFactory = original
        }
    }

    @Test
    fun `an interrupted fallback swap is restored before the next write`() {
        val parent = File(temporaryFolder.root, "swap")
        assertTrue(parent.mkdirs())
        val target = File(parent, "data.txt")
        // Simulate a process death after the old file moved to .swap-bak.
        File(parent, "data.txt.swap-bak").writeText("previous")

        AtomicFileWriter.writeText(target, "new")

        assertEquals("new", target.readText())
        assertFalse(File(parent, "data.txt.swap-bak").exists())
    }

    @Test
    fun `a one-character target name still stages through a valid temporary file`() {
        val target = File(temporaryFolder.root, "a")

        AtomicFileWriter.writeText(target, "value")

        assertEquals("value", target.readText())
    }
}
