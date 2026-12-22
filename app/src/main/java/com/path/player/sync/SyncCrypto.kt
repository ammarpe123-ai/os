package com.path.player.sync

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic primitives for the local-network sync/remote channel.
 *
 * HKDF-SHA256 derives a 256-bit AES key from the pairing secret; every frame is AES-256-GCM sealed
 * with a random 96-bit IV, an authenticated monotonic counter (replay protection) and the protocol
 * AAD. Pure JVM crypto, so tamper detection, wrong-key rejection and replay rejection are unit
 * tested. No third-party crypto dependency is used.
 */
object SyncCrypto {

    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(key, HMAC_ALGORITHM))
        return mac.doFinal(data)
    }

    /** RFC 5869 HKDF with SHA-256. */
    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        require(length in 1..(255 * 32)) { "HKDF length is outside the supported range." }
        val prk = hmacSha256(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
        val output = ByteArray(length)
        var previous = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(SecretKeySpec(prk, HMAC_ALGORITHM))
            mac.update(previous)
            mac.update(info)
            mac.update(counter.toByte())
            previous = mac.doFinal()
            val copy = minOf(previous.size, length - offset)
            System.arraycopy(previous, 0, output, offset, copy)
            offset += copy
            counter++
        }
        return output
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean =
        MessageDigest.isEqual(a, b)

    fun randomBytes(size: Int, random: SecureRandom = SecureRandom()): ByteArray =
        ByteArray(size).also { random.nextBytes(it) }
}

/**
 * Authenticated, ordered, encrypted frame channel.
 *
 * Both peers derive the same session key, so the key alone cannot tell the two directions apart.
 * Each [SecureChannel] is therefore bound to one [Direction]: [seal] authenticates frames with the
 * local direction tag and [open] only accepts frames carrying the peer's direction tag. Without
 * this binding a captured frame could be reflected back to its own sender and accepted as an
 * inbound frame (cross-direction replay), because the counter space and key are shared.
 *
 * Each [seal] increments a send counter; [open] rejects any frame whose counter is not strictly
 * ahead of the last accepted one, which blocks replays over a reconnecting socket. A failed GCM tag
 * surfaces as [SecurityException] so callers never act on unauthenticated data.
 */
class SecureChannel(key: ByteArray, private val localDirection: Direction) {
    init {
        require(key.size == 32) { "Channel key must be 256 bits." }
    }

    /** Which side of the pair this channel sends on. */
    enum class Direction(val tag: Byte) { HOST(1), CLIENT(2) }

    private val peerDirection: Direction = when (localDirection) {
        Direction.HOST -> Direction.CLIENT
        Direction.CLIENT -> Direction.HOST
    }
    private val keySpec = SecretKeySpec(key, "AES")
    private val random = SecureRandom()
    private var sendCounter = 0L
    private var receiveCounter = 0L

    @Synchronized
    fun seal(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray {
        if (sendCounter < 0L || sendCounter == Long.MAX_VALUE) {
            throw SecurityException("شمارندهٔ ارسال قاب‌ها به پایان رسیده است.")
        }
        val counter = sendCounter++
        // Fresh 96-bit random IV per frame: a deterministic salt+counter IV could
        // collide across reconnects that reuse the same derived key.
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(associatedData)
        cipher.updateAAD(byteArrayOf(localDirection.tag))
        cipher.updateAAD(longToBytes(counter))
        cipher.updateAAD(byteArrayOf(PROTOCOL_VERSION))
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(1 + 8 + IV_BYTES + ciphertext.size).also { frame ->
            frame[0] = PROTOCOL_VERSION
            System.arraycopy(longToBytes(counter), 0, frame, 1, 8)
            System.arraycopy(iv, 0, frame, 9, IV_BYTES)
            System.arraycopy(ciphertext, 0, frame, 9 + IV_BYTES, ciphertext.size)
        }
    }

    @Synchronized
    fun open(frame: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray {
        require(frame.size > 1 + 8 + IV_BYTES) { "Encrypted frame is too short." }
        if (frame[0] != PROTOCOL_VERSION) throw SecurityException("نسخهٔ پروتکل پشتیبانی نمی‌شود.")
        val counter = bytesToLong(frame, 1)
        if (counter < 0L || counter < receiveCounter) {
            throw SecurityException("قاب تکراری، قدیمی یا خارج از محدوده رد شد.")
        }
        if (counter == Long.MAX_VALUE) {
            throw SecurityException("شمارندهٔ دریافت قاب‌ها به پایان رسیده است.")
        }
        val iv = frame.copyOfRange(9, 9 + IV_BYTES)
        val ciphertext = frame.copyOfRange(9 + IV_BYTES, frame.size)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(associatedData)
        cipher.updateAAD(byteArrayOf(peerDirection.tag))
        cipher.updateAAD(longToBytes(counter))
        cipher.updateAAD(byteArrayOf(PROTOCOL_VERSION))
        val plaintext = try {
            cipher.doFinal(ciphertext)
        } catch (error: Exception) {
            throw SecurityException("قاب رمزنگاری‌شده معتبر نیست.", error)
        }
        receiveCounter = counter + 1
        return plaintext
    }

    private fun longToBytes(value: Long): ByteArray =
        ByteArray(8) { index -> (value ushr ((7 - index) * 8)).toByte() }

    private fun bytesToLong(bytes: ByteArray, offset: Int): Long {
        var value = 0L
        for (index in 0 until 8) value = (value shl 8) or (bytes[offset + index].toLong() and 0xFF)
        return value
    }

    companion object {
        const val PROTOCOL_VERSION: Byte = 1
        private const val IV_BYTES = 12
        private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128

        /**
         * Bytes a sealed frame adds to its plaintext: version (1) + counter (8) + IV (12) + GCM
         * tag (16). A reader that caps a sealed frame at the plaintext message ceiling would
         * reject a legal maximum-size message, so socket reads must add this allowance.
         */
        const val SEALED_FRAME_OVERHEAD = 1 + 8 + IV_BYTES + 16
    }
}
