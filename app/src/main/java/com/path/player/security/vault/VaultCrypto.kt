package com.path.player.security.vault

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Versioned, chunked, authenticated container for the Private Media Vault.
 *
 * Layout (version 1):
 * ```
 * magic "OSVLT4\0\0" (8) | version u16 | chunkSize u32 | plaintextLength u64 |
 * baseNonce (12) | fileId (16) | headerTag (16) | chunk[0..n)
 * ```
 * Every chunk is AES-GCM ciphertext. Its nonce is [baseNonce] XOR chunk index, and its AAD
 * binds [fileId] plus the chunk index, so reordering, truncation, cross-file splicing and
 * header tampering all fail authentication. The header tag uses a disjoint nonce domain
 * ([HEADER_NONCE_INDEX]) so it never reuses the chunk-0 nonce. In v2 the header tag
 * authenticates the exact serialized prefix (including plaintextLength); v1 files remain
 * readable with their legacy tag, but their header prefix is not authenticated.
 *
 * Chunking is what enables random access: Media3 can seek to any chunk without a plaintext
 * temporary file.
 */
object VaultFormat {
    val MAGIC = byteArrayOf(0x4F, 0x53, 0x56, 0x4C, 0x54, 0x34, 0x00, 0x00) // "OSVLT4\0\0"
    /**
     * New containers use v2, whose header tag authenticates the exact serialized prefix.
     * v1 files remain readable with their legacy (prefix-less) tag until re-encrypted.
     */
    const val VERSION: Int = 2
    const val LEGACY_VERSION: Int = 1
    const val DEFAULT_CHUNK_SIZE: Int = 1 shl 20
    const val MIN_CHUNK_SIZE: Int = 4 * 1024
    const val MAX_CHUNK_SIZE: Int = 8 shl 20
    const val NONCE_SIZE: Int = 12
    const val FILE_ID_SIZE: Int = 16
    const val TAG_SIZE: Int = 16
    const val HEADER_PREFIX_SIZE: Int = 8 + 2 + 4 + 8 + NONCE_SIZE + FILE_ID_SIZE
    const val HEADER_SIZE: Int = HEADER_PREFIX_SIZE + TAG_SIZE
    val HEADER_AAD_V1: ByteArray = "OSVLT4-header".toByteArray(Charsets.US_ASCII)
    val HEADER_AAD_V2: ByteArray = "OSVLT4-header-v2".toByteArray(Charsets.US_ASCII)

    fun isValidChunkSize(chunkSize: Int): Boolean = chunkSize in MIN_CHUNK_SIZE..MAX_CHUNK_SIZE

    fun isValidVersion(version: Int): Boolean = version in LEGACY_VERSION..VERSION
}

data class VaultHeader(
    val version: Int,
    val chunkSize: Int,
    val plaintextLength: Long,
    val baseNonce: ByteArray,
    val fileId: ByteArray
) {
    init {
        require(VaultFormat.isValidVersion(version)) { "Version is outside the supported range." }
        require(VaultFormat.isValidChunkSize(chunkSize)) { "Chunk size is outside the supported range." }
        require(plaintextLength >= 0L) { "Plaintext length cannot be negative." }
        require(baseNonce.size == VaultFormat.NONCE_SIZE) { "Nonce must be 12 bytes." }
        require(fileId.size == VaultFormat.FILE_ID_SIZE) { "File id must be 16 bytes." }
    }

    fun chunkCount(): Long =
        if (plaintextLength == 0L) 0L else ((plaintextLength - 1L) / chunkSize) + 1L

    fun plaintextLengthOfChunk(index: Long): Int {
        val start = index * chunkSize
        val remaining = plaintextLength - start
        return when {
            remaining <= 0L -> 0
            remaining >= chunkSize -> chunkSize
            else -> remaining.toInt()
        }
    }

    fun prefixBytes(): ByteArray {
        val buffer = ByteBuffer.allocate(VaultFormat.HEADER_PREFIX_SIZE).order(ByteOrder.BIG_ENDIAN)
        buffer.put(VaultFormat.MAGIC)
        buffer.putShort(version.toShort())
        buffer.putInt(chunkSize)
        buffer.putLong(plaintextLength)
        buffer.put(baseNonce)
        buffer.put(fileId)
        return buffer.array()
    }

    companion object {
        fun parsePrefix(bytes: ByteArray): VaultHeader {
            require(bytes.size >= VaultFormat.HEADER_PREFIX_SIZE) { "Header prefix is too short." }
            val buffer = ByteBuffer.wrap(bytes, 0, VaultFormat.HEADER_PREFIX_SIZE).order(ByteOrder.BIG_ENDIAN)
            val magic = ByteArray(8).also { buffer.get(it) }
            if (!magic.contentEquals(VaultFormat.MAGIC)) {
                throw IOException("Not an OS vault file.")
            }
            val version = buffer.short.toInt() and 0xFFFF
            if (!VaultFormat.isValidVersion(version)) {
                throw IOException("Unsupported vault version: $version")
            }
            val chunkSize = buffer.int
            if (!VaultFormat.isValidChunkSize(chunkSize)) {
                throw IOException("Invalid vault chunk size: $chunkSize")
            }
            val plaintextLength = buffer.long
            if (plaintextLength < 0L) {
                throw IOException("Invalid vault plaintext length.")
            }
            val baseNonce = ByteArray(VaultFormat.NONCE_SIZE).also { buffer.get(it) }
            val fileId = ByteArray(VaultFormat.FILE_ID_SIZE).also { buffer.get(it) }
            return VaultHeader(version, chunkSize, plaintextLength, baseNonce, fileId)
        }
    }
}

