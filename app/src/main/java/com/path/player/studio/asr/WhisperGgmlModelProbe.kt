package com.path.player.studio.asr

import java.io.File
import java.io.RandomAccessFile

/** Container detected from the first bytes of a Whisper model file. */
enum class WhisperModelFormat { WHISPER_GGML, LEGACY_GGML_VARIANT, GGUF, UNKNOWN }

/**
 * Result of a structural header probe. It never runs inference and never claims
 * that a model can be executed by this build.
 */
data class WhisperModelProbeResult(
    val format: WhisperModelFormat,
    val sizeBytes: Long,
    val vocabularySize: Int?,
    val audioContext: Int?,
    val audioState: Int?,
    val detail: String
) {
    /** True only for the legacy ggml layout whisper.cpp loads. */
    val compatibleWithWhisperCpp: Boolean
        get() = format == WhisperModelFormat.WHISPER_GGML ||
            format == WhisperModelFormat.LEGACY_GGML_VARIANT
}

/**
 * Recognises the ggml header of an OpenAI Whisper model converted for
 * whisper.cpp. This is a real, testable integration boundary: it lets the UI
 * tell a user "this is a valid whisper.cpp model, but this build has no native
 * whisper runtime" instead of pretending the file is runnable or rejecting it
 * as corrupt.
 *
 * The first field is a little-endian int32 magic. For whisper.cpp's legacy
 * format it is `0x67676d6c` ("ggml"), which appears on disk as the bytes
 * `6c 6d 67 67` ("lmgg"). The following int32s are n_vocab, n_audio_ctx and
 * n_audio_state for the legacy layout.
 */
object WhisperGgmlModelProbe {
    const val HEADER_BYTES = 16
    private const val MAGIC_GGML = 0x67676d6c
    private const val MAGIC_GGMF = 0x67676d66
    private const val MAGIC_GGJT = 0x67676a74
    private const val MAGIC_GGUF = 0x46554747

    fun inspect(file: File): WhisperModelProbeResult {
        if (!file.isFile || file.length() <= 0L) {
            return WhisperModelProbeResult(
                format = WhisperModelFormat.UNKNOWN,
                sizeBytes = 0L,
                vocabularySize = null,
                audioContext = null,
                audioState = null,
                detail = "فایل مدل وجود ندارد یا خالی است."
            )
        }
        val header = ByteArray(minOf(HEADER_BYTES.toLong(), file.length()).toInt())
        runCatching {
            RandomAccessFile(file, "r").use { it.readFully(header) }
        }
        return inspectHeader(header, file.length())
    }

    fun inspectHeader(header: ByteArray, sizeBytes: Long = 0L): WhisperModelProbeResult {
        if (header.size < 4) {
            return WhisperModelProbeResult(
                WhisperModelFormat.UNKNOWN, sizeBytes, null, null, null,
                "هدر مدل کوتاه‌تر از حد لازم است."
            )
        }
        val magic = readIntLe(header, 0)
        val format = when (magic) {
            MAGIC_GGML -> WhisperModelFormat.WHISPER_GGML
            MAGIC_GGMF, MAGIC_GGJT -> WhisperModelFormat.LEGACY_GGML_VARIANT
            MAGIC_GGUF -> WhisperModelFormat.GGUF
            else -> WhisperModelFormat.UNKNOWN
        }
        val vocabulary = readIntLe(header, 4).takeIf { it in 1..1_000_000 }
        val audioContext = readIntLe(header, 8).takeIf { it in 1..100_000 }
        val audioState = readIntLe(header, 12).takeIf { it in 1..100_000 }
        val detail = when (format) {
            WhisperModelFormat.WHISPER_GGML ->
                "هدر مدل ggml ویسپر شناسایی شد (واژگان ${vocabulary ?: "؟"}، بافت صوتی ${audioContext ?: "؟"}، بُعد ${audioState ?: "؟"})."
            WhisperModelFormat.LEGACY_GGML_VARIANT ->
                "هدر مدل ggml قدیمی شناسایی شد. این نسخهٔ ویسپر ممکن است آن را بخواند."
            WhisperModelFormat.GGUF ->
                "فایل GGUF است؛ لودر قدیمی whisper.cpp در این پروژه GGUF را نمی‌خواند."
            WhisperModelFormat.UNKNOWN ->
                "هدر مدل ggml/GGUF شناسایی نشد؛ فایل ویسپر معتبر به نظر نمی‌رسد."
        }
        return WhisperModelProbeResult(
            format = format,
            sizeBytes = sizeBytes,
            vocabularySize = vocabulary,
            audioContext = audioContext,
            audioState = audioState,
            detail = detail
        )
    }

    private fun readIntLe(bytes: ByteArray, offset: Int): Int {
        if (offset + 4 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
