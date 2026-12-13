package com.path.player.subtitles

import java.io.InputStream

data class ValidatedSubtitleSource(
    val extension: String,
    val format: SubtitleFormat?,
    val cueCount: Int?
)

/**
 * Validates external subtitle files before they are attached to a Media3 item.
 * SRT/VTT are parsed by the supported text parser; ASS/SSA/TTML are structurally
 * checked and bounded here while Media3 remains responsible for rendering them.
 */
object SubtitleImportValidator {
    fun validate(input: InputStream, fileExtension: String): ValidatedSubtitleSource {
        val normalizedExtension = fileExtension.trim().removePrefix(".")
        val descriptor = SubtitleSourceResolver.resolve("subtitle.$normalizedExtension", null)
            ?: throw IllegalArgumentException("Unsupported subtitle format. Choose SRT, VTT, ASS, SSA or TTML.")
        return validate(input, descriptor)
    }

    fun validate(input: InputStream, descriptor: SubtitleSourceDescriptor): ValidatedSubtitleSource {
        val text = input.use(SubtitleSourceReader::read)
        require(text.isNotBlank()) { "Subtitle file is empty." }
        return when (descriptor.extension) {
            "srt" -> {
                val document = SubtitleDocumentParser.parse(text, SubtitleFormat.SRT)
                ValidatedSubtitleSource(descriptor.extension, SubtitleFormat.SRT, document.cues.size)
            }
            "vtt" -> {
                val document = SubtitleDocumentParser.parse(text, SubtitleFormat.WEBVTT)
                ValidatedSubtitleSource(descriptor.extension, SubtitleFormat.WEBVTT, document.cues.size)
            }
            "ass", "ssa" -> {
                require(Regex("(?im)^\\s*\\[Script Info]\\s*$").containsMatchIn(text)) {
                    "ASS/SSA subtitle is missing its Script Info section."
                }
                require(Regex("(?im)^\\s*\\[Events]\\s*$").containsMatchIn(text) &&
                    Regex("(?im)^\\s*Dialogue\\s*:").containsMatchIn(text)
                ) { "ASS/SSA subtitle is missing its Events or Dialogue data." }
                ValidatedSubtitleSource(descriptor.extension, null, null)
            }
            "ttml", "xml" -> {
                require(Regex("(?is)<(?:[A-Za-z_][A-Za-z0-9_.-]*:)?tt(?:\\s|>)").containsMatchIn(text) &&
                    Regex("(?is)<(?:[A-Za-z_][A-Za-z0-9_.-]*:)?body(?:\\s|>)").containsMatchIn(text) &&
                    Regex("(?is)<(?:[A-Za-z_][A-Za-z0-9_.-]*:)?p(?:\\s|>)").containsMatchIn(text)
                ) { "XML subtitle must contain a TTML tt/body/p document structure." }
                ValidatedSubtitleSource(descriptor.extension, null, null)
            }
            else -> throw IllegalArgumentException("Unsupported subtitle format.")
        }
    }
}
