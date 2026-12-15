package com.path.player.feature.player

import com.path.player.studio.TranscriptInsights
import com.path.player.studio.VideoTranscript
import com.path.player.subtitles.SubtitleCue

/** A chapter boundary the seek bar can show and jump to. */
data class SmartTimelineMarker(val positionMs: Long, val label: String)

/** A stretch without speech, used to shade the timeline. */
data class SmartTimelineSilence(val startMs: Long, val endMs: Long) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/**
 * Deterministic timeline derived only from the transcript the app already produced. It adds
 * no inference: chapters come from long pauses and silences from cue gaps. When a video has
 * no transcript the timeline is empty and the player simply keeps the plain seek bar.
 */
data class SmartTimeline(
    val durationMs: Long,
    val markers: List<SmartTimelineMarker> = emptyList(),
    val silences: List<SmartTimelineSilence> = emptyList(),
    val resumeMs: Long? = null
) {
    init {
        require(durationMs >= 0L) { "Timeline duration must not be negative." }
        require(markers.all { it.positionMs >= 0L }) { "Markers must not be negative." }
        require(markers.zipWithNext().all { (a, b) -> a.positionMs <= b.positionMs }) {
            "Markers must be ordered."
        }
        require(silences.all { it.endMs >= it.startMs }) { "Silence spans must be ordered." }
    }

    val isEmpty: Boolean get() = markers.isEmpty() && silences.isEmpty() && resumeMs == null
    val hasChapters: Boolean get() = markers.isNotEmpty()

    fun clamp(positionMs: Long): Long =
        positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))

    fun fraction(positionMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (clamp(positionMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun markerIndexAt(positionMs: Long): Int = markers.indexOfLast { it.positionMs <= positionMs }

    fun currentMarker(positionMs: Long): SmartTimelineMarker? =
        markers.getOrNull(markerIndexAt(positionMs))

    fun nextMarker(positionMs: Long): SmartTimelineMarker? =
        markers.firstOrNull { it.positionMs > positionMs }

    /**
     * The marker a "previous chapter" action should jump to. Deep inside a chapter it returns
     * that chapter's start, which matches how media players behave.
     */
    fun previousMarker(positionMs: Long): SmartTimelineMarker? {
        val index = markerIndexAt(positionMs)
        val current = markers.getOrNull(index) ?: return null
        if (positionMs - current.positionMs > RESTART_CHAPTER_THRESHOLD_MS) return current
        return markers.getOrNull(index - 1)
    }

    fun isSilentAt(positionMs: Long): Boolean =
        silences.any { positionMs >= it.startMs && positionMs < it.endMs }

    companion object {
        const val RESTART_CHAPTER_THRESHOLD_MS = 1_500L
    }
}

object SmartTimelineBuilder {
    /** Very short clips do not have useful chapters, so only silence shading is kept. */
    const val MIN_CHAPTER_DURATION_MS = 30_000L

    fun empty(durationMs: Long = 0L): SmartTimeline = SmartTimeline(durationMs.coerceAtLeast(0L))

    fun fromTranscript(
        transcript: VideoTranscript?,
        durationMs: Long,
        resumeMs: Long? = null,
        chapterGapMs: Long = TranscriptInsights.DEFAULT_CHAPTER_GAP_MS,
        minSilenceMs: Long = TranscriptInsights.DEFAULT_SILENCE_MS
    ): SmartTimeline = fromCues(
        cues = transcript?.toSubtitleCues().orEmpty(),
        durationMs = durationMs,
        resumeMs = resumeMs,
        chapterGapMs = chapterGapMs,
        minSilenceMs = minSilenceMs
    )

    fun fromCues(
        cues: List<SubtitleCue>,
        durationMs: Long,
        resumeMs: Long? = null,
        chapterGapMs: Long = TranscriptInsights.DEFAULT_CHAPTER_GAP_MS,
        minSilenceMs: Long = TranscriptInsights.DEFAULT_SILENCE_MS
    ): SmartTimeline {
        val safeDuration = durationMs.coerceAtLeast(0L)
        if (cues.isEmpty() || safeDuration <= 0L) {
            return SmartTimeline(safeDuration, resumeMs = resumeMs?.coerceIn(0L, safeDuration))
        }
        val markers = if (safeDuration < MIN_CHAPTER_DURATION_MS) {
            emptyList()
        } else {
            TranscriptInsights.chapters(cues, chapterGapMs)
                .filter { it.startMs < safeDuration }
                .map { SmartTimelineMarker(it.startMs.coerceIn(0L, safeDuration), it.title) }
                .distinctBy { it.positionMs }
                .sortedBy { it.positionMs }
        }
        val silences = TranscriptInsights.silences(cues, minSilenceMs)
            .filter { it.startMs < safeDuration }
            .map {
                SmartTimelineSilence(
                    startMs = it.startMs.coerceIn(0L, safeDuration),
                    endMs = it.endMs.coerceIn(0L, safeDuration)
                )
            }
            .filter { it.durationMs >= minSilenceMs }
        return SmartTimeline(
            durationMs = safeDuration,
            markers = markers,
            silences = silences,
            resumeMs = resumeMs?.coerceIn(0L, safeDuration)
        )
    }
}
