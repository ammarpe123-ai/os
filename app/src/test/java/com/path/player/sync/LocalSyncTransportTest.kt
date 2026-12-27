package com.path.player.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSyncTransportTest {

    private fun host(
        commandFailure: Exception?,
        onState: (SyncSettingsSnapshot) -> Unit = {}
    ): LocalSyncHost = LocalSyncHost(
        secret = secret,
        deviceId = "host-device",
        deviceName = "Host",
        initialState = { SyncSettingsSnapshot(0L, 0L, "{}") },
        onCommand = { if (commandFailure != null) throw commandFailure },
        onState = onState,
        readTimeoutMs = 2_000
    )

    private val secret = PairingSecret.generate()

    @Test
    fun `successful command is acknowledged`() {
        val host = host(commandFailure = null)
        val port = host.start()
        val client = client(port)
        try {
            client.connect()
            assertEquals(SyncProtocol.MessageType.STATE, client.readMessage().type)
            client.sendCommand(RemoteCommand(RemoteCommandType.PLAY))
            val response = client.readMessage()
            assertEquals(SyncProtocol.MessageType.ACK, response.type)
            assertEquals(RemoteCommandType.PLAY.wire, response.fields["ref"])
        } finally {
            client.close()
            host.close()
        }
    }

    @Test
    fun `failed command gets an error instead of a success ack`() {
        val host = host(commandFailure = IllegalStateException("playback rejected"))
        val port = host.start()
        val client = client(port)
        try {
            client.connect()
            assertEquals(SyncProtocol.MessageType.STATE, client.readMessage().type)
            client.sendCommand(RemoteCommand(RemoteCommandType.PAUSE))
            val response = client.readMessage()
            assertEquals(SyncProtocol.MessageType.ERROR, response.type)
            assertEquals("playback rejected", response.fields["reason"])
        } finally {
            client.close()
            host.close()
        }
    }

    @Test
    fun `connect fails when the host does not hold the shared secret`() {
        // A host with a different secret seals its initial state with a key the client cannot
        // derive. connect() must authenticate that first frame before it reports success.
        val foreignHost = LocalSyncHost(
            secret = PairingSecret.generate(),
            deviceId = "host-device",
            deviceName = "Host",
            initialState = { SyncSettingsSnapshot(0L, 0L, "{}") },
            onCommand = {},
            onState = {},
            readTimeoutMs = 2_000
        )
        val port = foreignHost.start()
        val client = client(port)
        try {
            var failed = false
            try {
                client.connect()
            } catch (expected: SecurityException) {
                failed = true
            }
            assertTrue("connect must reject a peer that cannot prove the shared secret", failed)
        } finally {
            client.close()
            foreignHost.close()
        }
    }

    @Test
    fun `connect preserves the authenticated initial state for the first read`() {
        val host = host(commandFailure = null)
        val port = host.start()
        val client = client(port)
        try {
            client.connect()
            // The state authenticated during connect is handed to the first consumer, not dropped.
            assertEquals(SyncProtocol.MessageType.STATE, client.readMessage().type)
            client.sendCommand(RemoteCommand(RemoteCommandType.PLAY))
            assertEquals(SyncProtocol.MessageType.ACK, client.readMessage().type)
        } finally {
            client.close()
            host.close()
        }
    }

    @Test
    fun `a fatal listener failure reconciles the running state`() {
        val host = host(commandFailure = null)
        host.start()
        try {
            val field = LocalSyncHost::class.java.getDeclaredField("serverSocket")
            field.isAccessible = true
            val server = field.get(host) as java.net.ServerSocket
            // Simulate an unexpected listener death that did not go through close().
            server.close()
            val deadline = System.currentTimeMillis() + 3_000
            while (host.isRunning && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
            }
            assertFalse("a dead listener must not keep reporting the host as running", host.isRunning)
        } finally {
            host.close()
        }
    }

    private fun client(port: Int): LocalSyncClient = LocalSyncClient(
        secret = secret,
        deviceId = "client-device",
        deviceName = "Client",
        hostAddress = "127.0.0.1",
        port = port,
        connectTimeoutMs = 2_000,
        readTimeoutMs = 2_000
    )
}