/** Low-level authenticated encryption used by the repository and the playback DataSource. */
class VaultCrypto(
    private val key: SecretKey,
    private val secureRandom: SecureRandom = SecureRandom()
) {
    init {
        require(key.encoded?.size == 32) { "Vault content key must be 256-bit AES." }
    }

    fun encrypt(input: InputStream, target: File, chunkSize: Int = VaultFormat.DEFAULT_CHUNK_SIZE): VaultHeader {
        require(VaultFormat.isValidChunkSize(chunkSize)) { "Chunk size is outside the supported range." }
        val baseNonce = ByteArray(VaultFormat.NONCE_SIZE).also(secureRandom::nextBytes)
        val fileId = ByteArray(VaultFormat.FILE_ID_SIZE).also(secureRandom::nextBytes)

        target.parentFile?.mkdirs()
        RandomAccessFile(target, "rw").use { file ->
            file.setLength(0L)
            file.write(ByteArray(VaultFormat.HEADER_SIZE))

            val buffer = ByteArray(chunkSize)
            var index = 0L
            var total = 0L
            while (true) {
                val read = readUpTo(input, buffer, chunkSize)
                if (read == 0) break
                val plain = if (read == chunkSize) buffer else buffer.copyOf(read)
                val cipherText = encryptChunk(plain, index, baseNonce, fileId)
                file.write(cipherText)
                total += read
                index++
                if (read < chunkSize) break
            }

            val header = VaultHeader(VaultFormat.VERSION, chunkSize, total, baseNonce, fileId)
            val prefix = header.prefixBytes()
            val tag = headerTag(prefix, baseNonce, Cipher.ENCRYPT_MODE)
            file.seek(0L)
            file.write(prefix)
            file.write(tag)
            file.setLength(VaultFormat.HEADER_SIZE + total + header.chunkCount() * VaultFormat.TAG_SIZE)
            // The ciphertext must reach disk before the repository commits its index entry.
            file.fd.sync()
            return header
        }
    }

    fun decrypt(source: File, output: OutputStream): Long {
        VaultRandomAccessReader(source, key).use { reader ->
            val buffer = ByteArray(64 * 1024)
            var position = 0L
            while (position < reader.plaintextLength) {
                val wanted = minOf(buffer.size.toLong(), reader.plaintextLength - position).toInt()
                val read = reader.read(position, buffer, 0, wanted)
                if (read <= 0) throw IOException("Vault file is truncated.")
                output.write(buffer, 0, read)
                position += read
            }
            return position
        }
    }

    fun headerTag(
        prefix: ByteArray,
        nonce: ByteArray,
        mode: Int,
        storedTag: ByteArray? = null,
        version: Int = VaultFormat.VERSION
    ): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val headerNonce = deriveNonce(nonce, HEADER_NONCE_INDEX)
        if (mode == Cipher.ENCRYPT_MODE) {
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, headerNonce))
            if (version >= VaultFormat.VERSION) {
                cipher.updateAAD(VaultFormat.HEADER_AAD_V2)
                cipher.updateAAD(prefix)
            } else {
                // v1 legacy files never authenticated the prefix; keep them readable.
                cipher.updateAAD(VaultFormat.HEADER_AAD_V1)
            }
            return cipher.doFinal(ByteArray(0))
        }
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, headerNonce))
        if (version >= VaultFormat.VERSION) {
            cipher.updateAAD(VaultFormat.HEADER_AAD_V2)
            cipher.updateAAD(prefix)
        } else {
            cipher.updateAAD(VaultFormat.HEADER_AAD_V1)
        }
        cipher.doFinal(storedTag ?: throw IllegalArgumentException("Stored tag is required."))
        return ByteArray(0)
    }

    fun verifyHeader(prefix: ByteArray, storedTag: ByteArray, nonce: ByteArray, version: Int) {
        headerTag(prefix, nonce, Cipher.DECRYPT_MODE, storedTag, version)
    }

    fun encryptChunk(plain: ByteArray, index: Long, baseNonce: ByteArray, fileId: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, deriveNonce(baseNonce, index)))
        cipher.updateAAD(chunkAad(fileId, index))
        return cipher.doFinal(plain)
    }

    fun decryptChunk(cipherText: ByteArray, index: Long, baseNonce: ByteArray, fileId: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, deriveNonce(baseNonce, index)))
        cipher.updateAAD(chunkAad(fileId, index))
        return cipher.doFinal(cipherText)
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128

        /** Chunk indices are non-negative, so -1 is a safe disjoint domain for the header. */
        const val HEADER_NONCE_INDEX: Long = -1L

        fun deriveNonce(baseNonce: ByteArray, index: Long): ByteArray {
            require(baseNonce.size == VaultFormat.NONCE_SIZE) { "Base nonce must be 12 bytes." }
            val nonce = baseNonce.copyOf()
            // XOR the 64-bit chunk index into the last eight bytes.
            for (byteIndex in 0 until 8) {
                val shift = 8 * byteIndex
                val counterByte = ((index ushr shift) and 0xFFL).toInt()
                val position = nonce.size - 1 - byteIndex
                nonce[position] = (nonce[position].toInt() xor counterByte).toByte()
            }
            return nonce
        }

        fun chunkAad(fileId: ByteArray, index: Long): ByteArray {
            val buffer = ByteBuffer.allocate(fileId.size + 8).order(ByteOrder.BIG_ENDIAN)
            buffer.put(fileId)
            buffer.putLong(index)
            return buffer.array()
        }

        fun digest(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
    }

    private fun readUpTo(input: InputStream, buffer: ByteArray, max: Int): Int {
        var total = 0
        while (total < max) {
            val read = input.read(buffer, total, max - total)
            if (read < 0) break
            total += read
        }
        return total
    }
}

