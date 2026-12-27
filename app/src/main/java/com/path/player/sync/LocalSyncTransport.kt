package com.path.player.sync

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/** Length-prefixed framing for the plaintext handshake and the sealed application frames. */
internal object SyncFraming {
    fun write(output: OutputStream, payload: ByteArray) {
        val stream = DataOutputStream(output)
        stream.writeInt(payload.size)
        stream.write(payload)
        stream.flush()
    }

    fun read(input: InputStream, maxBytes: Int): ByteArray {
        val stream = DataInputStream(input)
        val length = stream.readInt()
        if (length <= 0 || length > maxBytes) throw IOException("Sync frame length is invalid.")
        val buffer = ByteArray(length)
        stream.readFully(buffer)
        return buffer
    }
}

/**
 * Performs the pairing handshake: the host contributes a random salt, both sides exchange device
 * ids, and both derive the same AES key from the shared pairing secret with HKDF. An attacker
 * without the secret derives a different key, so every sealed frame afterwards fails authentication.
 */
internal object SyncHandshake {

    fun host(socket: Socket, secret: PairingSecret, deviceId: String, deviceName: String): Pair<SecureChannel, String> {
        val salt = SyncCrypto.randomBytes(16)
        val saltBase64 = java.util.Base64.getEncoder().encodeToString(salt)
        SyncFraming.write(socket.getOutputStream(), SyncProtocol.encode(
            SyncProtocol.hello(deviceId, deviceName, ROLE_HOST, saltBase64)
        ))
        val clientHello = SyncProtocol.decode(SyncFraming.read(socket.getInputStream(), SyncProtocol.MAX_FRAME_BYTES))
        if (clientHello.type != SyncProtocol.MessageType.HELLO) throw IOException("Handshake did not start with HELLO.")
        // The peer must present the correct role, otherwise a peer that replays a host-style HELLO
        // could confuse which side owns the salt/key derivation.
        if (clientHello.fields["role"] != ROLE_CLIENT) throw IOException("Client HELLO has the wrong role.")
        val clientId = clientHello.fields["deviceId"].orEmpty()
        if (clientId.isBlank() || clientId.length > 128) throw IOException("Client device id is invalid.")
        val key = secret.deriveSessionKey(deviceId, clientId, salt)
        return SecureChannel(key, SecureChannel.Direction.HOST) to clientId
    }

    fun client(socket: Socket, secret: PairingSecret, deviceId: String, deviceName: String): Pair<SecureChannel, String> {
        val hostHello = SyncProtocol.decode(SyncFraming.read(socket.getInputStream(), SyncProtocol.MAX_FRAME_BYTES))
        if (hostHello.type != SyncProtocol.MessageType.HELLO) throw IOException("Handshake did not start with HELLO.")
        if (hostHello.fields["role"] != ROLE_HOST) throw IOException("Host HELLO has the wrong role.")
        val hostId = hostHello.fields["deviceId"].orEmpty()
        val salt = java.util.Base64.getDecoder().decode(hostHello.fields["salt"].orEmpty())
        if (hostId.isBlank() || hostId.length > 128 || salt.size != 16) {
            throw IOException("Host handshake is incomplete or invalid.")
        }
        SyncFraming.write(socket.getOutputStream(), SyncProtocol.encode(
            SyncProtocol.hello(deviceId, deviceName, ROLE_CLIENT, hostHello.fields["salt"].orEmpty())
        ))
        val key = secret.deriveSessionKey(hostId, deviceId, salt)
        return SecureChannel(key, SecureChannel.Direction.CLIENT) to hostId
    }

    private const val ROLE_HOST = "host"
    private const val ROLE_CLIENT = "client"
}

/**
 * Host side of the local-network remote-control channel.
 *
 * Listens on a TCP port bound to the device, accepts one paired client at a time, and delivers only
 * allowlisted [RemoteCommand]s to [onCommand]. The listening socket is closed on [stop]; a socket
 * error ends the session without crashing playback. This is a LAN-only path with no cloud backend.
 */
