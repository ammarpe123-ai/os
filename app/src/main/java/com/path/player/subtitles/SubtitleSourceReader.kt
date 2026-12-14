package com.path.player.subtitles

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Reads user-selected subtitle documents with bounded memory and strict Unicode decoding. */
internal object SubtitleSourceReader {
    const val MAX_SOURCE_BYTES = 10 * 1024 * 1024

    fun readBytes(input: InputStream): ByteArray {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            require(total <= MAX_SOURCE_BYTES) {
                "Subtitle file exceeds the 10 MB import limit."
            }
            bytes.write(buffer, 0, count)
        }
        return bytes.toByteArray()
    }

    fun read(input: InputStream): String {
        val source = readBytes(input)
        val (charset, offset) = when {
            source.startsWith(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())) ->
                StandardCharsets.UTF_8 to 3
            source.startsWith(byteArrayOf(0xFF.toByte(), 0xFE.toByte())) ->
                StandardCharsets.UTF_16LE to 2
            source.startsWith(byteArrayOf(0xFE.toByte(), 0xFF.toByte())) ->
                StandardCharsets.UTF_16BE to 2
            else -> StandardCharsets.UTF_8 to 0
        }
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val decoded = try {
            decoder.decode(ByteBuffer.wrap(source, offset, source.size - offset)).toString()
        } catch (_: Exception) {
            throw IllegalArgumentException("Subtitle encoding is invalid or unsupported. Use UTF-8 or UTF-16 with BOM.")
        }
        require(decoded.length <= SubtitleDocumentLimits.MAX_SOURCE_CHARACTERS) {
            "Subtitle file exceeds the supported text size limit."
        }
        return decoded.removePrefix("\uFEFF")
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
}
