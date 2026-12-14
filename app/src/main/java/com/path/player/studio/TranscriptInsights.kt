package com.path.player.studio

import com.path.player.subtitles.SubtitleCue
import java.util.Locale
import kotlin.math.sqrt

/** A chapter boundary inferred from a long pause between spoken cues. */
data class TranscriptChapter(
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val cueCount: Int
) {
    init {
        require(startMs >= 0L) { "Chapter start must not be negative." }
        require(endMs >= startMs) { "Chapter end must not precede its start." }
    }
}

/** A stretch of the timeline without speech, derived from cue gaps. */
data class SilenceSpan(val startMs: Long, val endMs: Long) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class TranscriptSummaryLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val score: Double
)

data class LanguageSuggestion(
    val languageTag: String,
    val label: String,
    val confidence: Float,
    val basis: String
)

data class SilenceInterval(
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long
)

/**
 * Deterministic, fully offline transcript analysis. These helpers only measure the cue
 * timeline the app already produced; they never invent text, summaries or languages.
 */
object TranscriptInsights {
    const val DEFAULT_CHAPTER_GAP_MS = 20_000L
    const val DEFAULT_SILENCE_MS = 1_500L
    private const val MAX_TITLE_LENGTH = 42

    fun chapters(
        cues: List<SubtitleCue>,
        gapMs: Long = DEFAULT_CHAPTER_GAP_MS
    ): List<TranscriptChapter> {
        require(gapMs > 0L) { "Chapter gap must be positive." }
        val ordered = cues.sortedBy { it.startMs }
        if (ordered.isEmpty()) return emptyList()
        val chapters = mutableListOf<TranscriptChapter>()
        var chapterStart = ordered.first().startMs
        var chapterEnd = ordered.first().endMs
        var chapterTitle = titleFor(ordered.first().text)
        var cueCount = 1
        ordered.drop(1).forEach { cue ->
            val gap = cue.startMs - chapterEnd
            if (gap >= gapMs) {
                chapters += TranscriptChapter(chapterTitle, chapterStart, chapterEnd, cueCount)
                chapterStart = cue.startMs
                chapterTitle = titleFor(cue.text)
                cueCount = 0
            }
            chapterEnd = maxOf(chapterEnd, cue.endMs)
            cueCount++
        }
        chapters += TranscriptChapter(chapterTitle, chapterStart, chapterEnd, cueCount)
        return chapters
    }

    fun silences(
        cues: List<SubtitleCue>,
        minSilenceMs: Long = DEFAULT_SILENCE_MS
    ): List<SilenceSpan> {
        require(minSilenceMs >= 0L) { "Silence threshold must not be negative." }
        val ordered = cues.sortedBy { it.startMs }
        if (ordered.isEmpty()) return emptyList()
        val spans = mutableListOf<SilenceSpan>()
        if (ordered.first().startMs >= minSilenceMs) {
            spans += SilenceSpan(0L, ordered.first().startMs)
        }
        ordered.zipWithNext { previous, next ->
            val gap = next.startMs - previous.endMs
            if (gap >= minSilenceMs) spans += SilenceSpan(previous.endMs, next.startMs)
        }
        return spans
    }

    /** Total time covered by cue text, clamped to avoid double-counting overlaps. */
    fun speechDurationMs(cues: List<SubtitleCue>): Long {
        val ordered = cues.sortedBy { it.startMs }
        var total = 0L
        var cursor = 0L
        ordered.forEach { cue ->
            val start = maxOf(cue.startMs, cursor)
            if (cue.endMs > start) {
                total += cue.endMs - start
                cursor = cue.endMs
            }
        }
        return total
    }

