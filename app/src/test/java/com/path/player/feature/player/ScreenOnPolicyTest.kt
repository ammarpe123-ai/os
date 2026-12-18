package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenOnPolicyTest {

    @Test
    fun `keeps the screen on only while playing or buffering`() {
        assertTrue(ScreenOnPolicy.shouldKeepScreenOn(true, isPlaying = true, isBuffering = false, hasEnded = false))
        assertTrue(ScreenOnPolicy.shouldKeepScreenOn(true, isPlaying = false, isBuffering = true, hasEnded = false))
    }

    @Test
    fun `paused ended or disabled playback lets the screen sleep`() {
        assertFalse(ScreenOnPolicy.shouldKeepScreenOn(true, isPlaying = false, isBuffering = false, hasEnded = false))
        assertFalse(ScreenOnPolicy.shouldKeepScreenOn(true, isPlaying = true, isBuffering = false, hasEnded = true))
        assertFalse(ScreenOnPolicy.shouldKeepScreenOn(false, isPlaying = true, isBuffering = false, hasEnded = false))
    }
}
