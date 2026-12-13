package com.path.player.feature.player

/**
 * Validated snapshot used by the UI when a user explicitly retries playback.
 * It carries no media URI or raw exception data.
 */
data class PlaybackRecoveryPlan(
    val nextAttempt: Int,
    val resumePositionMs: Long,
    val resumePlayback: Boolean
)
