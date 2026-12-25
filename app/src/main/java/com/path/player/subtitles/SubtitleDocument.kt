package com.path.player.subtitles

import java.util.Locale

data class SubtitleCue(val startMs: Long, val endMs: Long, val text: String, val identifier: String? = null, val settings: String? = null)
data class SubtitleDocument(
    val cues: List<SubtitleCue>,
    val sourceFormat: SubtitleFormat,
    val headerBlocks: List<String> = emptyList(),
    /** Blocks that were not valid cues; they are reported instead of disappearing silently. */
    val warnings: List<String> = emptyList(),
    /**
     * Metadata lines of the WebVTT signature block (`Kind:`, `Language:`, ...). They are only
     * valid directly under `WEBVTT`, so they are kept apart from [headerBlocks] and re-emitted
     * there instead of being lost on every rewrite.
     */
    val headerLines: List<String> = emptyList()
)
enum class SubtitleFormat { SRT, WEBVTT }

/** Defensive bounds for untrusted subtitle documents. */
internal object SubtitleDocumentLimits {
    const val MAX_SOURCE_CHARACTERS = 4 * 1024 * 1024
    const val MAX_CUES = 50_000
    const val MAX_CUE_TEXT_CHARACTERS = 16 * 1024
    const val MAX_LINE_CHARACTERS = 4 * 1024
    const val MAX_HEADER_LINES = 16
}

object SubtitleDocumentParser {
    fun parse(source: String, format: SubtitleFormat): SubtitleDocument {
        require(source.isNotBlank()) { "Subtitle file is empty" }
        require(source.length <= SubtitleDocumentLimits.MAX_SOURCE_CHARACTERS) {
            "Subtitle file exceeds the supported size limit."
        }
        val normalized = source.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("""\n\s*\n"""))
        val cues = mutableListOf<SubtitleCue>()
        val warnings = mutableListOf<String>()

        blocks.forEach { block ->
            val lines = block.lines()
            val timeIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeIndex < 0) {
                val trimmed = block.trim()
                val isWebVttHeader = format == SubtitleFormat.WEBVTT && (
                    trimmed.startsWith("WEBVTT") || trimmed.startsWith("NOTE") ||
                        trimmed.startsWith("STYLE") || trimmed.startsWith("REGION")
                    )
                if (!isWebVttHeader && trimmed.isNotEmpty()) {
                    warnings += "بلوک بدون خط زمان نادیده گرفته شد: ${trimmed.take(80)}"
                }
                return@forEach
            }

            val timingLine = lines[timeIndex]
            val start = parseTimestamp(timingLine.substringBefore("-->").trim())
                ?: throw IllegalArgumentException("Subtitle cue has an invalid start timestamp.")
            val rightSide = timingLine.substringAfter("-->", "")
            require(rightSide.isNotBlank()) { "Subtitle cue is missing its end timestamp." }
            val endParts = rightSide.trim().split(Regex("""\s+"""), limit = 2)
            val end = parseTimestamp(endParts.firstOrNull().orEmpty())
                ?: throw IllegalArgumentException("Subtitle cue has an invalid end timestamp.")
            require(end > start) { "Subtitle cue end must be later than its start." }

            val text = lines.drop(timeIndex + 1).joinToString("\n").trimEnd()
            require(text.isNotBlank()) { "Subtitle cue text cannot be empty." }
            require(text.length <= SubtitleDocumentLimits.MAX_CUE_TEXT_CHARACTERS) {
                "Subtitle cue text exceeds the supported length limit."
            }
            require(text.lineSequence().all { it.length <= SubtitleDocumentLimits.MAX_LINE_CHARACTERS }) {
                "Subtitle cue contains a line that is too long."
            }
            require(cues.size < SubtitleDocumentLimits.MAX_CUES) {
                "Subtitle file contains too many cues."
            }

            val identifier = lines.take(timeIndex).lastOrNull()?.trim()
                ?.takeIf { it.isNotBlank() && it != "WEBVTT" }
            val settings = endParts.getOrNull(1)?.takeIf { it.isNotBlank() }
            cues += SubtitleCue(start, end, text, identifier, settings)
        }

        require(cues.isNotEmpty()) { "No valid subtitle cues were found" }
        val orderedCues = cues.sortedBy { it.startMs }
        val headerBlocks = if (format == SubtitleFormat.WEBVTT) {
            blocks.map { it.trim() }.filter { block ->
                block.startsWith("STYLE") || block.startsWith("REGION") || block.startsWith("NOTE")
            }
        } else emptyList()
        val headerLines = if (format == SubtitleFormat.WEBVTT) {
            webVttHeaderLines(blocks)
        } else emptyList()
        return SubtitleDocument(orderedCues, format, headerBlocks, warnings, headerLines)
    }

    /**
     * The `WEBVTT` signature block may carry metadata lines (`Kind:`, `Language:`). They belong
     * directly under the signature, so they are captured separately from the STYLE/REGION/NOTE
     * blocks; a line containing `-->` is dropped because it would be read as a cue on re-parse.
     */
    private fun webVttHeaderLines(blocks: List<String>): List<String> {
        val first = blocks.firstOrNull()?.trim() ?: return emptyList()
        if (!first.startsWith("WEBVTT")) return emptyList()
        return first.lines()
            .drop(1)
            .map { it.trimEnd() }
            .filter { it.isNotBlank() && !it.contains("-->") }
            .take(SubtitleDocumentLimits.MAX_HEADER_LINES)
    }

    private fun parseTimestamp(value: String): Long? {
        val parts = value.replace(',', '.').split(':')
        val hours: Long
        val minutes: Long
        val secondsPart: String
        when (parts.size) {
            2 -> {
                hours = 0L
                minutes = parts[0].toLongOrNull() ?: return null
                secondsPart = parts[1]
            }
            3 -> {
                hours = parts[0].toLongOrNull() ?: return null
                minutes = parts[1].toLongOrNull() ?: return null
                secondsPart = parts[2]
            }
            else -> return null
        }
        val secondParts = secondsPart.split('.')
        if (secondParts.size != 2 || secondParts[0].length != 2 || secondParts[1].length != 3) return null
        val seconds = secondParts[0].toLongOrNull() ?: return null
        val millis = secondParts[1].toLongOrNull() ?: return null
        if (hours < 0L || minutes < 0L || minutes > 59 || seconds < 0L || seconds > 59 ||
            millis < 0L
        ) return null
        return runCatching {
            val totalMinutes = Math.addExact(Math.multiplyExact(hours, 60L), minutes)
            val totalSeconds = Math.addExact(Math.multiplyExact(totalMinutes, 60L), seconds)
            Math.addExact(Math.multiplyExact(totalSeconds, 1000L), millis)
        }.getOrNull()
    }
}

