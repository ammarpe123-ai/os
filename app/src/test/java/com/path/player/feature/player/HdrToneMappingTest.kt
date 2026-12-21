package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HdrToneMappingTest {

    @Test
    fun `sdr source needs no mapping`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = false,
            displayHdrSupported = false,
            apiLevel = 33,
            codecToneMapSupported = false
        )
        assertEquals(HdrToneMapStrategy.NONE_SDR, decision.strategy)
        assertFalse(decision.toneMapsToSdr)
    }

    @Test
    fun `hdr source on hdr display keeps hdr`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = true,
            displayHdrSupported = true,
            apiLevel = 33,
            codecToneMapSupported = true
        )
        assertEquals(HdrToneMapStrategy.PASSTHROUGH_HDR, decision.strategy)
        assertFalse(decision.toneMapsToSdr)
    }

    @Test
    fun `hdr source on sdr display prefers mediacodec tone mapping on api 31 plus`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = true,
            displayHdrSupported = false,
            apiLevel = 31,
            codecToneMapSupported = true
        )
        assertEquals(HdrToneMapStrategy.TONE_MAP_MEDIACODEC, decision.strategy)
        assertTrue(decision.toneMapsToSdr)
        assertFalse(decision.isLossyFallback)
    }

    @Test
    fun `hdr source on old api falls back to opengl tone mapping`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = true,
            displayHdrSupported = false,
            apiLevel = 26,
            codecToneMapSupported = true
        )
        assertEquals(HdrToneMapStrategy.TONE_MAP_OPENGL, decision.strategy)
        assertTrue(decision.toneMapsToSdr)
    }

    @Test
    fun `hdr source without any tone mapper uses an explicit lossy sdr fallback`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = true,
            displayHdrSupported = false,
            apiLevel = 33,
            codecToneMapSupported = false,
            openGlToneMapAvailable = false
        )
        assertEquals(HdrToneMapStrategy.SDR_FALLBACK, decision.strategy)
        assertTrue(decision.isLossyFallback)
        assertTrue(decision.reason.isNotBlank())
    }

    @Test
    fun `mediacodec tone mapping requires api 31 even when the codec claims support`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = true,
            displayHdrSupported = false,
            apiLevel = 30,
            codecToneMapSupported = true
        )
        assertEquals(HdrToneMapStrategy.TONE_MAP_OPENGL, decision.strategy)
    }
}
