package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class VoskModelArchiveTest {

    @Test
    fun `extracts a valid vosk model layout`() {
        val root = createTempDir("os-model")
        try {
            val archive = File(root, "model.zip")
            writeZip(
                archive,
                mapOf(
                    "vosk-model-test/am/final.mdl" to ByteArray(100) { 1 },
                    "vosk-model-test/conf/model.conf" to "x".toByteArray(),
                    "vosk-model-test/graph/Gr.fst" to ByteArray(50) { 2 },
                    "vosk-model-test/README" to "hi".toByteArray()
                )
            )
            val destination = File(root, "extract")
            var lastProgress = 0L

            val result = VoskModelArchive.extract(
                input = FileInputStream(archive),
                destination = destination,
                archiveSizeBytes = archive.length(),
                onProgress = { copied, _ -> lastProgress = copied }
            )

            assertEquals("vosk-model-test", result.relativeRoot)
            assertEquals(153L, result.totalBytes)
            assertEquals(4, result.entryCount)
            assertEquals(64, result.sha256.length)
            assertTrue(File(destination, "vosk-model-test/am/final.mdl").isFile)
            assertTrue(File(destination, "vosk-model-test/conf/model.conf").isFile)
            assertTrue(lastProgress > 0L)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `accepts a model at the archive root`() {
        val root = createTempDir("os-model-root")
        try {
            val archive = File(root, "model.zip")
            writeZip(
                archive,
                mapOf(
                    "am/final.mdl" to ByteArray(10),
                    "conf/model.conf" to ByteArray(10),
                    "graph/HCLG.fst" to ByteArray(10)
                )
            )
            val result = VoskModelArchive.extract(
                input = FileInputStream(archive),
                destination = File(root, "extract")
            )
            assertEquals("", result.relativeRoot)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects zip slip entries and removes partial output`() {
        val root = createTempDir("os-model-slip")
        try {
            val archive = File(root, "model.zip")
            writeZip(archive, mapOf("../evil.txt" to "bad".toByteArray()))
            val destination = File(root, "extract")

            assertThrows(IllegalArgumentException::class.java) {
                VoskModelArchive.extract(FileInputStream(archive), destination)
            }
            assertFalse(File(root, "evil.txt").exists())
            assertFalse(destination.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `rejects archives that are not vosk models`() {
        val root = createTempDir("os-model-invalid")
        try {
            val archive = File(root, "model.zip")
            writeZip(archive, mapOf("notes.txt" to "hello".toByteArray()))
            assertThrows(IllegalArgumentException::class.java) {
                VoskModelArchive.extract(FileInputStream(archive), File(root, "extract"))
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `honours cancellation`() {
        val root = createTempDir("os-model-cancel")
        try {
            val archive = File(root, "model.zip")
            writeZip(
                archive,
                mapOf(
                    "model/am/final.mdl" to ByteArray(10),
                    "model/conf/model.conf" to ByteArray(10),
                    "model/graph/Gr.fst" to ByteArray(10)
                )
            )
            assertThrows(CancellationException::class.java) {
                VoskModelArchive.extract(
                    input = FileInputStream(archive),
                    destination = File(root, "extract"),
                    shouldCancel = { true }
                )
            }
        } finally {
            root.deleteRecursively()
        }
    }

    private fun writeZip(target: File, entries: Map<String, ByteArray>) {
        ZipOutputStream(FileOutputStream(target)).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private fun createTempDir(prefix: String): File {
        val directory = File.createTempFile(prefix, "")
        directory.delete()
        directory.mkdirs()
        return directory
    }
}
