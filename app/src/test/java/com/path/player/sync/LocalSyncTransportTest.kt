package com.path.player.sync

import org.junit.Assert.assertEquals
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
