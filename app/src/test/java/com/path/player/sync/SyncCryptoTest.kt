package com.path.player.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCryptoTest {

    private val key = ByteArray(32) { (it * 7).toByte() }

    @Test
    fun `hkdf is deterministic and length-correct`() {
        val a = SyncCrypto.hkdfSha256(key, "salt".toByteArray(), "info".toByteArray(), 32)
        val b = SyncCrypto.hkdfSha256(key, "salt".toByteArray(), "info".toByteArray(), 32)
        assertArrayEquals(a, b)
        assertEquals(32, a.size)
    }

    @Test
    fun `different info yields a different key`() {
        val a = SyncCrypto.hkdfSha256(key, "salt".toByteArray(), "info-a".toByteArray(), 32)
        val b = SyncCrypto.hkdfSha256(key, "salt".toByteArray(), "info-b".toByteArray(), 32)
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun `seal and open round-trips`() {
        val channel = SecureChannel(key)
        val plaintext = "سلام دنیا".toByteArray()
        val frame = channel.seal(plaintext, "aad".toByteArray())
        assertArrayEquals(plaintext, channel.open(frame, "aad".toByteArray()))
    }

    @Test
    fun `tampered ciphertext is rejected`() {
        val channel = SecureChannel(key)
        val frame = channel.seal("secret".toByteArray())
        frame[frame.size - 1] = (frame[frame.size - 1].toInt() xor 0x01).toByte()
        var failed = false
        try {
            channel.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `replayed frame is rejected`() {
        val channel = SecureChannel(key)
        val frame = channel.seal("once".toByteArray())
        channel.open(frame)
        var failed = false
        try {
            channel.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `every sealed frame uses a distinct nonce`() {
        val channel = SecureChannel(key)
        val nonces = (0 until 500).map { index ->
            val frame = channel.seal("frame-$index".toByteArray())
            frame.copyOfRange(9, 21).toList()
        }
        assertEquals(nonces.size, nonces.toSet().size)
    }

    @Test
    fun `concurrent sealing produces distinct counters and nonces`() {
        val channel = SecureChannel(key)
        val frames = java.util.Collections.synchronizedList(ArrayList<ByteArray>())
        val threads = (0 until 8).map {
            Thread {
                repeat(100) { index -> frames += channel.seal("x$index".toByteArray()) }
            }
        }
        threads.forEach(Thread::start)
        threads.forEach(Thread::join)
        val counters = frames.map { frame -> frame.copyOfRange(1, 9).toList() }
        val nonces = frames.map { frame -> frame.copyOfRange(9, 21).toList() }
        assertEquals(800, counters.toSet().size)
        assertEquals(800, nonces.toSet().size)
    }

    @Test
    fun `wrong key cannot open a frame`() {
        val sender = SecureChannel(key)
        val frame = sender.seal("data".toByteArray())
        val receiver = SecureChannel(ByteArray(32) { 1 })
        var failed = false
        try {
            receiver.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `pairing derives the same session key regardless of device order`() {
        val secret = PairingSecret.generate()
        val salt = ByteArray(16) { it.toByte() }
        val fromA = secret.deriveSessionKey("device-a", "device-b", salt)
        val fromB = secret.deriveSessionKey("device-b", "device-a", salt)
        assertArrayEquals(fromA, fromB)
        assertEquals(32, fromA.size)
    }

    @Test
    fun `pairing code is six digits and verifies`() {
        val secret = PairingSecret.generate()
        val code = secret.displayCode()
        assertEquals(6, code.length)
        assertTrue(secret.verifyCode(code))
        assertFalse(secret.verifyCode("000000") && code != "000000")
    }

    @Test
    fun `pairing secret export and import round-trip`() {
        val secret = PairingSecret.generate()
        val imported = PairingSecret.importBase64(secret.exportBase64())
        assertEquals(secret, imported)
        assertEquals(secret.displayCode(), imported.displayCode())
    }

    @Test
    fun `different secrets produce different codes`() {
        val a = PairingSecret.generate()
        val b = PairingSecret.generate()
        assertNotEquals(a.displayCode(), b.displayCode())
    }

    @Test
    fun `a frame from one handshake cannot be replayed in the next`() {
        val secret = PairingSecret.generate()
        val sessionOneSalt = ByteArray(16) { (it + 1).toByte() }
        val sessionTwoSalt = ByteArray(16) { (it + 2).toByte() }
        val sessionOneKey = secret.deriveSessionKey("host", "client", sessionOneSalt)
        val sessionTwoKey = secret.deriveSessionKey("host", "client", sessionTwoSalt)
        assertFalse(sessionOneKey.contentEquals(sessionTwoKey))

        val captured = SecureChannel(sessionOneKey).seal("play".toByteArray())
        val nextSession = SecureChannel(sessionTwoKey)
        var failed = false
        try {
            nextSession.open(captured)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `counters are scoped to a single session channel`() {
        val firstSession = SecureChannel(key)
        val secondSession = SecureChannel(key)
        val firstFrame = firstSession.seal("a".toByteArray())
        val secondFrame = secondSession.seal("b".toByteArray())
        // A fresh channel starts at the same counter; that is safe because the session key
        // changes per handshake and the counter is authenticated as AAD.
        assertEquals(firstFrame.copyOfRange(1, 9).toList(), secondFrame.copyOfRange(1, 9).toList())
        assertArrayEquals("a".toByteArray(), firstSession.open(firstFrame))
        assertArrayEquals("b".toByteArray(), secondSession.open(secondFrame))
    }
}
