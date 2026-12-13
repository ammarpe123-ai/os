package com.path.player.studio

import com.path.player.library.normalizeLibrarySearchText
import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleDocumentParser
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.SubtitleTiming
import com.path.player.subtitles.WebVttWriter

enum class TranscriptSource { IMPORTED, MANUAL, LOCAL_ASR, REMOTE_ASR }

data class TranscriptCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
) {
    init {
        require(startMs >= 0L) { "Transcript cue start cannot be negative." }
        require(endMs > startMs) { "Transcript cue end must follow its start." }
        require(text.isNotBlank()) { "Transcript cue text cannot be blank." }
    }
}

data class VideoTranscript(
    val mediaUri: String,
    val languageTag: String,
    val cues: List<TranscriptCue>,
    val source: TranscriptSource,
    val updatedAtMs: Long
) {
    init {
        require(mediaUri.isNotBlank()) { "Transcript media URI cannot be blank." }
        require(languageTag.length <= 24) { "Transcript language tag is too long." }
        require(updatedAtMs >= 0L) { "Transcript timestamp cannot be negative." }
        require(cues.zipWithNext().all { (left, right) -> right.startMs >= left.startMs }) {
            "Transcript cues must be ordered by start time."
        }
    }

    val isUsable: Boolean get() = cues.isNotEmpty()

    fun toSubtitleCues(): List<SubtitleCue> =
        cues.map { SubtitleCue(it.startMs, it.endMs, it.text) }

    companion object {
        fun fromDocument(
            mediaUri: String,
            languageTag: String,
            cues: List<SubtitleCue>,
            source: TranscriptSource,
            updatedAtMs: Long
        ): VideoTranscript = VideoTranscript(
            mediaUri = mediaUri,
            languageTag = languageTag,
            cues = cues.sortedBy { it.startMs }
                .map { TranscriptCue(it.startMs, it.endMs, it.text) },
            source = source,
            updatedAtMs = updatedAtMs
        )
    }
}

object TranscriptImport {
    fun parseSubtitle(
        text: String,
        format: SubtitleFormat,
        mediaUri: String,
        languageTag: String,
        source: TranscriptSource = TranscriptSource.IMPORTED,
        updatedAtMs: Long = System.currentTimeMillis()
    ): VideoTranscript {
        val document = SubtitleDocumentParser.parse(text, format)
        return VideoTranscript.fromDocument(mediaUri, languageTag, document.cues, source, updatedAtMs)
    }

    fun exportSrt(transcript: VideoTranscript): String = SrtWriter.write(transcript.toSubtitleCues())

    fun exportVtt(transcript: VideoTranscript): String = WebVttWriter.write(transcript.toSubtitleCues())
}

data class TranscriptHit(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val score: Int
)

/** Indexes normalized transcript text once so repeated searches stay responsive. */
class TranscriptSearchIndex(val transcript: VideoTranscript) {
    private val normalizedText = transcript.cues.map { normalizeLibrarySearchText(it.text) }

    fun search(query: String, limit: Int = 100): List<TranscriptHit> {
        require(limit in 1..1_000) { "Search limit is outside the supported range." }
        val normalizedQuery = normalizeLibrarySearchText(query)
        if (normalizedQuery.isBlank()) return emptyList()
        val tokens = normalizedQuery.split(' ').filter { it.isNotBlank() }
        return transcript.cues.mapIndexedNotNull { index, cue ->
            val text = normalizedText[index]
            val phraseMatch = text.contains(normalizedQuery)
            if (!phraseMatch && !tokens.all { text.contains(it) }) return@mapIndexedNotNull null
            val score = when {
                text == normalizedQuery -> 100
                text.startsWith(normalizedQuery) -> 80
                phraseMatch -> 60
                else -> 40
            } + tokens.count { text.contains(it) }
            TranscriptHit(index, cue.startMs, cue.endMs, cue.text, score)
        }.sortedWith(
            compareByDescending<TranscriptHit> { it.score }.thenBy { it.startMs }
        ).take(limit)
    }
}

