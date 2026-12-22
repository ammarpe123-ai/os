package com.path.player.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class SyncProtocolTest {

    @Test
    fun `command round-trips through encode and decode`() {
        val message = SyncProtocol.command(RemoteCommand(RemoteCommandType.SEEK_TO, 42_000.0))
        val decoded = SyncProtocol.decode(SyncProtocol.encode(message))
        assertEquals(SyncProtocol.MessageType.COMMAND, decoded.type)
        val command = SyncProtocol.parseCommand(decoded)
        assertEquals(RemoteCommandType.SEEK_TO, command.type)
        assertEquals(42_000.0, command.value!!, 0.0)
    }

    @Test
    fun `state round-trips`() {
        val snapshot = SyncSettingsSnapshot(version = 7, updatedAtMs = 1_700_000_000_000L, payload = "{\"k\":1}")
        val decoded = SyncProtocol.decode(SyncProtocol.encode(SyncProtocol.state(snapshot)))
        assertEquals(snapshot, SyncProtocol.parseState(decoded))
    }

    @Test
    fun `decode rejects an unknown version`() {
        val bytes = SyncProtocol.encode(SyncProtocol.hello("a", "b", "host", "salt"))
        bytes[0] = 9
        var failed = false
        try {
            SyncProtocol.decode(bytes)
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `decode rejects trailing bytes`() {
        val bytes = SyncProtocol.encode(SyncProtocol.ack("ref")) + byteArrayOf(0)
        var failed = false
        try {
            SyncProtocol.decode(bytes)
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `parseCommand rejects a non-command message`() {
        var failed = false
        try {
            SyncProtocol.parseCommand(SyncProtocol.ack("x"))
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `unknown command wire value is rejected`() {
        val message = SyncProtocol.SyncMessage(
            SyncProtocol.MessageType.COMMAND,
            mapOf("cmd" to "delete_everything", "value" to "")
        )
        var failed = false
        try {
            SyncProtocol.parseCommand(message)
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `remote command rejects out-of-range values`() {
        assertThrows { RemoteCommand(RemoteCommandType.SET_VOLUME, 2.0) }
        assertThrows { RemoteCommand(RemoteCommandType.SET_SPEED, 10.0) }
        assertThrows { RemoteCommand(RemoteCommandType.SEEK_TO, -1.0) }
        assertThrows { RemoteCommand(RemoteCommandType.PLAY, 1.0) }
    }

    @Test
    fun `remote command accepts valid values`() {
        assertEquals(0.5, RemoteCommand(RemoteCommandType.SET_VOLUME, 0.5).value)
        assertEquals(1.5, RemoteCommand(RemoteCommandType.SET_SPEED, 1.5).value)
        assertFalse(RemoteCommand(RemoteCommandType.PAUSE).value != null)
    }

    @Test
    fun `state merger resolves conflicts deterministically`() {
        val local = SyncSettingsSnapshot(3, 1_000L, "local")
        val remote = SyncSettingsSnapshot(3, 2_000L, "remote")
        val result = SyncStateMerger.merge(local, remote)
        assertEquals(SyncSettingsSnapshot(3, 2_000L, "remote"), result.snapshot)
        assertTrue(result.conflict)
        assertEquals(MergeOutcome.CONFLICT_REMOTE_WINS, result.outcome)
    }

    @Test
    fun `higher version wins without conflict`() {
        val local = SyncSettingsSnapshot(1, 1_000L, "a")
        val remote = SyncSettingsSnapshot(2, 500L, "b")
        val result = SyncStateMerger.merge(local, remote)
        assertEquals(MergeOutcome.REMOTE_WINS, result.outcome)
        assertFalse(result.conflict)
    }

    @Test
    fun `equal snapshots are equal`() {
        val snapshot = SyncSettingsSnapshot(5, 100L, "same")
        assertEquals(MergeOutcome.EQUAL, SyncStateMerger.merge(snapshot, snapshot).outcome)
    }

    private fun assertThrows(block: () -> Unit) {
        var failed = false
        try {
            block()
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `decode rejects duplicate field names`() {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { stream ->
            stream.writeByte(1)
            stream.writeByte(SyncProtocol.MessageType.ACK.ordinal)
            stream.writeShort(2)
            repeat(2) {
                val key = "ref".toByteArray()
                stream.writeByte(key.size)
                stream.write(key)
                val value = "x".toByteArray()
                stream.writeShort(value.size)
                stream.write(value)
            }
        }
        var failed = false
        try {
            SyncProtocol.decode(out.toByteArray())
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `decode rejects malformed UTF-8 fields`() {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { stream ->
            stream.writeByte(1)
            stream.writeByte(SyncProtocol.MessageType.ACK.ordinal)
            stream.writeShort(1)
            val key = "ref".toByteArray()
            stream.writeByte(key.size)
            stream.write(key)
            val value = byteArrayOf(0xC3.toByte(), 0x28)
            stream.writeShort(value.size)
            stream.write(value)
        }
        var failed = false
        try {
            SyncProtocol.decode(out.toByteArray())
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `a maximum-size settings payload fits the wire field limit`() {
        // The snapshot payload is bounded by the protocol's per-field byte ceiling, so a snapshot
        // the model accepts can always be encoded instead of throwing mid-connection.
        val payload = "س".repeat(SyncSettingsSnapshot.MAX_PAYLOAD_BYTES / 2)
        assertEquals(SyncSettingsSnapshot.MAX_PAYLOAD_BYTES, payload.toByteArray(Charsets.UTF_8).size)
        val snapshot = SyncSettingsSnapshot(version = 9, updatedAtMs = 1_000L, payload = payload)
        val decoded = SyncProtocol.decode(SyncProtocol.encode(SyncProtocol.state(snapshot)))
        assertEquals(snapshot, SyncProtocol.parseState(decoded))
    }

    @Test
    fun `a settings payload one byte over the wire limit is rejected at construction`() {
        val overLimit = "س".repeat(SyncSettingsSnapshot.MAX_PAYLOAD_BYTES / 2) + "x"
        assertThrows { SyncSettingsSnapshot(version = 1, updatedAtMs = 1L, payload = overLimit) }
    }
}
