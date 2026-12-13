package com.path.player.feature.player

/**
 * Defines the resume checkpoint and initial seek rules for playback history.
 * Completed media starts over; unfinished media keeps its last non-negative position.
 */
internal object PlaybackResumePolicy {
    fun positionForHistory(currentPositionMs: Long, playbackEnded: Boolean): Long =
        if (playbackEnded) 0L else currentPositionMs.coerceAtLeast(0L)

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
