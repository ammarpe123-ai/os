package com.path.player.feature.player

/**
 * The "keep screen on while playing" preference is a playback lease, not a permanent one.
 * Paused, ended, and merely-open player screens must be allowed to sleep to avoid battery drain.
 */
object ScreenOnPolicy {
    fun shouldKeepScreenOn(
        preferenceEnabled: Boolean,
        isPlaying: Boolean,
        isBuffering: Boolean,
        hasEnded: Boolean
    ): Boolean = preferenceEnabled && !hasEnded && (isPlaying || isBuffering)
}
