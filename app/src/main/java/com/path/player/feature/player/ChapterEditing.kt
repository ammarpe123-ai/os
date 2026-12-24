package com.path.player.feature.player

import com.path.player.studio.TranscriptInsights
import com.path.player.subtitles.SubtitleCue

/**
 * One editable chapter. Its range is expressed as a contiguous slice of the source transcript's
 * cue positions, so a chapter can only ever begin and end on a real cue. [startMs] and [endMs]
 * are copied from that slice and never rescaled.
 */
data class EditableChapter(
    val startMs: Long,
    val endMs: Long,
    val firstCueIndex: Int,
    val lastCueIndex: Int,
    val title: String
) {
    init {
        require(firstCueIndex >= 0) { "Chapter first cue must not be negative." }
        require(lastCueIndex >= firstCueIndex) { "Chapter cue range is inverted." }
        require(startMs >= 0L) { "Chapter start must not be negative." }
        require(endMs >= startMs) { "Chapter end must follow its start." }
        require(title.isNotBlank()) { "Chapter title must not be blank." }
    }

    val cueCount: Int get() = lastCueIndex - firstCueIndex + 1
}

/** Why a chapter edit was refused. Reasons are user-facing Persian text. */
enum class ChapterEditIssue(val message: String) {
    UNKNOWN_CHAPTER("این فصل در فهرست نیست."),
    BLANK_TITLE("نام فصل نمی‌تواند خالی باشد."),
    TITLE_TOO_LONG("نام فصل بیش از حد بلند است."),
    OUT_OF_RANGE("مرز انتخاب‌شده داخل این فصل نیست."),
    NOT_A_CUE_BOUNDARY("تقسیم فقط روی مرز یک cue واقعی انجام می‌شود."),
    EMPTY_CHAPTER("این تقسیم یک فصل خالی می‌سازد."),
    STALE_SOURCE("متن زیرنویس تغییر کرده است؛ فصل‌ها را دوباره بساز.")
}

sealed interface ChapterEditResult {
    data class Edited(val plan: ChapterPlan) : ChapterEditResult
    data class Rejected(val issue: ChapterEditIssue) : ChapterEditResult
}

/**
 * Immutable chapter plan over one exact transcript snapshot.
 *
 * The plan stores the cue start/end times it was built from, so every chapter boundary can be
 * verified against real cue timing and playback timestamps are never rewritten. Chapters always
 * cover the whole transcript contiguously, in cue order.
 */
data class ChapterPlan(
    val cueStarts: List<Long>,
    val cueEnds: List<Long>,
    val chapters: List<EditableChapter>
) {
    init {
        require(cueStarts.size == cueEnds.size) { "Cue start/end lists must be parallel." }
        require(cueStarts.zip(cueEnds).all { (start, end) -> start >= 0L && end > start }) {
            "Cue timing is invalid."
        }
        require(cueStarts.zipWithNext().all { (left, right) -> right >= left }) {
            "Cue timing must stay in transcript order."
        }
        if (cueStarts.isEmpty()) {
            require(chapters.isEmpty()) { "An empty transcript has no chapters." }
        } else {
            require(chapters.isNotEmpty()) { "A non-empty transcript needs at least one chapter." }
            require(chapters.first().firstCueIndex == 0) { "Chapters must start at the first cue." }
            require(chapters.last().lastCueIndex == cueStarts.lastIndex) {
                "Chapters must end at the last cue."
            }
            require(chapters.zipWithNext().all { (left, right) -> left.lastCueIndex + 1 == right.firstCueIndex }) {
                "Chapters must be contiguous and ordered."
            }
            require(chapters.all { it.lastCueIndex < cueStarts.size }) { "Chapter cue range is out of bounds." }
            require(chapters.all { it.startMs == cueStarts[it.firstCueIndex] }) {
                "A chapter must start exactly at its first cue."
            }
            require(chapters.all { it.endMs == endOfCueRange(cueEnds, it.firstCueIndex, it.lastCueIndex) }) {
                "A chapter must end exactly at its last cue."
            }
        }
    }

    val cueCount: Int get() = cueStarts.size
    val isEmpty: Boolean get() = chapters.isEmpty()

    /** Chapter markers for the player timeline. Timing is taken verbatim from the plan. */
    fun toTimeline(
        durationMs: Long,
        silences: List<SmartTimelineSilence> = emptyList(),
        resumeMs: Long? = null
    ): SmartTimeline {
        val safeDuration = durationMs.coerceAtLeast(0L)
        val markers = chapters
            .filter { it.startMs < safeDuration }
            .map { SmartTimelineMarker(it.startMs, it.title) }
        return SmartTimeline(
            durationMs = safeDuration,
            markers = markers,
            silences = silences,
            resumeMs = resumeMs?.coerceIn(0L, safeDuration)
        )
    }

    private companion object {
        fun endOfCueRange(cueEnds: List<Long>, first: Int, last: Int): Long {
            var end = cueEnds[first]
            for (index in first + 1..last) end = maxOf(end, cueEnds[index])
            return end
        }
    }
}

