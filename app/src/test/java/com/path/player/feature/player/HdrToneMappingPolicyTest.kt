package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The HDR decision is a real rendering choice, so every branch is pinned here: an SDR source must
 * never be tone-mapped, an HDR display must never be down-converted, and the SDR fallback must be
 * reported as lossy instead of being presented as normal playback.
 */
class HdrToneMappingPolicyTest {

    private fun decide(
        sourceIsHdr: Boolean = true,
        displayHdrSupported: Boolean = false,
        apiLevel: Int = 34,
        codecToneMapSupported: Boolean = false,
        openGlToneMapAvailable: Boolean = true
    ) = HdrToneMappingPolicy.decide(
        sourceIsHdr = sourceIsHdr,
        displayHdrSupported = displayHdrSupported,
        apiLevel = apiLevel,
        codecToneMapSupported = codecToneMapSupported,
        openGlToneMapAvailable = openGlToneMapAvailable
    )

    @Test
    fun `an SDR source is never tone mapped`() {
        listOf(true, false).forEach { displayHdr ->
            listOf(26, 31, 36).forEach { api ->
                listOf(true, false).forEach { codec ->
                    assertEquals(
                        HdrToneMapStrategy.NONE_SDR,
                        decide(sourceIsHdr = false, displayHdrSupported = displayHdr, apiLevel = api, codecToneMapSupported = codec).strategy
                    )
                }
            }
        }
    }

    @Test
    fun `an HDR display keeps HDR untouched`() {
        assertEquals(HdrToneMapStrategy.PASSTHROUGH_HDR, decide(displayHdrSupported = true).strategy)
    }

    @Test
    fun `the HDR display wins over a tone mapping codec`() {
        val decision = decide(displayHdrSupported = true, apiLevel = 34, codecToneMapSupported = true)
        assertEquals(HdrToneMapStrategy.PASSTHROUGH_HDR, decision.strategy)
        assertFalse(decision.toneMapsToSdr)
    }

    @Test
    fun `an SDR display with a tone mapping codec uses MediaCodec`() {
        assertEquals(HdrToneMapStrategy.TONE_MAP_MEDIACODEC, decide(apiLevel = 31, codecToneMapSupported = true).strategy)
    }

    @Test
    fun `MediaCodec tone mapping is unavailable one API below the floor`() {
        val decision = decide(apiLevel = 30, codecToneMapSupported = true)
        assertEquals(HdrToneMapStrategy.TONE_MAP_OPENGL, decision.strategy)
    }

    @Test
    fun `an SDR display without codec support falls back to OpenGL`() {
        assertEquals(HdrToneMapStrategy.TONE_MAP_OPENGL, decide(apiLevel = 34, codecToneMapSupported = false).strategy)
    }

    @Test
    fun `OpenGL is the default when the codec cannot tone map`() {
        val decision = HdrToneMappingPolicy.decide(
            sourceIsHdr = true,
            displayHdrSupported = false,
            apiLevel = 34,
            codecToneMapSupported = false
        )
        assertEquals(HdrToneMapStrategy.TONE_MAP_OPENGL, decision.strategy)
    }

    @Test
    fun `no tone mapper at all produces the lossy SDR fallback`() {
        val decision = decide(apiLevel = 30, codecToneMapSupported = false, openGlToneMapAvailable = false)
        assertEquals(HdrToneMapStrategy.SDR_FALLBACK, decision.strategy)
        assertTrue(decision.isLossyFallback)
        assertTrue(decision.toneMapsToSdr)
    }

    @Test
    fun `the MediaCodec path does not require OpenGL`() {
        val decision = decide(apiLevel = 34, codecToneMapSupported = true, openGlToneMapAvailable = false)
        assertEquals(HdrToneMapStrategy.TONE_MAP_MEDIACODEC, decision.strategy)
    }

    @Test
    fun `only the three SDR conversions report tone mapping`() {
        val mapped = HdrToneMapStrategy.entries.filter { strategy ->
            HdrToneMapDecision(strategy, "r").toneMapsToSdr
        }
        assertEquals(
            listOf(
                HdrToneMapStrategy.TONE_MAP_MEDIACODEC,
                HdrToneMapStrategy.TONE_MAP_OPENGL,
                HdrToneMapStrategy.SDR_FALLBACK
            ),
            mapped
        )
    }

    @Test
    fun `only the SDR fallback is flagged lossy`() {
        val lossy = HdrToneMapStrategy.entries.filter { HdrToneMapDecision(it, "r").isLossyFallback }
        assertEquals(listOf(HdrToneMapStrategy.SDR_FALLBACK), lossy)
    }

    @Test
    fun `every strategy carries a Persian label`() {
        HdrToneMapStrategy.entries.forEach { strategy ->
            assertTrue("$strategy label is blank", strategy.label.isNotBlank())
            assertTrue("$strategy label must be Persian: ${strategy.label}", strategy.label.any { it in '\u0600'..'\u06FF' })
        }
    }

    @Test
    fun `every branch explains itself`() {
        val decisions = listOf(
            decide(sourceIsHdr = false),
            decide(displayHdrSupported = true),
            decide(apiLevel = 34, codecToneMapSupported = true),
            decide(apiLevel = 34, codecToneMapSupported = false),
            decide(apiLevel = 30, codecToneMapSupported = false, openGlToneMapAvailable = false)
        )
        decisions.forEach { decision ->
            assertTrue("${decision.strategy} has no reason", decision.reason.isNotBlank())
            assertTrue("${decision.strategy} reason must be Persian", decision.reason.any { it in '\u0600'..'\u06FF' })
        }
    }

    @Test
    fun `a non-positive API level is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { decide(apiLevel = 0) }
    }

    @Test
    fun `the lowest accepted API level is one`() {
        assertEquals(HdrToneMapStrategy.TONE_MAP_OPENGL, decide(apiLevel = 1).strategy)
    }

    @Test
    fun `the decision is deterministic for identical inputs`() {
        val first = decide(apiLevel = 34, codecToneMapSupported = true)
        val second = decide(apiLevel = 34, codecToneMapSupported = true)
        assertEquals(first, second)
    }

    @Test
    fun `the MediaCodec floor constant matches the documented Android 12 release`() {
        assertEquals(31, HdrToneMappingPolicy.MEDIACODEC_TONE_MAP_MIN_API)
    }
}
