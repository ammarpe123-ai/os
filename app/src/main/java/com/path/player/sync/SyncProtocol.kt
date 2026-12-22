package com.path.player.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Wire format for the encrypted sync channel.
 *
 * A compact length-prefixed binary message (no reflection, no polymorphic deserialization) so a
 * hostile frame cannot instantiate arbitrary classes. Decoding enforces a version byte, a known
 * message type, bounded field counts and bounded field sizes before anything is trusted.
 */
object SyncProtocol {

    const val VERSION = 1
    const val MAX_FRAME_BYTES = 256 * 1024

    /**
     * Ceiling for a frame that already passed through [SecureChannel.seal]. The sealed envelope
     * is larger than the plaintext message, so a socket read must not stop at [MAX_FRAME_BYTES].
     */
    const val MAX_SEALED_FRAME_BYTES = MAX_FRAME_BYTES + SecureChannel.SEALED_FRAME_OVERHEAD
    private const val MAX_FIELDS = 32
    private const val MAX_KEY_BYTES = 64

    /**
     * Hard ceiling for a single field value. The length prefix is a 16-bit unsigned short, so this
     * must stay well below 65 535 bytes; [SyncSettingsSnapshot] validates its payload against it so
     * a snapshot the model accepts can always be encoded.
     */
    internal const val MAX_VALUE_BYTES = 8 * 1024

    enum class MessageType { HELLO, COMMAND, STATE, ACK, REVOKE, ERROR }

    data class SyncMessage(val type: MessageType, val fields: Map<String, String>)

    fun encode(message: SyncMessage): ByteArray {
        require(message.fields.size <= MAX_FIELDS) { "Too many fields in a sync message." }
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeByte(VERSION)
            out.writeByte(message.type.ordinal)
            out.writeShort(message.fields.size)
            message.fields.entries.sortedBy { it.key }.forEach { (key, value) ->
                val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
                val valueBytes = value.toByteArray(StandardCharsets.UTF_8)
                require(keyBytes.size <= MAX_KEY_BYTES) { "Sync field key is too long." }
                require(valueBytes.size <= MAX_VALUE_BYTES) { "Sync field value is too long." }
                out.writeByte(keyBytes.size)
                out.write(keyBytes)
                out.writeShort(valueBytes.size)
                out.write(valueBytes)
            }
        }
        val bytes = buffer.toByteArray()
        require(bytes.size <= MAX_FRAME_BYTES) { "Sync message exceeds the frame limit." }
        return bytes
    }

    fun decode(bytes: ByteArray): SyncMessage {
        require(bytes.size in 4..MAX_FRAME_BYTES) { "Sync frame size is invalid." }
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val version = input.readUnsignedByte()
        require(version == VERSION) { "Unsupported sync protocol version." }
        val typeOrdinal = input.readUnsignedByte()
        val type = MessageType.entries.getOrNull(typeOrdinal)
            ?: throw IllegalArgumentException("Unknown sync message type.")
        val count = input.readUnsignedShort()
        require(count <= MAX_FIELDS) { "Sync message declares too many fields." }
        val fields = LinkedHashMap<String, String>(count)
        repeat(count) {
            val keyLength = input.readUnsignedByte()
            require(keyLength <= MAX_KEY_BYTES) { "Sync field key is too long." }
            val keyBytes = ByteArray(keyLength).also { input.readFully(it) }
            val valueLength = input.readUnsignedShort()
            require(valueLength <= MAX_VALUE_BYTES) { "Sync field value is too long." }
            val valueBytes = ByteArray(valueLength).also { input.readFully(it) }
            val key = decodeUtf8(keyBytes)
            if (fields.containsKey(key)) {
                throw IllegalArgumentException("Sync message contains a duplicate field.")
            }
            fields[key] = decodeUtf8(valueBytes)
        }
        require(input.available() == 0) { "Sync frame has trailing bytes." }
        return SyncMessage(type, fields)
    }

    private fun decodeUtf8(bytes: ByteArray): String = try {
        StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes))
            .toString()
    } catch (failure: CharacterCodingException) {
        throw IllegalArgumentException("Sync field is not valid UTF-8.", failure)
    }

    fun hello(deviceId: String, deviceName: String, role: String, saltBase64: String): SyncMessage =
        SyncMessage(
            MessageType.HELLO,
            mapOf("deviceId" to deviceId, "deviceName" to deviceName, "role" to role, "salt" to saltBase64)
        )

    fun command(command: RemoteCommand): SyncMessage =
        SyncMessage(MessageType.COMMAND, mapOf("cmd" to command.type.wire, "value" to command.wireValue()))

    fun state(snapshot: SyncSettingsSnapshot): SyncMessage = SyncMessage(
        MessageType.STATE,
        mapOf(
            "version" to snapshot.version.toString(),
            "updatedAtMs" to snapshot.updatedAtMs.toString(),
            "payload" to snapshot.payload
        )
    )

    fun ack(reference: String): SyncMessage = SyncMessage(MessageType.ACK, mapOf("ref" to reference))

    fun error(reason: String): SyncMessage = SyncMessage(
        MessageType.ERROR,
        mapOf("reason" to reason.take(512))
    )

    fun revoke(reason: String): SyncMessage = SyncMessage(MessageType.REVOKE, mapOf("reason" to reason.take(512)))

    fun parseCommand(message: SyncMessage): RemoteCommand {
        require(message.type == MessageType.COMMAND) { "Message is not a command." }
        val type = RemoteCommandType.fromWire(message.fields["cmd"].orEmpty())
            ?: throw IllegalArgumentException("Unknown remote command.")
        return RemoteCommand.from(type, message.fields["value"])
    }

    fun parseState(message: SyncMessage): SyncSettingsSnapshot {
        require(message.type == MessageType.STATE) { "Message is not a state update." }
        val version = message.fields["version"]?.toLongOrNull()
            ?: throw IllegalArgumentException("State version is missing.")
        val updatedAtMs = message.fields["updatedAtMs"]?.toLongOrNull()
            ?: throw IllegalArgumentException("State timestamp is missing.")
        return SyncSettingsSnapshot(version, updatedAtMs, message.fields["payload"].orEmpty())
    }
}