/**
 * Deterministic chapter editing derived only from transcript cue timing, on top of
 * [SmartTimeline]'s pause rule.
 *
 * Supported operations are rename and split. A split boundary must be the first cue of the new
 * chapter and must lie strictly inside the chosen chapter, so an empty chapter cannot be produced.
 * Nothing here detects scenes, invents titles from video content, or changes cue timing; the plan
 * is a presentation overlay and is not persisted.
 */
object ChapterEditor {
    const val MAX_TITLE_LENGTH = 80
    private const val MAX_LABEL_LENGTH = 42
    private const val FALLBACK_TITLE = "فصل"
    const val DEFAULT_GAP_MS = TranscriptInsights.DEFAULT_CHAPTER_GAP_MS

    /** Builds a plan with the same long-pause rule [SmartTimeline] uses for chapters. */
    fun fromCues(cues: List<SubtitleCue>, gapMs: Long = DEFAULT_GAP_MS): ChapterPlan {
        require(gapMs > 0L) { "Chapter gap must be positive." }
        if (cues.isEmpty()) return ChapterPlan(emptyList(), emptyList(), emptyList())
        require(cues.zipWithNext().all { (left, right) -> right.startMs >= left.startMs }) {
            "Cue indices are transcript positions; cues must already be ordered."
        }

        val starts = cues.map { it.startMs }
        val ends = cues.map { it.endMs }
        val chapters = ArrayList<EditableChapter>()
        var first = 0
        var chapterEnd = ends[0]
        for (index in 1 until cues.size) {
            if (cues[index].startMs - chapterEnd >= gapMs) {
                chapters.add(chapter(starts, ends, first, index - 1, label(cues[first].text)))
                first = index
            }
            chapterEnd = maxOf(chapterEnd, ends[index])
        }
        chapters.add(chapter(starts, ends, first, cues.lastIndex, label(cues[first].text)))
        return ChapterPlan(starts, ends, chapters)
    }

    /** Renames one chapter. Blank or over-long names are refused instead of truncated silently. */
    fun rename(plan: ChapterPlan, chapterIndex: Int, title: String): ChapterEditResult {
        val chapter = plan.chapters.getOrNull(chapterIndex)
            ?: return ChapterEditResult.Rejected(ChapterEditIssue.UNKNOWN_CHAPTER)
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return ChapterEditResult.Rejected(ChapterEditIssue.BLANK_TITLE)
        if (trimmed.length > MAX_TITLE_LENGTH) {
            return ChapterEditResult.Rejected(ChapterEditIssue.TITLE_TOO_LONG)
        }
        val updated = plan.chapters.toMutableList()
        updated[chapterIndex] = chapter.copy(title = trimmed)
        return ChapterEditResult.Edited(plan.copy(chapters = updated))
    }

