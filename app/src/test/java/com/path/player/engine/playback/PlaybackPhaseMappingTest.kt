package com.path.player.engine.playback

import androidx.media3.common.Player
import ir.masir.os.core.playback.PlaybackPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackPhaseMappingTest {

    @Test
    fun generationAdvancesForEveryMediaItemTransition() {
        val tracker = PlaybackGenerationTracker()
        assertEquals(0L, tracker.current())
        tracker.onMediaItemTransition()
        assertEquals(1L, tracker.current())
        tracker.onMediaItemTransition()
        assertEquals(2L, tracker.current())
    }

    @Test
    fun idleStateMapsToIdleInsteadOfPreparing() {
        assertEquals(
            PlaybackPhase.IDLE,
            playbackPhaseFor(Player.STATE_IDLE, isPlaying = false, hasError = false)
        )
    }

    @Test
    fun bufferingStateMapsToPreparing() {
        assertEquals(
            PlaybackPhase.PREPARING,
            playbackPhaseFor(Player.STATE_BUFFERING, isPlaying = false, hasError = false)
        )
    }

    @Test
    fun readyStateDistinguishesPlayingAndPaused() {
        assertEquals(
            PlaybackPhase.PLAYING,
            playbackPhaseFor(Player.STATE_READY, isPlaying = true, hasError = false)
        )
        assertEquals(
            PlaybackPhase.PAUSED,
            playbackPhaseFor(Player.STATE_READY, isPlaying = false, hasError = false)
        )
    }

    @Test
    fun endedAndErrorStatesHavePriority() {
        assertEquals(
            PlaybackPhase.ENDED,
            playbackPhaseFor(Player.STATE_ENDED, isPlaying = false, hasError = false)
        )
        assertEquals(
            PlaybackPhase.FAILED,
            playbackPhaseFor(Player.STATE_IDLE, isPlaying = false, hasError = true)
        )
    }
}
