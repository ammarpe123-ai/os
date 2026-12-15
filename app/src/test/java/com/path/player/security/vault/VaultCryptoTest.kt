package com.path.player.security.vault

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultCryptoTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun key(seed: Int = 7): SecretKey =
        SecretKeySpec(ByteArray(32) { (it + seed).toByte() }, "AES")

    private fun encrypt(plain: ByteArray, key: SecretKey, chunkSize: Int = 4096): File {
        val target = temporaryFolder.newFile("item-${System.nanoTime()}.osv")
        VaultCrypto(key).encrypt(ByteArrayInputStream(plain), target, chunkSize)
        return target
    }

    private fun decryptAll(file: File, key: SecretKey): ByteArray {
        val output = ByteArrayOutputStream()
        VaultCrypto(key).decrypt(file, output)
        return output.toByteArray()
    }

    @Test
    fun `round-trips multi-chunk payloads`() {
        val plain = ByteArray(300_000) { (it * 31 % 251).toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        assertArrayEquals(plain, decryptAll(file, secret))
    }

    @Test
    fun `round-trips an exact multiple of the chunk size`() {
        val plain = ByteArray(4096 * 3) { it.toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        assertArrayEquals(plain, decryptAll(file, secret))
    }

    @Test
    fun `round-trips an empty payload`() {
        val secret = key()
        val file = encrypt(ByteArray(0), secret)
        assertEquals(0, decryptAll(file, secret).size)
        assertEquals(VaultFormat.HEADER_SIZE.toLong(), file.length())
    }

    @Test
    fun `random access reads match the plaintext slices`() {
        val plain = ByteArray(20_000) { (it % 256).toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        VaultRandomAccessReader(file, secret).use { reader ->
            assertEquals(plain.size.toLong(), reader.plaintextLength)
            val buffer = ByteArray(777)
            listOf(0L, 1L, 4095L, 4096L, 8191L, 12_345L, 19_999L).forEach { position ->
                val expected = plain.copyOfRange(position.toInt(), minOf(position.toInt() + buffer.size, plain.size))
                val read = reader.read(position, buffer, 0, buffer.size)
                assertEquals(expected.size, read)
                assertArrayEquals(expected, buffer.copyOf(read))
            }
        }
    }

    @Test
    fun `tampered ciphertext fails authentication`() {
        val plain = ByteArray(10_000) { it.toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(VaultFormat.HEADER_SIZE + 100L)
            val original = raf.read()
            raf.seek(VaultFormat.HEADER_SIZE + 100L)
            raf.write(original xor 0x01)
        }
        assertThrows(Exception::class.java) { decryptAll(file, secret) }
    }

    @Test
    fun `truncated file is rejected`() {
        val plain = ByteArray(10_000) { it.toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        RandomAccessFile(file, "rw").use { it.setLength(it.length() - 5) }
        assertThrows(Exception::class.java) { VaultRandomAccessReader(file, secret) }
    }

    @Test
    fun `reordered chunks fail authentication`() {
        val plain = ByteArray(10_000) { it.toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        val block = 4096 + VaultFormat.TAG_SIZE
        RandomAccessFile(file, "rw").use { raf ->
            val first = ByteArray(block)
            raf.seek(VaultFormat.HEADER_SIZE.toLong())
            raf.readFully(first)
            val second = ByteArray(block)
            raf.readFully(second)
            raf.seek(VaultFormat.HEADER_SIZE.toLong())
            raf.write(second)
            raf.write(first)
        }
        assertThrows(Exception::class.java) { decryptAll(file, secret) }
    }

    @Test
    fun `header tampering fails authentication`() {
        val plain = ByteArray(5_000) { it.toByte() }
        val secret = key()
        val file = encrypt(plain, secret)
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(14L + 7L) // inside plaintextLength
            val original = raf.read()
            raf.seek(14L + 7L)
            raf.write(original xor 0x01)
        }
        assertThrows(Exception::class.java) { VaultRandomAccessReader(file, secret) }
    }

    @Test
    fun `a different key cannot open the file`() {
        val plain = ByteArray(5_000) { it.toByte() }
        val file = encrypt(plain, key(seed = 1))
        assertThrows(Exception::class.java) { VaultRandomAccessReader(file, key(seed = 2)) }
    }

    @Test
    fun `verify integrity succeeds for a valid file`() {
        val secret = key()
        val file = encrypt(ByteArray(9_000) { it.toByte() }, secret)
        VaultRandomAccessReader(file, secret).use { assertTrue(it.verifyIntegrity()) }
    }

    @Test
    fun `derived nonces differ per chunk and preserve the base`() {
        val base = ByteArray(12) { it.toByte() }
        val first = VaultCrypto.deriveNonce(base, 0)
        val second = VaultCrypto.deriveNonce(base, 1)
        assertArrayEquals(base, first)
        assertTrue(!first.contentEquals(second))
        assertEquals(12, second.size)
        assertTrue(!VaultCrypto.deriveNonce(base, VaultCrypto.HEADER_NONCE_INDEX).contentEquals(first))
    }
}