object SubtitleTiming {
    /** Positive offset delays subtitles; negative offset advances them. */
    fun applyOffset(cues: List<SubtitleCue>, offsetMs: Long): List<SubtitleCue> =
        cues.mapNotNull { cue ->
            val start = safeAdd(cue.startMs, offsetMs).coerceAtLeast(0L)
            val end = safeAdd(cue.endMs, offsetMs).coerceAtLeast(0L)
            if (end <= start) null else cue.copy(startMs = start, endMs = end)
        }

    private fun safeAdd(value: Long, offset: Long): Long =
        try {
            Math.addExact(value, offset)
        } catch (_: ArithmeticException) {
            if (offset >= 0L) Long.MAX_VALUE else Long.MIN_VALUE
        }
}

/**
 * A blank line terminates an SRT/VTT cue, so cue text that contains one would split the file
 * and shift every later cue. Blank lines carry no subtitle content, so export drops them and
 * normalises the line endings instead of refusing the whole file.
 */
object SubtitleCueTextExport {
    fun sanitize(text: String): String = text
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lineSequence()
        .filter { it.isNotBlank() }
        .joinToString("\n") { it.trimEnd() }
}

private fun exportableCues(cues: List<SubtitleCue>): List<SubtitleCue> =
    cues.map { cue -> cue.copy(text = SubtitleCueTextExport.sanitize(cue.text)) }

private fun validateSubtitleCuesForExport(cues: List<SubtitleCue>) {
    require(cues.size <= SubtitleDocumentLimits.MAX_CUES) { "Subtitle document contains too many cues." }
    require(cues.zipWithNext().all { (first, second) -> first.startMs <= second.startMs }) {
        "Subtitle cues must be ordered by start time before export."
    }
    cues.forEach { cue ->
        require(cue.startMs >= 0L && cue.endMs > cue.startMs) { "Subtitle cue has an invalid time range." }
        require(cue.text.isNotBlank()) { "Subtitle cue text cannot be empty." }
        require(cue.text.length <= SubtitleDocumentLimits.MAX_CUE_TEXT_CHARACTERS) {
            "Subtitle cue text exceeds the supported length limit."
        }
        require(cue.text.lineSequence().all { it.length <= SubtitleDocumentLimits.MAX_LINE_CHARACTERS }) {
            "Subtitle cue contains a line that is too long."
        }
    }
}

object WebVttWriter {
    fun write(
        cues: List<SubtitleCue>,
        headerBlocks: List<String> = emptyList(),
        headerLines: List<String> = emptyList()
    ): String {
        val safeCues = exportableCues(cues)
        validateSubtitleCuesForExport(safeCues)
        val safeHeaderLines = headerLines
            .map { it.trimEnd() }
            .filter { it.isNotBlank() && !it.contains("-->") }
            .take(SubtitleDocumentLimits.MAX_HEADER_LINES)
        return buildString {
            append("WEBVTT")
            safeHeaderLines.forEach { append('\n').append(it) }
            append("\n\n")
            headerBlocks.forEach { append(it).append("\n\n") }
            safeCues.forEach { cue ->
                cue.identifier?.takeIf { it.isNotBlank() }?.let { append(it).append('\n') }
                append(format(cue.startMs)).append(" --> ").append(format(cue.endMs))
                cue.settings?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
                append('\n').append(cue.text).append("\n\n")
            }
        }
    }

    private fun format(value: Long): String {
        val safe = value.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1_000
        val millis = safe % 1_000
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
    }
}

object SrtWriter {
    fun write(cues: List<SubtitleCue>): String {
        val safeCues = exportableCues(cues)
        validateSubtitleCuesForExport(safeCues)
        return safeCues.mapIndexed { index, cue ->
            "${index + 1}\n${format(cue.startMs)} --> ${format(cue.endMs)}\n${cue.text}"
        }.joinToString("\n\n", postfix = if (safeCues.isEmpty()) "" else "\n")
    }

    private fun format(value: Long): String {
        val safe = value.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1_000
        val millis = safe % 1_000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}
