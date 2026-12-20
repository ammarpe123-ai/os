package com.path.player.studio

import com.path.player.library.normalizeLibrarySearchText
import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleDocumentParser
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.SubtitleTiming
import com.path.player.subtitles.WebVttWriter
import java.util.Locale

enum class TranscriptSource { IMPORTED, MANUAL, LOCAL_ASR, REMOTE_ASR }

data class TranscriptCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    /** Engine output before Persian normalization; null when it was identical or absent. */
    val rawText: String? = null,
    /** Engine confidence for this cue; null when the engine reports none. */
    val confidence: Float? = null,
    /** Source-language text this cue was translated from; null when not translated. */
    val sourceText: String? = null
) {
    init {
        require(startMs >= 0L) { "Transcript cue start cannot be negative." }
        require(endMs > startMs) { "Transcript cue end must follow its start." }
        require(text.isNotBlank()) { "Transcript cue text cannot be blank." }
        require(confidence == null || confidence in 0f..1f) { "Confidence must be within 0..1." }
        require(sourceText == null || sourceText.isNotBlank()) { "Source text cannot be blank." }
    }

    val isLowConfidence: Boolean get() = confidence != null && confidence < LOW_CONFIDENCE_THRESHOLD

    companion object {
        const val LOW_CONFIDENCE_THRESHOLD = 0.6f
    }
}

data class VideoTranscript(
    val mediaUri: String,
    val languageTag: String,
    val cues: List<TranscriptCue>,
    val source: TranscriptSource,
    val updatedAtMs: Long,
    /** ASR engine that produced this transcript, when known. */
    val providerId: String? = null,
    /** Installed model identifier that produced this transcript, when known. */
    val modelId: String? = null,
    /** Source language this transcript was machine-translated from, when it was translated. */
    val translatedFrom: String? = null,
    /** Translation provider that produced the displayed text, when it was translated. */
    val translationProviderId: String? = null,
    /** Detected spoken language (base tag) that ASR ran on, when known. */
    val sourceLanguageTag: String? = null,
    /** Short, real provenance string for how the source language was chosen. */
    val detectionEvidence: String? = null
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

    val hasRawText: Boolean get() = cues.any { it.rawText != null && it.rawText != it.text }

    val lowConfidenceCueCount: Int get() = cues.count { it.isLowConfidence }

    fun toSubtitleCues(): List<SubtitleCue> =
        cues.map { SubtitleCue(it.startMs, it.endMs, it.text) }

    fun toRawSubtitleCues(): List<SubtitleCue> =
        cues.map { SubtitleCue(it.startMs, it.endMs, it.rawText ?: it.text) }

    fun toSourceSubtitleCues(): List<SubtitleCue> =
        cues.map { SubtitleCue(it.startMs, it.endMs, it.sourceText ?: it.rawText ?: it.text) }

    companion object {
        fun fromDocument(
            mediaUri: String,
            languageTag: String,
            cues: List<SubtitleCue>,
            source: TranscriptSource,
            updatedAtMs: Long,
            rawCues: List<SubtitleCue> = cues,
            cueConfidence: List<Float?> = emptyList(),
            providerId: String? = null,
            modelId: String? = null,
            translatedFrom: String? = null,
            translationProviderId: String? = null,
            sourceCues: List<SubtitleCue>? = null,
            sourceLanguageTag: String? = null,
            detectionEvidence: String? = null
        ): VideoTranscript {
            require(rawCues.size == cues.size) { "Raw and normalized cues must align." }
            require(sourceCues == null || sourceCues.size == cues.size) {
                "Source and translated cue lists must align."
            }
            require(cueConfidence.isEmpty() || cueConfidence.size == cues.size) {
                "Cue confidence must align with the cue list."
            }
            val entries = cues.mapIndexed { index, cue ->
                TranscriptCue(
                    startMs = cue.startMs,
                    endMs = cue.endMs,
                    text = cue.text,
                    rawText = rawCues[index].text.takeIf { it != cue.text },
                    confidence = cueConfidence.getOrNull(index),
                    sourceText = sourceCues?.getOrNull(index)?.text
                )
            }.sortedBy { it.startMs }
            return VideoTranscript(
                mediaUri = mediaUri,
                languageTag = languageTag,
                cues = entries,
                source = source,
                updatedAtMs = updatedAtMs,
                providerId = providerId,
                modelId = modelId,
                translatedFrom = translatedFrom,
                translationProviderId = translationProviderId,
                sourceLanguageTag = sourceLanguageTag,
                detectionEvidence = detectionEvidence
            )
        }
    }
}

/**
 * Rebuilds edited cues while keeping ASR and translation provenance.
 *
 * A timing-only edit keeps raw text and confidence. A text edit drops those because they
 * describe the old ASR text, but the translated cue's source text is retained. Same-size
 * timing edits fall back to position. Structural edits match what they can by start time;
 * unmatched new cues have no provenance.
 */
object TranscriptProvenance {
    fun merge(previous: List<TranscriptCue>, updated: List<SubtitleCue>): List<TranscriptCue> {
        val sortedUpdated = updated.sortedBy { it.startMs }
        val sortedPrevious = previous.sortedBy { it.startMs }
        val positional = sortedPrevious.size == sortedUpdated.size
        val byStart = previous.associateBy { it.startMs }
        return sortedUpdated.mapIndexed { index, cue ->
            val prior = byStart[cue.startMs] ?: if (positional) sortedPrevious[index] else null
            val textChanged = prior != null && cue.text != prior.text
            TranscriptCue(
                startMs = cue.startMs,
                endMs = cue.endMs,
                text = cue.text,
                rawText = prior?.rawText?.takeUnless { textChanged },
                confidence = prior?.confidence?.takeUnless { textChanged },
                sourceText = prior?.sourceText
            )
        }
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
        return updated.sortedBy { it.startMs }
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
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun parseTimestampInput(value: String): Long? {
    val normalized = normalizeTimestampDigits(value.trim())
    val parts = normalized.split(':')
    if (parts.size > 3) return null
    val numbers = parts.map { it.trim().toLongOrNull() ?: return null }
    if (numbers.any { it < 0L }) return null
    return runCatching {
        when (numbers.size) {
            1 -> Math.multiplyExact(numbers[0], 1_000L)
            2 -> Math.addExact(
                Math.multiplyExact(numbers[0], 60_000L),
                Math.multiplyExact(numbers[1], 1_000L)
            )
            else -> Math.addExact(
                Math.addExact(
                    Math.multiplyExact(numbers[0], 3_600_000L),
                    Math.multiplyExact(numbers[1], 60_000L)
                ),
                Math.multiplyExact(numbers[2], 1_000L)
            )
        }
    }.getOrNull()
}

/** Persian and Arabic-Indic digits are common in Persian input fields; normalize them for parsing. */
private fun normalizeTimestampDigits(value: String): String = buildString(value.length) {
    value.forEach { character ->
        append(
            when (character) {
                in '\u06F0'..'\u06F9' -> '0' + (character - '\u06F0')
                in '\u0660'..'\u0669' -> '0' + (character - '\u0660')
                else -> character
            }
        )
    }
}