class LocalSyncHost(
    private val secret: PairingSecret,
    private val deviceId: String,
    private val deviceName: String,
    private val initialState: () -> SyncSettingsSnapshot,
    private val onCommand: (RemoteCommand) -> Unit,
    private val onState: (SyncSettingsSnapshot) -> Unit,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS
) : Closeable {

    private val running = AtomicBoolean(false)
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var worker: Thread? = null

    @Volatile
    private var activeSocket: Socket? = null

    /** Starts listening and returns the actual bound port (ephemeral when [port] is 0). */
    fun start(port: Int = 0): Int {
        check(!running.get()) { "Sync host is already running." }
        val server = ServerSocket()
        server.reuseAddress = true
        server.bind(InetSocketAddress(port))
        serverSocket = server
        running.set(true)
        worker = Thread({ acceptLoop(server) }, "os-sync-host").apply {
            isDaemon = true
            start()
        }
        return server.localPort
    }

    val isRunning: Boolean get() = running.get()

    private fun acceptLoop(server: ServerSocket) {
        try {
            while (running.get()) {
                val socket = try {
                    server.accept()
                } catch (error: IOException) {
                    break
                }
                runCatching { serve(socket) }
                runCatching { socket.close() }
            }
        } finally {
            // The accept worker owns the listening socket. Whatever ends the loop — close(), a
            // fatal accept error, or a peer revoke — the host must not keep reporting itself as
            // running against a dead listener, and the socket must be released.
            running.set(false)
            runCatching { server.close() }
            if (serverSocket === server) serverSocket = null
        }
    }

    private fun serve(socket: Socket) {
        socket.tcpNoDelay = true
        // A peer that starts a handshake and stalls cannot hold the single accept worker forever.
        socket.soTimeout = minOf(readTimeoutMs, HANDSHAKE_TIMEOUT_MS)
        activeSocket = socket
        try {
            val (channel, _) = SyncHandshake.host(socket, secret, deviceId, deviceName)
            socket.soTimeout = readTimeoutMs
            val input = socket.getInputStream()
            val output = socket.getOutputStream()
            SyncFraming.write(output, channel.seal(SyncProtocol.encode(SyncProtocol.state(initialState()))))
            while (running.get() && !socket.isClosed) {
                val sealed = try {
                    SyncFraming.read(input, SyncProtocol.MAX_SEALED_FRAME_BYTES)
                } catch (error: IOException) {
                    break
                }
                val opened = try {
                    channel.open(sealed)
                } catch (error: SecurityException) {
                    break
                }
                val message = try {
                    SyncProtocol.decode(opened)
                } catch (failure: IllegalArgumentException) {
                    sendError(output, channel, failure.message ?: "Malformed sync message.")
                    continue
                }
                when (message.type) {
                    SyncProtocol.MessageType.COMMAND -> {
                        val command = try {
                            SyncProtocol.parseCommand(message)
                        } catch (failure: IllegalArgumentException) {
                            sendError(output, channel, failure.message ?: "Invalid remote command.")
                            continue
                        }
                        try {
                            onCommand(command)
                        } catch (failure: Exception) {
                            // Never acknowledge a command that was not applied.
                            sendError(output, channel, failure.message ?: "Remote command failed.")
                            continue
                        }
                        SyncFraming.write(
                            output,
                            channel.seal(SyncProtocol.encode(SyncProtocol.ack(command.type.wire)))
                        )
                    }
                    SyncProtocol.MessageType.STATE -> {
                        val snapshot = try {
                            SyncProtocol.parseState(message)
                        } catch (failure: IllegalArgumentException) {
                            sendError(output, channel, failure.message ?: "Invalid state update.")
                            continue
                        }
                        try {
                            onState(snapshot)
                        } catch (failure: Exception) {
                            sendError(output, channel, failure.message ?: "State update failed.")
                            continue
                        }
                        SyncFraming.write(
                            output,
                            channel.seal(SyncProtocol.encode(SyncProtocol.state(initialState())))
                        )
                    }
                    SyncProtocol.MessageType.REVOKE -> {
                        // Stop listening as well: a revoked peer must not leave the port bound
                        // while the UI still reports the host as stopped.
                        running.set(false)
                        runCatching { serverSocket?.close() }
                        serverSocket = null
                        break
                    }
                    else -> Unit
                }
            }
        } finally {
            if (activeSocket === socket) activeSocket = null
        }
    }

    private fun sendError(output: OutputStream, channel: SecureChannel, reason: String) {
        runCatching {
            SyncFraming.write(output, channel.seal(SyncProtocol.encode(SyncProtocol.error(reason))))
        }
    }

    override fun close() {
        running.set(false)
        runCatching { activeSocket?.close() }
        activeSocket = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        worker?.interrupt()
        worker = null
    }

    companion object {
        const val DEFAULT_READ_TIMEOUT_MS = 30_000
        const val HANDSHAKE_TIMEOUT_MS = 10_000
    }
}

