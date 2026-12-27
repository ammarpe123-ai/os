package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscodeOutputPolicyTest {

    @Test
    fun `removing audio but getting audio is unexpected`() {
        assertTrue(TranscodeOutputPolicy.hasUnexpectedAudio(removeAudio = true, outputHasAudio = true))
        assertFalse(TranscodeOutputPolicy.hasUnexpectedAudio(removeAudio = true, outputHasAudio = false))
        assertFalse(TranscodeOutputPolicy.hasUnexpectedAudio(removeAudio = false, outputHasAudio = true))
    }

    @Test
    fun `a duration within the documented tolerance passes`() {
        assertTrue(TranscodeOutputPolicy.durationWithinTolerance(actualMs = 24_500, requestedMs = 24_000))
        assertTrue(TranscodeOutputPolicy.durationWithinTolerance(actualMs = 23_500, requestedMs = 24_000))
    }

    @Test
    fun `a grossly wrong duration is caught`() {
        assertFalse(TranscodeOutputPolicy.durationWithinTolerance(actualMs = 120_000, requestedMs = 24_000))
        assertFalse(TranscodeOutputPolicy.durationWithinTolerance(actualMs = 5_000, requestedMs = 24_000))
        assertFalse(TranscodeOutputPolicy.durationWithinTolerance(actualMs = 0, requestedMs = 24_000))
    }

    @Test
    fun `the tolerance has a floor and grows with the requested length`() {
        assertEquals(
            TranscodeOutputPolicy.MIN_DURATION_TOLERANCE_MS,
            TranscodeOutputPolicy.durationToleranceMs(1_000)
        )
        assertTrue(
            TranscodeOutputPolicy.durationToleranceMs(60_000) >
                TranscodeOutputPolicy.MIN_DURATION_TOLERANCE_MS
        )
    }

    @Test
    fun `tone mapping is only claimed when the output is no longer HDR`() {
        assertTrue(TranscodeOutputPolicy.effectiveToneMapped(toneMapAppliedToSource = true, outputStillHdr = false))
        assertFalse(TranscodeOutputPolicy.effectiveToneMapped(toneMapAppliedToSource = true, outputStillHdr = true))
        assertFalse(TranscodeOutputPolicy.effectiveToneMapped(toneMapAppliedToSource = false, outputStillHdr = false))
    }
}
