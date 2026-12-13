package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackUiStateTest {

    @Test
    fun normalizesNegativePositionAndDuration() {
        assertEquals(
            PlaybackUiState(),
            PlaybackUiState(positionMs = -10L, durationMs = -20L).normalized()
        )
    }

    @Test
    fun clampsPositionToKnownDuration() {
        assertEquals(
            PlaybackUiState(positionMs = 100L, durationMs = 100L),
            PlaybackUiState(positionMs = 500L, durationMs = 100L).normalized()
        )
    }

    @Test
    fun preservesPositionWhenDurationIsUnknown() {
        assertEquals(
            PlaybackUiState(positionMs = 500L),
            PlaybackUiState(positionMs = 500L, durationMs = 0L).normalized()
        )
    }
}
