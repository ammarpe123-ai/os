package com.path.player.sync

import java.security.SecureRandom

/**
 * The shared pairing secret for one trusted device pair.
 *
 * The full 256-bit secret is exchanged once (for example by scanning a QR code that encodes
 * [exportBase64]); the 6-digit [displayCode] is a human confirmation digest both devices show so a
 * user can verify they paired with the intended device. The secret is never logged. The session key
 * is derived with HKDF so the raw secret is not used as an AES key directly.
 */
class PairingSecret(val bytes: ByteArray) {
    init {
        require(bytes.size >= 16) { "Pairing secret is too short." }
    }

    /** Six-digit confirmation code derived from the secret; identical on both paired devices. */
    fun displayCode(): String {
        val digest = SyncCrypto.hmacSha256(bytes, "os-pairing-code-v1".toByteArray())
        var value = 0L
        for (index in 0 until 6) value = (value shl 8) or (digest[index].toLong() and 0xFF)
        return (value % 1_000_000L).toString().padStart(6, '0')
    }

    fun verifyCode(candidate: String): Boolean {
        // Require exactly six digits. Padding a short input would accept "12345" for the
        // displayed code "012345", i.e. a code the user was never shown.
        val digits = candidate.filter { it.isDigit() }
        if (digits.length != CODE_LENGTH) return false
        return SyncCrypto.constantTimeEquals(
            displayCode().toByteArray(),
            digits.toByteArray()
        )
    }

    fun deriveSessionKey(deviceA: String, deviceB: String, salt: ByteArray): ByteArray {
        val ordered = listOf(deviceA, deviceB).sorted().joinToString("|")
        return SyncCrypto.hkdfSha256(
            ikm = bytes,
            salt = salt,
            info = "os-sync-v1|$ordered".toByteArray(),
            length = 32
        )
    }

    fun exportBase64(): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    override fun equals(other: Any?): Boolean = other is PairingSecret && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    companion object {
        private const val CODE_LENGTH = 6

        fun generate(random: SecureRandom = SecureRandom()): PairingSecret =
            PairingSecret(ByteArray(32).also { random.nextBytes(it) })

        fun importBase64(value: String): PairingSecret {
            val decoded = java.util.Base64.getUrlDecoder().decode(value)
            require(decoded.size in 16..64) { "Pairing secret has an invalid length." }
            return PairingSecret(decoded)
        }
    }
}
