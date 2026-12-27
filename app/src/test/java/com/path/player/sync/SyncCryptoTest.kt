package com.path.player.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCryptoTest {

    private val key = ByteArray(32) { (it * 7).toByte() }

    private fun host(key: ByteArray = this.key) = SecureChannel(key, SecureChannel.Direction.HOST)
    private fun client(key: ByteArray = this.key) = SecureChannel(key, SecureChannel.Direction.CLIENT)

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
    fun `host seal and client open round-trips`() {
        val sender = host()
        val receiver = client()
        val plaintext = "سلام دنیا".toByteArray()
        val frame = sender.seal(plaintext, "aad".toByteArray())
        assertArrayEquals(plaintext, receiver.open(frame, "aad".toByteArray()))
    }

    @Test
    fun `client seal and host open round-trips`() {
        val sender = client()
        val receiver = host()
        val plaintext = "play".toByteArray()
        val frame = sender.seal(plaintext)
        assertArrayEquals(plaintext, receiver.open(frame))
    }

    @Test
    fun `a channel rejects its own sealed frame to block reflection`() {
        // Both peers share the same session key, so without a direction tag a captured frame could
        // be reflected back to the side that produced it and accepted as an inbound frame.
        val channel = host()
        val frame = channel.seal("command".toByteArray())
        var failed = false
        try {
            channel.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `a host frame is rejected when reflected back to the host`() {
        val hostChannel = host()
        val clientChannel = client()
        val frame = hostChannel.seal("state".toByteArray())
        // The legitimate receiver (client) accepts it.
        assertArrayEquals("state".toByteArray(), clientChannel.open(frame))
        // But the host must never accept its own frame as an inbound client message.
        var failed = false
        try {
            hostChannel.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `tampered ciphertext is rejected`() {
        val sender = host()
        val receiver = client()
        val frame = sender.seal("secret".toByteArray())
        frame[frame.size - 1] = (frame[frame.size - 1].toInt() xor 0x01).toByte()
        var failed = false
        try {
            receiver.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `replayed frame is rejected`() {
        val sender = host()
        val receiver = client()
        val frame = sender.seal("once".toByteArray())
        receiver.open(frame)
        var failed = false
        try {
            receiver.open(frame)
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `every sealed frame uses a distinct nonce`() {
        val channel = host()
        val nonces = (0 until 500).map { index ->
            val frame = channel.seal("frame-$index".toByteArray())
            frame.copyOfRange(9, 21).toList()
        }
        assertEquals(nonces.size, nonces.toSet().size)
    }

    @Test
    fun `concurrent sealing produces distinct counters and nonces`() {
        val channel = host()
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
        val sender = host()
        val frame = sender.seal("data".toByteArray())
        val receiver = client(ByteArray(32) { 1 })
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
    fun `a shorter code is never padded into a match`() {
        // Find a deterministic secret whose displayed code starts with zero. The old verifier
        // padded "12345" to "012345", so it accepted a five-digit prefix the user never saw.
        val zeroPadded = (0 until 5_000).asSequence()
            .map { index ->
                val raw = ByteArray(16)
                var value = index.toLong()
                for (position in raw.indices) {
                    raw[position] = value.toByte()
                    value = value ushr 8
                }
                PairingSecret(raw)
            }
            .first { it.displayCode().startsWith("0") }
        val code = zeroPadded.displayCode()
        assertFalse(zeroPadded.verifyCode(code.substring(1)))
        assertFalse(zeroPadded.verifyCode(code + "0"))
        // A dashed / spaced rendering is no longer filtered into a match: only the exact six ASCII
        // digits the user was shown are accepted.
        assertFalse(zeroPadded.verifyCode(code.chunked(3).joinToString("-")))
    }

    @Test
    fun `a maximum sealed frame fits the sealed socket ceiling`() {
        val sender = host()
        val plaintext = ByteArray(SyncProtocol.MAX_FRAME_BYTES) { (it % 251).toByte() }
        val frame = sender.seal(plaintext)
        assertEquals(
            SyncProtocol.MAX_FRAME_BYTES + SecureChannel.SEALED_FRAME_OVERHEAD,
            frame.size
        )
        val buffer = java.io.ByteArrayOutputStream()
        SyncFraming.write(buffer, frame)
        val read = SyncFraming.read(
            java.io.ByteArrayInputStream(buffer.toByteArray()),
            SyncProtocol.MAX_SEALED_FRAME_BYTES
        )
        assertArrayEquals(frame, read)
    }

    @Test
    fun `a sealed frame above the sealed ceiling is rejected`() {
        val oversized = ByteArray(SyncProtocol.MAX_SEALED_FRAME_BYTES + 1)
        val buffer = java.io.ByteArrayOutputStream()
        SyncFraming.write(buffer, oversized)
        var failed = false
        try {
            SyncFraming.read(
                java.io.ByteArrayInputStream(buffer.toByteArray()),
                SyncProtocol.MAX_SEALED_FRAME_BYTES
            )
        } catch (expected: java.io.IOException) {
            failed = true
        }
        assertTrue(failed)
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

        val captured = host(sessionOneKey).seal("play".toByteArray())
        val nextSession = client(sessionTwoKey)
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
        // A fresh channel starts its counter at 0. That is safe because the session key changes per
        // handshake and the counter is authenticated as AAD. Each channel still interoperates only
        // with the opposite direction of the same session.
        val firstHost = host()
        val secondHost = host()
        val firstFrame = firstHost.seal("a".toByteArray())
        val secondFrame = secondHost.seal("b".toByteArray())
        assertEquals(firstFrame.copyOfRange(1, 9).toList(), secondFrame.copyOfRange(1, 9).toList())
        assertArrayEquals("a".toByteArray(), client().open(firstFrame))
        assertArrayEquals("b".toByteArray(), client().open(secondFrame))
    }
}