/**
 * Client side of the local-network remote-control channel. Connects to a paired host, completes the
 * handshake, and exchanges sealed command/state frames. All blocking IO must run off the main thread.
 */
class LocalSyncClient(
    private val secret: PairingSecret,
    private val deviceId: String,
    private val deviceName: String,
    private val hostAddress: String,
    private val port: Int,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = LocalSyncHost.DEFAULT_READ_TIMEOUT_MS
) : Closeable {

    @Volatile
    private var socket: Socket? = null
    @Volatile
    private var channel: SecureChannel? = null
    @Volatile
    private var hostId: String = ""
    @Volatile
    private var pendingMessage: SyncProtocol.SyncMessage? = null

    @Synchronized
    fun connect() {
        close()
        val newSocket = Socket()
        try {
            newSocket.connect(InetSocketAddress(hostAddress, port), connectTimeoutMs)
            newSocket.tcpNoDelay = true
            newSocket.soTimeout = readTimeoutMs
            val (newChannel, resolvedHostId) =
                SyncHandshake.client(newSocket, secret, deviceId, deviceName)
            // The host proves it holds the shared secret by sealing its initial state. Authenticate
            // that first frame before reporting a successful connect, and keep it for the first
            // readMessage() so the caller never loses the state it was authenticated against.
            val firstFrame = SyncFraming.read(newSocket.getInputStream(), SyncProtocol.MAX_SEALED_FRAME_BYTES)
            val initial = SyncProtocol.decode(newChannel.open(firstFrame))
            if (initial.type != SyncProtocol.MessageType.STATE) {
                throw IOException("Peer did not send its initial authenticated state.")
            }
            socket = newSocket
            channel = newChannel
            hostId = resolvedHostId
            pendingMessage = initial
        } catch (failure: Throwable) {
            runCatching { newSocket.close() }
            throw failure
        }
    }

    @Synchronized
    fun sendCommand(command: RemoteCommand) {
        val active = channel ?: throw IllegalStateException("ابتدا اتصال همگام‌سازی را برقرار کن.")
        val out = socket?.getOutputStream() ?: throw IllegalStateException("اتصال بسته است.")
        SyncFraming.write(out, active.seal(SyncProtocol.encode(SyncProtocol.command(command))))
    }

    @Synchronized
    fun sendState(snapshot: SyncSettingsSnapshot) {
        val active = channel ?: throw IllegalStateException("ابتدا اتصال همگام‌سازی را برقرار کن.")
        val out = socket?.getOutputStream() ?: throw IllegalStateException("اتصال بسته است.")
        SyncFraming.write(out, active.seal(SyncProtocol.encode(SyncProtocol.state(snapshot))))
    }

    @Synchronized
    fun readMessage(): SyncProtocol.SyncMessage {
        pendingMessage?.let { pending ->
            pendingMessage = null
            return pending
        }
        val active = channel ?: throw IllegalStateException("ابتدا اتصال همگام‌سازی را برقرار کن.")
        val input = socket?.getInputStream() ?: throw IllegalStateException("اتصال بسته است.")
        return SyncProtocol.decode(active.open(SyncFraming.read(input, SyncProtocol.MAX_SEALED_FRAME_BYTES)))
    }

    fun hostDeviceId(): String = hostId

    override fun close() {
        // Deliberately not synchronized: a blocked readMessage() holds the monitor,
        // and closing the socket is what unblocks it promptly.
        val active = socket
        socket = null
        channel = null
        pendingMessage = null
        runCatching { active?.close() }
    }
}
