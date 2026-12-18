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
    fun `v2 header tag authenticates the exact prefix`() {
        val secret = key()
        val file = encrypt(ByteArray(5_000) { it.toByte() }, secret)
        val headerBytes = ByteArray(VaultFormat.HEADER_SIZE)
        RandomAccessFile(file, "r").use { it.readFully(headerBytes) }
        val prefix = headerBytes.copyOfRange(0, VaultFormat.HEADER_PREFIX_SIZE)
        val tag = headerBytes.copyOfRange(VaultFormat.HEADER_PREFIX_SIZE, VaultFormat.HEADER_SIZE)
        val header = VaultHeader.parsePrefix(prefix)
        VaultCrypto(secret).verifyHeader(prefix, tag, header.baseNonce, header.version)

        // Flip the low byte of chunkSize (4096 -> 4097), which stays a legal chunk size.
        val mutated = prefix.copyOf()
        mutated[13] = (mutated[13].toInt() xor 1).toByte()
        val parsed = VaultHeader.parsePrefix(mutated)
        assertThrows(Exception::class.java) {
            VaultCrypto(secret).verifyHeader(mutated, tag, parsed.baseNonce, parsed.version)
        }
    }

    @Test
    fun `v1 legacy containers remain readable with their prefix-less tag`() {
        val secret = key()
        val plain = ByteArray(9_000) { (it * 13 % 251).toByte() }
        val nonce = ByteArray(12) { (it + 3).toByte() }
        val fileId = ByteArray(16) { (it + 9).toByte() }
        val header = VaultHeader(VaultFormat.LEGACY_VERSION, 4096, plain.size.toLong(), nonce, fileId)
        val prefix = header.prefixBytes()
        val crypto = VaultCrypto(secret)
        val tag = crypto.headerTag(prefix, nonce, javax.crypto.Cipher.ENCRYPT_MODE, version = 1)
        val file = temporaryFolder.newFile("legacy-${System.nanoTime()}.osv")
        RandomAccessFile(file, "rw").use { raf ->
            raf.write(prefix)
            raf.write(tag)
            var index = 0L
            var offset = 0
            while (offset < plain.size) {
                val length = minOf(4096, plain.size - offset)
                raf.write(crypto.encryptChunk(plain.copyOfRange(offset, offset + length), index, nonce, fileId))
                offset += length
                index++
            }
        }

        assertArrayEquals(plain, decryptAll(file, secret))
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

    @Test
    fun `tampering any authenticated header field fails`() {
        val secret = key()
        val file = encrypt(ByteArray(5_000) { it.toByte() }, secret)
        val headerBytes = ByteArray(VaultFormat.HEADER_SIZE)
        RandomAccessFile(file, "r").use { it.readFully(headerBytes) }
        val prefix = headerBytes.copyOfRange(0, VaultFormat.HEADER_PREFIX_SIZE)
        val tag = headerBytes.copyOfRange(VaultFormat.HEADER_PREFIX_SIZE, VaultFormat.HEADER_SIZE)
        // Version, chunkSize, plaintextLength, baseNonce and fileId each start at these offsets.
        val fieldOffsets = intArrayOf(8, 10, 14, 22, 34)
        fieldOffsets.forEach { offset ->
            val mutated = prefix.copyOf()
            mutated[offset] = (mutated[offset].toInt() xor 1).toByte()
            assertThrows(Exception::class.java) {
                val parsed = VaultHeader.parsePrefix(mutated)
                VaultCrypto(secret).verifyHeader(mutated, tag, parsed.baseNonce, parsed.version)
            }
        }
    }
}
