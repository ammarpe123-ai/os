package com.path.player.security.vault

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import javax.crypto.SecretKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * OS 6.0 Phase 5 — vault export integrity.
 *
 * Authored with the phase and deliberately **not executed** in this increment: the user
 * deferred every Gradle task, test, lint and device check until the complete OS 6.0 build.
 */
class VaultExportIntegrityTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val provider = SoftwareVaultKeyProvider()
    private val chunkSize = 4 * 1024

    private fun repository(root: File = temporaryFolder.newFolder()) =
        VaultRepository(root, provider, clock = { 1_700_000_000_000L })

    /** Writes a real container at the path the repository would use for [id]. */
    private fun writeContainer(repository: VaultRepository, id: String, payload: ByteArray) {
        VaultCrypto(provider.contentKey()).encrypt(
            ByteArrayInputStream(payload),
            repository.fileFor(id),
            chunkSize = chunkSize
        )
    }

    private fun corruptByte(file: File, offset: Long) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(offset)
            val original = raf.read()
            raf.seek(offset)
            raf.write(original xor 0x01)
        }
    }

    private fun chunkStart(index: Long): Long =
        VaultFormat.HEADER_SIZE + index * (chunkSize.toLong() + VaultFormat.TAG_SIZE)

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
    fun `a corrupt later chunk never reaches the output stream`() {
        val repository = repository()
        val payload = ByteArray(12_000) { (it * 13 % 251).toByte() }
        writeContainer(repository, "item-1", payload)
        val chunkCount = ((payload.size - 1) / chunkSize) + 1
        corruptByte(repository.fileFor("item-1"), chunkStart(chunkCount - 1L) + 8L)

        val output = CountingOutputStream()
        assertEquals(
            VaultExportOutcome.INTEGRITY_FAILED,
            repository.exportChecked("item-1", output)
        )
        assertEquals("partial plaintext must never be produced", 0L, output.bytesWritten)
        assertFalse(repository.verify("item-1"))
    }

    @Test
    fun `the streaming export still fails loudly on the same corrupt container`() {
        // Documents why the checked variant exists: the legacy stream writes earlier chunks
        // before it hits the corrupt one, so only a staging caller can contain the damage.
        // The payload must exceed the 64 KiB copy buffer, otherwise the single read that spans
        // the corrupt chunk throws before the first write and no partial output is produced.
        val repository = repository()
        val payload = ByteArray(200_000) { (it * 7 % 251).toByte() }
        writeContainer(repository, "item-2", payload)
        val chunkCount = ((payload.size - 1) / chunkSize) + 1
        corruptByte(repository.fileFor("item-2"), chunkStart(chunkCount - 1L) + 8L)

        val output = CountingOutputStream()
        assertThrows(Exception::class.java) { repository.export("item-2", output) }
        assertTrue(output.bytesWritten > 0L)
    }

    @Test
    fun `a healthy container exports the exact plaintext`() {
        val repository = repository()
        val payload = ByteArray(30_000) { (it * 31 % 256).toByte() }
        writeContainer(repository, "item-3", payload)

        val output = ByteArrayOutputStream()
        assertEquals(VaultExportOutcome.EXPORTED, repository.exportChecked("item-3", output))
        assertArrayEquals(payload, output.toByteArray())
    }

    @Test
    fun `a missing item is reported without an exception`() {
        val repository = repository()
        val output = ByteArrayOutputStream()
        assertEquals(VaultExportOutcome.NOT_FOUND, repository.exportChecked("missing", output))
        assertEquals(0, output.size())
        assertEquals(VaultExportOutcome.NOT_FOUND, repository.exportChecked("../escape", output))
    }

    @Test
    fun `an unusable keystore is reported as unavailable`() {
        val repository = VaultRepository(
            temporaryFolder.newFolder(),
            object : VaultKeyProvider {
                override fun contentKey(): SecretKey = throw VaultUnavailableException("no keystore")
            }
        )
        assertEquals(
            VaultExportOutcome.UNAVAILABLE,
            repository.exportChecked("item-1", ByteArrayOutputStream())
        )
    }

    @Test
    fun `a truncated container is rejected before any byte is written`() {
        val repository = repository()
        val payload = ByteArray(9_000) { (it % 251).toByte() }
        writeContainer(repository, "item-4", payload)
        RandomAccessFile(repository.fileFor("item-4"), "rw").use { it.setLength(it.length() - 3L) }

        val output = CountingOutputStream()
        assertEquals(
            VaultExportOutcome.INTEGRITY_FAILED,
            repository.exportChecked("item-4", output)
        )
        assertEquals(0L, output.bytesWritten)
    }
}
