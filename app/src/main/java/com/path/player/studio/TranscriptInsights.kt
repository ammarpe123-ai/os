package com.path.player.studio

import com.path.player.subtitles.SubtitleCue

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

    private fun titleFor(text: String): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return "فصل"
        return if (clean.length <= MAX_TITLE_LENGTH) clean else clean.take(MAX_TITLE_LENGTH).trimEnd() + "…"
    }
}