    private val faStopWords = setOf(
        "و", "در", "به", "از", "که", "این", "را", "با", "است", "برای", "آن", "یک",
        "می", "شود", "شد", "های", "هم", "تا", "بر", "اما", "یا", "اگر", "چه",
        "خود", "ما", "شما", "او", "آنها", "نه", "بله", "بود", "هست", "کرد", "کند"
    )
    private val enStopWords = setOf(
        "the", "a", "an", "and", "or", "but", "if", "then", "than", "that", "this",
        "these", "those", "is", "are", "was", "were", "be", "been", "being", "to",
        "of", "in", "on", "at", "for", "from", "by", "with", "as", "it", "its",
        "i", "you", "he", "she", "we", "they", "me", "him", "her", "us", "them",
        "my", "your", "his", "our", "their", "not", "no", "yes", "do", "does", "did",
        "have", "has", "had", "will", "would", "can", "could", "should", "there", "here"
    )
    private val faHints = setOf("است", "که", "این", "برای", "می", "شود", "های", "را", "با", "از")
    private val enHints = setOf("the", "and", "that", "this", "with", "from", "have", "you", "for", "are")
    private val persianSpecific = setOf('پ', 'چ', 'ژ', 'گ', 'ک', 'ی')

    /** Extractive summary: ranks existing transcript lines by word frequency, never writes text. */
    fun summarizeTranscript(cues: List<TranscriptCue>, maxLines: Int = 6): List<TranscriptSummaryLine> {
        require(maxLines in 1..30) { "Summary line limit is outside the supported range." }
        if (cues.isEmpty()) return emptyList()
        val tokenized = cues.map { cue -> tokenize(cue.text) }
        val frequency = HashMap<String, Int>()
        tokenized.forEach { tokens ->
            tokens.toSet().forEach { token -> frequency[token] = (frequency[token] ?: 0) + 1 }
        }
        val candidates = cues.indices.mapNotNull { index ->
            val tokens = tokenized[index]
            if (tokens.size < 2) return@mapNotNull null
            val informative = tokens.filter { it.length >= 2 && it !in faStopWords && it !in enStopWords }
            if (informative.isEmpty()) return@mapNotNull null
            val score = informative.sumOf { frequency[it] ?: 0 }.toDouble() /
                sqrt(informative.size.toDouble())
            if (score <= 0.0) return@mapNotNull null
            TranscriptSummaryLine(
                startMs = cues[index].startMs,
                endMs = cues[index].endMs,
                text = cues[index].text.trim(),
                score = score
            )
        }
        if (candidates.isEmpty()) return emptyList()
        val selected = candidates.sortedWith(
            compareByDescending<TranscriptSummaryLine> { it.score }
                .thenBy { it.startMs }
        ).take(maxLines)
        return selected.sortedBy { it.startMs }
    }

