package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SeekGesturePolicyTest {
    @Test
    fun `below slop no axis is locked`() {
        assertNull(SeekGesturePolicy.decideAxis(3f, 4f, slopPx = 8f))
    }

    @Test
    fun `horizontal movement wins only when clearly dominant`() {
        assertEquals(GestureAxis.HORIZONTAL, SeekGesturePolicy.decideAxis(40f, 10f, 8f))
        assertEquals(GestureAxis.VERTICAL, SeekGesturePolicy.decideAxis(10f, 40f, 8f))
        assertEquals(GestureAxis.VERTICAL, SeekGesturePolicy.decideAxis(20f, 20f, 8f))
    }

    @Test
    fun `short clips use their own duration as the full-width span`() {
        assertEquals(5_000L, SeekGesturePolicy.seekSpanMs(5_000L))
        assertEquals(90_000L, SeekGesturePolicy.seekSpanMs(10 * 60_000L))
        assertEquals(1_000L, SeekGesturePolicy.seekSpanMs(1_000L))
        assertEquals(1_000L, SeekGesturePolicy.seekSpanMs(400L))
    }

    @Test
    fun `half width seek is half the span`() {
        assertEquals(45_000L, SeekGesturePolicy.seekDeltaMs(500f, 1_000, 600_000L))
    }

    @Test
    fun `target is clamped to the media range`() {
        assertEquals(0L, SeekGesturePolicy.clampTarget(1_000L, -10_000L, 60_000L))
        assertEquals(60_000L, SeekGesturePolicy.clampTarget(59_000L, 10_000L, 60_000L))
    }

    @Test
    fun `zero duration only clamps below zero`() {
        assertEquals(0L, SeekGesturePolicy.clampTarget(5_000L, -10_000L, 0L))
        assertEquals(15_000L, SeekGesturePolicy.clampTarget(5_000L, 10_000L, 0L))
    }

    @Test
    fun `tracker ignores a tap and commits only a horizontal drag`() {
        val tracker = HorizontalSeekTracker()
        tracker.onDown(100f, 100f, positionMs = 30_000L, durationMs = 120_000L, seekable = true)
        assertNull(tracker.onMove(102f, 101f, widthPx = 1_000, slopPx = 8f))
        assertNull(tracker.onUp())

        tracker.onDown(100f, 100f, positionMs = 30_000L, durationMs = 120_000L, seekable = true)
        val preview = tracker.onMove(400f, 102f, widthPx = 1_000, slopPx = 8f)
        assertTrue(preview != null)
        assertEquals(57_000L, preview!!.targetMs)
        assertEquals(preview.targetMs, tracker.onUp()!!.targetMs)
    }

    @Test
    fun `vertical drag never becomes a seek`() {
        val tracker = HorizontalSeekTracker()
        tracker.onDown(100f, 100f, positionMs = 30_000L, durationMs = 120_000L, seekable = true)
        assertNull(tracker.onMove(105f, 300f, widthPx = 1_000, slopPx = 8f))
        assertNull(tracker.onUp())
        assertFalse(tracker.isTracking)
    }

    @Test
    fun `seek feedback uses ascii digits under persian locale`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("fa"))
            assertEquals("01:05", SeekGesturePolicy.clock(65_000L))
            assertTrue(SeekGesturePolicy.feedback(65_000L, 65_000L).contains("01:05"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `unseekable media ignores horizontal movement`() {
        val tracker = HorizontalSeekTracker()
        tracker.onDown(100f, 100f, positionMs = 30_000L, durationMs = 120_000L, seekable = false)
        assertNull(tracker.onMove(400f, 100f, widthPx = 1_000, slopPx = 8f))
        assertNull(tracker.onUp())
    }
}