object TranscriptSearch {
    fun search(transcript: VideoTranscript, query: String, limit: Int = 100): List<TranscriptHit> =
        TranscriptSearchIndex(transcript).search(query, limit)
}

enum class ChapterBasis { SUBTITLE_GAP, MANUAL }

data class DetectedChapter(
    val index: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long?,
    val basis: ChapterBasis
)

/**
 * Detects coarse intervals from silence-like gaps between subtitle cues.
 * It is intentionally not presented as semantic/AI chaptering: no scene
 * understanding or online metadata is involved.
 */
object ChapterDetector {
    fun detectFromSubtitleGaps(
        cues: List<TranscriptCue>,
        minGapMs: Long = 6_000L,
        maxChapters: Int = 40
    ): List<DetectedChapter> {
        require(minGapMs in 1_000L..120_000L) { "Chapter gap threshold is outside the supported range." }
        require(maxChapters in 1..200) { "Chapter limit is outside the supported range." }
        if (cues.isEmpty()) return emptyList()
        val starts = mutableListOf(cues.first().startMs)
        for (index in 1 until cues.size) {
            if (starts.size >= maxChapters) break
            val gap = cues[index].startMs - cues[index - 1].endMs
            if (gap >= minGapMs) starts += cues[index].startMs
        }
        return starts.mapIndexed { index, start ->
            DetectedChapter(
                index = index + 1,
                title = "بخش ${index + 1} • ${formatTimestamp(start)}",
                startMs = start,
                endMs = starts.getOrNull(index + 1) ?: cues.last().endMs,
                basis = ChapterBasis.SUBTITLE_GAP
            )
        }
    }
}

