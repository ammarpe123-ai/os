package com.path.player.engine.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioInterruptionPolicyTest {
    @Test
    fun `headphone unplug pauses when playback is requested`() {
        assertEquals(
            AudioInterruptionAction.PAUSE,
            AudioInterruptionPolicy.forBecomingNoisy(playWhenReady = true)
        )
    }

    @Test
    fun `headphone unplug keeps an already paused player paused`() {
        assertEquals(
            AudioInterruptionAction.NONE,
            AudioInterruptionPolicy.forBecomingNoisy(playWhenReady = false)
        )
    }

    @Test
    fun `noisy event never resumes automatically`() {
        assertFalse(AudioInterruptionPolicy.shouldResumeAfterNoisy())
    }

    @Test
    fun `focus gain resumes only when the user still wanted playback`() {
        assertTrue(AudioInterruptionPolicy.shouldResumeAfterFocusGain(playWhenReady = true))
        assertFalse(AudioInterruptionPolicy.shouldResumeAfterFocusGain(playWhenReady = false))
    }
}
