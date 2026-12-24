package com.path.player.security.vault

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * OS 6.0 Phase 5 — corrupted-chunk export and restore on a real device.
 *
 * Covers the platform path (real Android Keystore key, real repository on disk):
 * a corrupt chunk must be rejected without emitting any plaintext, and a healthy export must
 * re-import ("restore") into the vault unchanged.
 *
 * Authored with the phase and deliberately **not executed** in this increment: the user
 * deferred every Gradle task, test, lint, instrumentation run and device check until the
 * complete OS 6.0 build.
 */
@RunWith(AndroidJUnit4::class)
class VaultCorruptChunkExportInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = VaultRepository.create(context)

    private class CountingOutputStream : OutputStream() {
        var bytesWritten = 0L
        override fun write(b: Int) {
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            bytesWritten += len
        }
    }

    @Test
    fun corruptedLastChunkIsRejectedWithoutPlaintext() {
        val payload = ByteArray(2_621_440) { (it * 17 % 251).toByte() } // 2.5 chunks of 1 MiB
        val item = repository.import(payload.inputStream(), "corrupt-export.mp4", "video/mp4")
        try {
            val chunkSize = VaultFormat.DEFAULT_CHUNK_SIZE.toLong()
            val chunkCount = ((payload.size - 1) / chunkSize) + 1
            val lastChunkStart = VaultFormat.HEADER_SIZE +
                (chunkCount - 1) * (chunkSize + VaultFormat.TAG_SIZE)
            RandomAccessFile(repository.fileFor(item.id), "rw").use { raf ->
                raf.seek(lastChunkStart + 8L)
                val original = raf.read()
                raf.seek(lastChunkStart + 8L)
                raf.write(original xor 0x01)
            }

            val output = CountingOutputStream()
            assertEquals(
                "a corrupt chunk must be reported as an integrity failure",
                VaultExportOutcome.INTEGRITY_FAILED,
                repository.exportChecked(item.id, output)
            )
            assertEquals("no plaintext byte may be produced", 0L, output.bytesWritten)
            assertFalse(repository.verify(item.id))
            // Metadata still lists the item; only the ciphertext is unusable.
            assertEquals(listOf(item.id), repository.list().map { it.id })
        } finally {
            repository.delete(item.id)
        }
    }

    @Test
    fun healthyExportRestoresIntoTheVault() {
        val payload = ByteArray(1_400_000) { (it * 5 % 256).toByte() }
        val item = repository.import(payload.inputStream(), "restore.mp4", "video/mp4")
        var restored: VaultItem? = null
        try {
            val output = ByteArrayOutputStream()
            assertEquals(VaultExportOutcome.EXPORTED, repository.exportChecked(item.id, output))
            assertArrayEquals(payload, output.toByteArray())

            // Restore = re-encrypt the exported plaintext as a new vault item.
            restored = repository.import(output.toByteArray().inputStream(), "restore-copy.mp4", "video/mp4")
            assertTrue(repository.verify(restored.id))
            val restoredOutput = ByteArrayOutputStream()
            assertTrue(repository.export(restored.id, restoredOutput))
            assertArrayEquals(payload, restoredOutput.toByteArray())
        } finally {
            repository.delete(item.id)
            restored?.let { repository.delete(it.id) }
        }
    }

    @Test
    fun missingAndTruncatedContainersAreReportedWithoutExceptions() {
        val payload = ByteArray(9_000) { (it % 251).toByte() }
        val item = repository.import(payload.inputStream(), "truncated.mp4", "video/mp4")
        try {
            assertEquals(
                VaultExportOutcome.NOT_FOUND,
                repository.exportChecked("does-not-exist", CountingOutputStream())
            )

            RandomAccessFile(repository.fileFor(item.id), "rw").use { it.setLength(it.length() - 4L) }
            val output = CountingOutputStream()
            assertEquals(
                VaultExportOutcome.INTEGRITY_FAILED,
                repository.exportChecked(item.id, output)
            )
            assertEquals(0L, output.bytesWritten)
        } finally {
            repository.delete(item.id)
        }
    }
}
