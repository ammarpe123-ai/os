package com.path.player.feature.player

/**
 * Defines the resume checkpoint and initial seek rules for playback history.
 * Completed media starts over; unfinished media keeps its last non-negative position.
 */
internal object PlaybackResumePolicy {
    /** A resume point this close to the end restarts instead of dropping the viewer on credits. */
    const val NEAR_END_THRESHOLD_MS = 15_000L
    const val NEAR_END_FRACTION = 0.95f

    fun positionForHistory(currentPositionMs: Long, playbackEnded: Boolean): Long =
        if (playbackEnded) 0L else currentPositionMs.coerceAtLeast(0L)

    /**
     * Smart resume: a saved position inside the last 15 s (or last 5%) of a video starts
     * over, because resuming there usually shows credits or the final frame.
     */
    fun smartResumePosition(requestedPositionMs: Long, durationMs: Long): Long {
        val position = requestedPositionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return position
        val nearEnd = position >= durationMs - NEAR_END_THRESHOLD_MS ||
            position >= (durationMs * NEAR_END_FRACTION).toLong()
        return if (nearEnd) 0L else position
    }

    fun initialPosition(
        requestedResumePositionMs: Long?,
        currentMediaPositionMs: Long,
        isSameMedia: Boolean
    ): Long = when {
        requestedResumePositionMs != null -> requestedResumePositionMs.coerceAtLeast(0L)
        isSameMedia -> currentMediaPositionMs.coerceAtLeast(0L)
        else -> 0L
    }
}