    /**
     * Splits one chapter at [atCueIndex], which becomes the first cue of the new chapter.
     * [cues] must still be the transcript the plan was built from.
     */
    fun split(
        plan: ChapterPlan,
        cues: List<SubtitleCue>,
        chapterIndex: Int,
        atCueIndex: Int
    ): ChapterEditResult {
        if (!matchesSource(plan, cues)) {
            return ChapterEditResult.Rejected(ChapterEditIssue.STALE_SOURCE)
        }
        val chapter = plan.chapters.getOrNull(chapterIndex)
            ?: return ChapterEditResult.Rejected(ChapterEditIssue.UNKNOWN_CHAPTER)
        if (atCueIndex !in 0 until plan.cueCount) {
            return ChapterEditResult.Rejected(ChapterEditIssue.OUT_OF_RANGE)
        }
        if (atCueIndex == chapter.firstCueIndex) {
            return ChapterEditResult.Rejected(ChapterEditIssue.EMPTY_CHAPTER)
        }
        if (atCueIndex !in chapter.firstCueIndex..chapter.lastCueIndex) {
            return ChapterEditResult.Rejected(ChapterEditIssue.OUT_OF_RANGE)
        }
        if (plan.cueStarts[atCueIndex] <= chapter.startMs) {
            // Two cues share a start time, so the new chapter would not advance on the timeline.
            return ChapterEditResult.Rejected(ChapterEditIssue.NOT_A_CUE_BOUNDARY)
        }

        val leftLast = atCueIndex - 1
        val rightLast = chapter.lastCueIndex
        val left = EditableChapter(
            startMs = chapter.startMs,
            endMs = endOfRange(plan.cueEnds, chapter.firstCueIndex, leftLast),
            firstCueIndex = chapter.firstCueIndex,
            lastCueIndex = leftLast,
            title = chapter.title
        )
        val right = EditableChapter(
            startMs = plan.cueStarts[atCueIndex],
            endMs = endOfRange(plan.cueEnds, atCueIndex, rightLast),
            firstCueIndex = atCueIndex,
            lastCueIndex = rightLast,
            title = label(cues[atCueIndex].text)
        )
        val updated = ArrayList<EditableChapter>(plan.chapters.size + 1)
        updated.addAll(plan.chapters.subList(0, chapterIndex))
        updated.add(left)
        updated.add(right)
        updated.addAll(plan.chapters.subList(chapterIndex + 1, plan.chapters.size))
        return ChapterEditResult.Edited(plan.copy(chapters = updated))
    }

    /** Every cue index that could start a new chapter inside [chapterIndex]. */
    fun splitBoundaries(plan: ChapterPlan, chapterIndex: Int): List<Int> {
        val chapter = plan.chapters.getOrNull(chapterIndex) ?: return emptyList()
        return (chapter.firstCueIndex + 1..chapter.lastCueIndex)
            .filter { plan.cueStarts[it] > chapter.startMs }
    }

    private fun matchesSource(plan: ChapterPlan, cues: List<SubtitleCue>): Boolean =
        plan.cueCount == cues.size &&
            cues.indices.all { plan.cueStarts[it] == cues[it].startMs && plan.cueEnds[it] == cues[it].endMs }

    private fun chapter(
        starts: List<Long>,
        ends: List<Long>,
        first: Int,
        last: Int,
        title: String
    ): EditableChapter = EditableChapter(
        startMs = starts[first],
        endMs = endOfRange(ends, first, last),
        firstCueIndex = first,
        lastCueIndex = last,
        title = title
    )

    private fun endOfRange(ends: List<Long>, first: Int, last: Int): Long {
        var end = ends[first]
        for (index in first + 1..last) end = maxOf(end, ends[index])
        return end
    }

    private fun label(text: String): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return FALLBACK_TITLE
        return if (clean.length <= MAX_LABEL_LENGTH) clean else clean.take(MAX_LABEL_LENGTH).trimEnd() + "…"
    }
}
