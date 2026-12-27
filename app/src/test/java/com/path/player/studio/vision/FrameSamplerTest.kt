package com.path.player.studio.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameSamplerTest {

    @Test
    fun `a landscape frame is bounded by width`() {
        assertEquals(640 to 360, FrameSampler.scaledDimensions(1920, 1080, 640, 640))
    }

    @Test
    fun `a portrait frame is bounded by height, not flattened`() {
        // Regression: the old path only scaled by width and capped height to 9/16 of it, so a
        // portrait frame was shrunk into a thin letterbox sliver.
        assertEquals(360 to 640, FrameSampler.scaledDimensions(1080, 1920, 640, 640))
    }

    @Test
    fun `an extreme aspect ratio never exceeds the pixel bound`() {
        val (width, height) = FrameSampler.scaledDimensions(600, 4000, 640, 640)
        assertTrue(width in 1..640 && height in 1..640)
        assertTrue(width * height <= 640 * 640)
    }

    @Test
    fun `a small frame is not upscaled`() {
        assertEquals(320 to 240, FrameSampler.scaledDimensions(320, 240, 640, 640))
    }

    @Test
    fun `invalid dimensions collapse to zero`() {
        assertEquals(0 to 0, FrameSampler.scaledDimensions(0, 100, 640, 640))
        assertEquals(0 to 0, FrameSampler.scaledDimensions(100, 100, 0, 640))
    }

    @Test
    fun `timestamps must be non-negative and bounded`() {
        assertTrue(FrameSampler.isValidTimestamp(0L))
        assertTrue(FrameSampler.isValidTimestamp(5_000L))
        assertFalse(FrameSampler.isValidTimestamp(-1L))
        assertFalse(FrameSampler.isValidTimestamp(Long.MAX_VALUE))
    }

    @Test
    fun `even timestamps stay inside the clip`() {
        val timestamps = FrameSampler.evenTimestamps(10_000L, 6)
        assertEquals(6, timestamps.size)
        assertTrue(timestamps.first() > 0L && timestamps.last() < 10_000L)
        assertTrue(timestamps.zipWithNext().all { (a, b) -> a <= b })
    }
}