/**
 * Random-access decryption. Opens an `.osv` file, authenticates the header once and then
 * decrypts only the chunks a reader asks for. Plaintext lives only in [chunkCache].
 */
class VaultRandomAccessReader(
    private val source: File,
    private val key: SecretKey
) : AutoCloseable {
    private val file = RandomAccessFile(source, "r")
    private val crypto = VaultCrypto(key)
    private val header: VaultHeader
    val plaintextLength: Long

    private var cacheIndex: Long = -1L
    private var cache: ByteArray = EMPTY

    init {
        try {
            val headerBytes = ByteArray(VaultFormat.HEADER_SIZE)
            file.readFully(headerBytes)
            val prefix = headerBytes.copyOfRange(0, VaultFormat.HEADER_PREFIX_SIZE)
            val storedTag = headerBytes.copyOfRange(VaultFormat.HEADER_PREFIX_SIZE, VaultFormat.HEADER_SIZE)
            header = VaultHeader.parsePrefix(prefix)
            crypto.verifyHeader(prefix, storedTag, header.baseNonce, header.version)
            plaintextLength = header.plaintextLength
            val expectedLength = VaultFormat.HEADER_SIZE + plaintextLength + header.chunkCount() * VaultFormat.TAG_SIZE
            if (file.length() != expectedLength) {
                throw IOException("Vault file length does not match its authenticated header.")
            }
        } catch (error: Throwable) {
            file.close()
            throw error
        }
    }

    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (position < 0L || position >= plaintextLength) return -1
        val toRead = minOf(length.toLong(), plaintextLength - position).toInt()
        var written = 0
        var cursor = position
        while (written < toRead) {
            val chunkIndex = cursor / header.chunkSize
            val chunkStart = chunkIndex * header.chunkSize
            val intraOffset = (cursor - chunkStart).toInt()
            val chunk = loadChunk(chunkIndex)
            val available = chunk.size - intraOffset
            if (available <= 0) throw IOException("Vault chunk boundary is inconsistent.")
            val copy = minOf(available, toRead - written)
            System.arraycopy(chunk, intraOffset, buffer, offset + written, copy)
            written += copy
            cursor += copy
        }
        return toRead
    }

    fun verifyIntegrity(): Boolean = runCatching {
        var index = 0L
        while (index < header.chunkCount()) {
            loadChunk(index)
            index++
        }
        true
    }.getOrDefault(false)

    private fun loadChunk(index: Long): ByteArray {
        if (index == cacheIndex) return cache
        val plainLength = header.plaintextLengthOfChunk(index)
        if (plainLength <= 0) throw IOException("Requested chunk is outside the vault file.")
        val offset = VaultFormat.HEADER_SIZE + index * (header.chunkSize.toLong() + VaultFormat.TAG_SIZE)
        val cipherLength = plainLength + VaultFormat.TAG_SIZE
        val cipherBytes = ByteArray(cipherLength)
        file.seek(offset)
        file.readFully(cipherBytes)
        val plain = crypto.decryptChunk(cipherBytes, index, header.baseNonce, header.fileId)
        cacheIndex = index
        cache = plain
        return plain
    }

    override fun close() {
        cacheIndex = -1L
        cache = EMPTY
        file.close()
    }

    private companion object {
        val EMPTY = ByteArray(0)
    }
}
