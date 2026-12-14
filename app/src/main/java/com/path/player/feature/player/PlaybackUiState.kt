package com.path.player.feature.player

import androidx.media3.common.Player

/**
 * Immutable presentation snapshot of the active Media3 player.
 * The service remains the source of truth; this model is only UI state.
 */
internal data class PlaybackUiState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasEnded: Boolean = false
) {
    fun normalized(): PlaybackUiState {
        val duration = durationMs.coerceAtLeast(0L)
        val position = positionMs.coerceAtLeast(0L)
            .let { if (duration > 0L) it.coerceAtMost(duration) else it }
        return copy(positionMs = position, durationMs = duration)
    }

    companion object {
        fun from(player: Player): PlaybackUiState =
            PlaybackUiState(
                positionMs = player.currentPosition,
                durationMs = player.duration.takeIf { it > 0L } ?: 0L,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                hasEnded = player.playbackState == Player.STATE_ENDED
            ).normalized()
    }
}