data class SubtitleValidation(
    val errors: List<String>,
    val warnings: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

object SubtitleStudioEditor {
    const val MAX_CUES = 50_000
    const val MAX_TEXT_CHARACTERS = 16 * 1024

    fun shift(cues: List<SubtitleCue>, offsetMs: Long): List<SubtitleCue> =
        SubtitleTiming.applyOffset(cues, offsetMs)

    fun updateCue(
        cues: List<SubtitleCue>,
        index: Int,
        startMs: Long,
        endMs: Long,
        text: String
    ): List<SubtitleCue> {
        require(index in cues.indices) { "Cue index is outside the document." }
        require(startMs >= 0L) { "Cue start cannot be negative." }
        require(endMs > startMs) { "Cue end must follow its start." }
        require(text.isNotBlank()) { "Cue text cannot be blank." }
        val updated = cues.toMutableList()
        updated[index] = cues[index].copy(startMs = startMs, endMs = endMs, text = text.trim())
        return updated.sortedBy { it.startMs }
    }

    fun insertCue(
        cues: List<SubtitleCue>,
        afterIndex: Int,
        startMs: Long,
        endMs: Long,
        text: String
    ): List<SubtitleCue> {
        require(cues.size < MAX_CUES) { "The subtitle document already contains too many cues." }
        require(afterIndex in -1..cues.lastIndex) { "Insertion position is outside the document." }
        require(startMs >= 0L && endMs > startMs) { "New cue timing is invalid." }
        require(text.isNotBlank()) { "New cue text cannot be blank." }
        val updated = cues.toMutableList()
        updated.add(afterIndex + 1, SubtitleCue(startMs, endMs, text.trim()))
        return updated.sortedBy { it.startMs }
    }

    fun deleteCue(cues: List<SubtitleCue>, index: Int): List<SubtitleCue> {
        require(index in cues.indices) { "Cue index is outside the document." }
        return cues.filterIndexed { cueIndex, _ -> cueIndex != index }
    }

    fun mergeWithNext(cues: List<SubtitleCue>, index: Int): List<SubtitleCue> {
        require(index in 0 until cues.lastIndex) { "There is no next cue to merge." }
        val current = cues[index]
        val next = cues[index + 1]
        val mergedText = (current.text.trim() + " " + next.text.trim()).trim()
        require(mergedText.length <= MAX_TEXT_CHARACTERS) { "Merged cue text is too long." }
        val merged = current.copy(
            endMs = maxOf(current.endMs, next.endMs),
            text = mergedText
        )
        val updated = cues.toMutableList()
        updated[index] = merged
        updated.removeAt(index + 1)
        return updated
    }

    fun splitCue(cues: List<SubtitleCue>, index: Int, atMs: Long): List<SubtitleCue> {
        require(index in cues.indices) { "Cue index is outside the document." }
        val cue = cues[index]
        require(atMs > cue.startMs + 50L && atMs < cue.endMs - 50L) {
            "Split point must leave at least 50 ms on each side."
        }
        val words = cue.text.trim().split(Regex("\\s+"))
        if (words.size < 2) throw IllegalArgumentException("A single-word cue cannot be split.")
        val fraction = (atMs - cue.startMs).toDouble() / (cue.endMs - cue.startMs).toDouble()
        val splitWordIndex = (words.size * fraction).toInt().coerceIn(1, words.size - 1)
        val firstText = words.take(splitWordIndex).joinToString(" ")
        val secondText = words.drop(splitWordIndex).joinToString(" ")
        val updated = cues.toMutableList()
        updated[index] = cue.copy(endMs = atMs, text = firstText)
        updated.add(index + 1, SubtitleCue(atMs, cue.endMs, secondText))
        return updated
    }

    fun validate(cues: List<SubtitleCue>): SubtitleValidation {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if (cues.isEmpty()) errors += "زیرنویس هیچ دیالوگی ندارد."
        if (cues.size > MAX_CUES) errors += "تعداد دیالوگ‌ها از سقف مجاز بیشتر است."
        cues.forEachIndexed { index, cue ->
            val label = "دیالوگ ${index + 1}"
            if (cue.startMs < 0L) errors += "$label زمان شروع منفی دارد."
            if (cue.endMs <= cue.startMs) errors += "$label زمان پایان معتبر ندارد."
            if (cue.text.isBlank()) errors += "$label متن خالی دارد."
            if (cue.text.length > MAX_TEXT_CHARACTERS) errors += "$label متن بیش از حد طولانی دارد."
            if (cue.endMs - cue.startMs < 300L) warnings += "$label کمتر از ۳۰۰ میلی‌ثانیه نمایش داده می‌شود."
            if (cue.text.length > 220) warnings += "$label برای یک نمایش، متن بلندی دارد."
        }
        cues.zipWithNext().forEachIndexed { index, (left, right) ->
            if (right.startMs < left.startMs) {
                errors += "ترتیب زمانی دیالوگ ${index + 1} و ${index + 2} معتبر نیست."
            }
            if (right.startMs < left.endMs) {
                warnings += "دیالوگ ${index + 1} و ${index + 2} هم‌پوشانی زمانی دارند."
            }
        }
        return SubtitleValidation(errors.distinct(), warnings.distinct())
    }

    fun exportSrt(cues: List<SubtitleCue>): String = SrtWriter.write(cues)

    fun exportVtt(cues: List<SubtitleCue>): String = WebVttWriter.write(cues)

    fun parseSrt(text: String): List<SubtitleCue> =
        SubtitleDocumentParser.parse(text, SubtitleFormat.SRT).cues

    fun parseVtt(text: String): List<SubtitleCue> =
        SubtitleDocumentParser.parse(text, SubtitleFormat.WEBVTT).cues
}

fun formatTimestamp(milliseconds: Long): String {
    val safe = milliseconds.coerceAtLeast(0L)
    val hours = safe / 3_600_000
    val minutes = (safe % 3_600_000) / 60_000
    val seconds = (safe % 60_000) / 1_000
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun parseTimestampInput(value: String): Long? {
    val parts = value.trim().split(':')
    if (parts.isEmpty() || parts.size > 3) return null
    val numbers = parts.map { it.trim().toLongOrNull() ?: return null }
    return when (numbers.size) {
        1 -> numbers[0] * 1_000L
        2 -> numbers[0] * 60_000L + numbers[1] * 1_000L
        else -> numbers[0] * 3_600_000L + numbers[1] * 60_000L + numbers[2] * 1_000L
    }
}
