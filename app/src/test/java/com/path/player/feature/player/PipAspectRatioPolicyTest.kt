package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PipAspectRatioPolicyTest {

    @Test
    fun `landscape video keeps its real ratio`() {
        assertEquals(PipAspectRatioPolicy.Aspect(16, 9), PipAspectRatioPolicy.aspect(1920, 1080))
    }

    @Test
    fun `portrait video stays portrait`() {
        assertEquals(PipAspectRatioPolicy.Aspect(9, 16), PipAspectRatioPolicy.aspect(1080, 1920))
    }

    @Test
    fun `rotation swaps width and height`() {
        assertEquals(PipAspectRatioPolicy.Aspect(9, 16), PipAspectRatioPolicy.aspect(1920, 1080, 90))
        assertEquals(PipAspectRatioPolicy.Aspect(9, 16), PipAspectRatioPolicy.aspect(1920, 1080, 270))
        assertEquals(PipAspectRatioPolicy.Aspect(16, 9), PipAspectRatioPolicy.aspect(1920, 1080, 180))
    }

    @Test
    fun `ultra wide and tall videos are clamped to supported limits`() {
        val wide = PipAspectRatioPolicy.aspect(3_000, 1_000)
        val tall = PipAspectRatioPolicy.aspect(1_000, 3_000)

        assertTrue(wide.width.toDouble() / wide.height <= PipAspectRatioPolicy.MAX_RATIO)
        assertTrue(tall.width.toDouble() / tall.height >= PipAspectRatioPolicy.MIN_RATIO)
    }

    @Test
    fun `missing or invalid dimensions fall back to sixteen by nine`() {
        assertEquals(PipAspectRatioPolicy.Aspect(16, 9), PipAspectRatioPolicy.aspect(0, 1080))
        assertEquals(PipAspectRatioPolicy.Aspect(16, 9), PipAspectRatioPolicy.aspect(1920, -1))
    }

    @Test
    fun `source rect is centered and bounded by the view`() {
        val rect = PipAspectRatioPolicy.sourceRect(
            viewWidth = 1000,
            viewHeight = 1000,
            aspect = PipAspectRatioPolicy.Aspect(16, 9)
        )

        assertEquals(0, rect?.left)
        assertEquals(1000, rect?.right)
        assertEquals(219, rect?.top)
        assertEquals(781, rect?.bottom)
        assertNull(PipAspectRatioPolicy.sourceRect(0, 1000, PipAspectRatioPolicy.Aspect(16, 9)))
    }
}