    /** Script and stop-word heuristic. It suggests a language, it does not translate. */
    fun suggestTranscriptLanguage(cues: List<TranscriptCue>): LanguageSuggestion? {
        val text = cues.joinToString(" ") { it.text }
        val letters = text.filter { it.isLetter() }
        if (letters.length < 20) return null
        var arabic = 0
        var latin = 0
        var cyrillic = 0
        var hebrew = 0
        var devanagari = 0
        var persianMarks = 0
        letters.forEach { character ->
            when {
                character.code in 0x0600..0x06FF || character.code in 0x0750..0x077F ||
                    character.code in 0xFB50..0xFDFF || character.code in 0xFE70..0xFEFF -> {
                    arabic++
                    if (character in persianSpecific) persianMarks++
                }
                character.code in 0x0041..0x024F -> latin++
                character.code in 0x0400..0x04FF -> cyrillic++
                character.code in 0x0590..0x05FF -> hebrew++
                character.code in 0x0900..0x097F -> devanagari++
            }
        }
        val total = (arabic + latin + cyrillic + hebrew + devanagari).coerceAtLeast(1)
        val tokens = tokenize(text)
        val faHits = tokens.count { it in faHints }
        val enHits = tokens.count { it in enHints }

        return when {
            arabic >= latin && arabic >= cyrillic && arabic >= hebrew && arabic >= devanagari -> {
                val isPersian = persianMarks > 0 || faHits >= enHits
                val share = arabic.toFloat() / total
                val confidence = (share * (if (isPersian) 1f else 0.85f)).coerceIn(0f, 1f)
                LanguageSuggestion(
                    languageTag = if (isPersian) "fa" else "ar",
                    label = if (isPersian) "فارسی" else "عربی",
                    confidence = confidence,
                    basis = if (isPersian) {
                        "خط فارسی و واژه‌های پرتکرار فارسی در متن"
                    } else {
                        "خط عربی بدون نشانه‌های ویژهٔ فارسی"
                    }
                )
            }
            latin >= cyrillic && latin >= hebrew && latin >= devanagari -> LanguageSuggestion(
                languageTag = "en",
                label = "انگلیسی (احتمالاً)",
                confidence = (latin.toFloat() / total * if (enHits > 0) 1f else 0.8f).coerceIn(0f, 1f),
                basis = "خط لاتین و واژه‌های پرتکرار انگلیسی در متن"
            )
            cyrillic >= hebrew && cyrillic >= devanagari -> LanguageSuggestion(
                languageTag = "ru",
                label = "روسی (خط سیریلیک)",
                confidence = (cyrillic.toFloat() / total).coerceIn(0f, 1f),
                basis = "خط سیریلیک؛ زبان دقیق را باید تأیید کنی"
            )
            hebrew >= devanagari -> LanguageSuggestion(
                languageTag = "he",
                label = "عبری (خط عبری)",
                confidence = (hebrew.toFloat() / total).coerceIn(0f, 1f),
                basis = "خط عبری؛ زبان دقیق را باید تأیید کنی"
            )
            else -> LanguageSuggestion(
                languageTag = "hi",
                label = "هندی (خط دوناگری)",
                confidence = (devanagari.toFloat() / total).coerceIn(0f, 1f),
                basis = "خط دوناگری؛ زبان دقیق را باید تأیید کنی"
            )
        }
    }

    /** Cue gaps longer than [minSilenceMs], optionally clamped to a known media duration. */
    fun detectTranscriptSilences(
        cues: List<TranscriptCue>,
        minSilenceMs: Long = 2_000L,
        durationMs: Long = 0L,
        maxIntervals: Int = 500
    ): List<SilenceInterval> {
        require(minSilenceMs in 200L..120_000L) { "Silence threshold is outside the supported range." }
        require(maxIntervals in 1..5_000) { "Silence interval limit is outside the supported range." }
        if (cues.isEmpty()) return emptyList()
        val ordered = cues.sortedBy { it.startMs }
        val intervals = ArrayList<SilenceInterval>()
        fun add(start: Long, end: Long) {
            if (intervals.size >= maxIntervals) return
            val safeStart = start.coerceAtLeast(0L)
            val safeEnd = end.coerceAtLeast(safeStart)
            if (safeEnd - safeStart >= minSilenceMs) {
                intervals += SilenceInterval(safeStart, safeEnd, safeEnd - safeStart)
            }
        }
        add(0L, ordered.first().startMs)
        for (index in 1 until ordered.size) {
            add(ordered[index - 1].endMs, ordered[index].startMs)
        }
        if (durationMs > ordered.last().endMs) {
            add(ordered.last().endMs, durationMs)
        }
        return intervals
    }

    /** Number of informative words, used to explain how much text the analysis saw. */
    fun informativeTranscriptWordCount(cues: List<TranscriptCue>): Int =
        cues.sumOf { cue ->
            tokenize(cue.text).count { it.length >= 2 && it !in faStopWords && it !in enStopWords }
        }

    private fun tokenize(text: String): List<String> {
        val normalized = buildString {
            text.lowercase(Locale.ROOT).forEach { character ->
                when {
                    character.isLetterOrDigit() -> append(character)
                    else -> append(' ')
                }
            }
        }
        return normalized.split(' ').filter { it.isNotBlank() }
    }

    private fun titleFor(text: String): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return "فصل"
        return if (clean.length <= MAX_TITLE_LENGTH) clean else clean.take(MAX_TITLE_LENGTH).trimEnd() + "…"
    }
}
