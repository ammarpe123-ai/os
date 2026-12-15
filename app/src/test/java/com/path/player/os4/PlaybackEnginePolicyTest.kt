package com.path.player.os4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackEnginePolicyTest {

    @Test
    fun `clamps speed into the supported range`() {
        assertEquals(PlaybackEnginePolicy.MIN_SPEED, PlaybackEnginePolicy.clampSpeed(0.01f), 0.0001f)
        assertEquals(PlaybackEnginePolicy.MAX_SPEED, PlaybackEnginePolicy.clampSpeed(9f), 0.0001f)
        assertEquals(1.5f, PlaybackEnginePolicy.clampSpeed(1.5f), 0.0001f)
        assertEquals(PlaybackEnginePolicy.DEFAULT_SPEED, PlaybackEnginePolicy.clampSpeed(Float.NaN), 0.0001f)
    }

    @Test
    fun `presets stay inside the supported range`() {
        PlaybackEnginePolicy.speedPresets.forEach { speed ->
            assertTrue("preset $speed", PlaybackEnginePolicy.isSpeedSupported(speed))
        }
        assertTrue(PlaybackEnginePolicy.speedPresets.contains(0.25f))
        assertTrue(PlaybackEnginePolicy.speedPresets.contains(4.0f))
    }

    @Test
    fun `frame step follows frame rate and clamps extremes`() {
        assertEquals(33L, PlaybackEnginePolicy.frameStepMs(30f))
        assertEquals(17L, PlaybackEnginePolicy.frameStepMs(60f))
        assertEquals(PlaybackEnginePolicy.DEFAULT_FRAME_DURATION_MS, PlaybackEnginePolicy.frameStepMs(null))
        assertEquals(PlaybackEnginePolicy.DEFAULT_FRAME_DURATION_MS, PlaybackEnginePolicy.frameStepMs(0f))
        assertEquals(PlaybackEnginePolicy.MIN_FRAME_STEP_MS, PlaybackEnginePolicy.frameStepMs(1000f))
        assertEquals(PlaybackEnginePolicy.MAX_FRAME_STEP_MS, PlaybackEnginePolicy.frameStepMs(0.5f))
    }

    @Test
    fun `precise seek tolerance is half a frame`() {
        assertEquals(16L, PlaybackEnginePolicy.preciseSeekToleranceMs(30f))
        assertTrue(PlaybackEnginePolicy.preciseSeekToleranceMs(null) >= 1L)
    }

    @Test
    fun `decoder preference respects availability and user choice`() {
        assertEquals(
            PlaybackEnginePolicy.DecoderPreference.HARDWARE_FIRST,
            PlaybackEnginePolicy.decoderPreference(hardwareAvailable = true, preferSoftware = false)
        )
        assertEquals(
            PlaybackEnginePolicy.DecoderPreference.SOFTWARE_FIRST,
            PlaybackEnginePolicy.decoderPreference(hardwareAvailable = true, preferSoftware = true)
        )
        assertEquals(
            PlaybackEnginePolicy.DecoderPreference.SOFTWARE_FIRST,
            PlaybackEnginePolicy.decoderPreference(hardwareAvailable = false, preferSoftware = false)
        )
    }

    @Test
    fun `next speed never leaves the range`() {
        assertEquals(4.0f, PlaybackEnginePolicy.nextSpeed(3.75f, 0.5f), 0.0001f)
        assertEquals(0.25f, PlaybackEnginePolicy.nextSpeed(0.5f, -0.5f), 0.0001f)
    }

    @Test
    fun `resize mode validation uses the supported set`() {
        val supported = setOf(0, 1, 2, 3)
        assertTrue(PlaybackEnginePolicy.isValidResizeMode(2, supported))
        assertFalse(PlaybackEnginePolicy.isValidResizeMode(9, supported))
    }
}
