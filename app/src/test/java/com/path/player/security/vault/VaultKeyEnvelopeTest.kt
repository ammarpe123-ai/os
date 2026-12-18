package com.path.player.security.vault

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultKeyEnvelopeTest {
    @Test
    fun `round trips iv and ciphertext`() {
        val iv = ByteArray(12) { it.toByte() }
        val cipherText = ByteArray(48) { (it * 3).toByte() }
        val parsed = VaultKeyEnvelope.parse(VaultKeyEnvelope.encode(iv, cipherText))
        assertArrayEquals(iv, parsed.iv)
        assertArrayEquals(cipherText, parsed.cipherText)
    }

    @Test
    fun `rejects malformed envelopes instead of generating a new key`() {
        assertThrows(VaultUnavailableException::class.java) {
            VaultKeyEnvelope.parse("")
        }
        assertThrows(VaultUnavailableException::class.java) {
            VaultKeyEnvelope.parse("v2:aaaa:bbbb")
        }
        assertThrows(VaultUnavailableException::class.java) {
            VaultKeyEnvelope.parse("v1:not-base64:also-not")
        }
        assertThrows(VaultUnavailableException::class.java) {
            VaultKeyEnvelope.parse("v1::")
        }
    }
}
