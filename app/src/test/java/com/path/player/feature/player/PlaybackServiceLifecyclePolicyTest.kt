package com.path.player.feature.player

import androidx.media3.common.Player
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackServiceLifecyclePolicyTest {

    @Test
    fun `a buffering player that is still wanted keeps the service alive`() {
        assertTrue(
            PlaybackServiceLifecyclePolicy.shouldKeepServiceAlive(
                playWhenReady = true,
                mediaItemCount = 1,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun `a playing player keeps the service alive`() {
        assertTrue(
            PlaybackServiceLifecyclePolicy.shouldKeepServiceAlive(
                playWhenReady = true,
                mediaItemCount = 3,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun `a paused player lets the service stop`() {
        assertFalse(
            PlaybackServiceLifecyclePolicy.shouldKeepServiceAlive(
                playWhenReady = false,
                mediaItemCount = 1,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun `an empty queue lets the service stop`() {
        assertFalse(
            PlaybackServiceLifecyclePolicy.shouldKeepServiceAlive(
                playWhenReady = true,
                mediaItemCount = 0,
                playbackState = Player.STATE_IDLE
            )
        )
    }

    @Test
    fun `an ended queue lets the service stop`() {
        assertFalse(
            PlaybackServiceLifecyclePolicy.shouldKeepServiceAlive(
                playWhenReady = true,
                mediaItemCount = 2,
                playbackState = Player.STATE_ENDED
            )
        )
    }
}
