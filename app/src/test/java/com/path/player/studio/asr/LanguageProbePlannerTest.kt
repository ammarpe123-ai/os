package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageProbePlannerTest {
    @Test
    fun `long media gets three bounded non overlapping windows`() {
        val windows = LanguageProbePlanner.plan(durationMs = 10 * 60_000L)
        assertEquals(3, windows.size)
        assertTrue(windows.all { it.durationMs <= LanguageProbePlanner.DEFAULT_WINDOW_MS })
        assertTrue(windows.sumOf { it.durationMs } <= LanguageProbePlanner.MAX_TOTAL_PROBE_MS)
        windows.zipWithNext().forEach { (left, right) ->
            assertTrue(right.startMs >= left.endMs)
        }
        assertTrue(windows.all { it.startMs >= 60_000L })
    }

    @Test
    fun `medium media gets two non overlapping windows`() {
        val windows = LanguageProbePlanner.plan(durationMs = 30_000L)
        assertEquals(2, windows.size)
        assertTrue(windows.all { it.endMs <= 30_000L })
        assertTrue(windows[1].startMs >= windows[0].endMs)
    }

    @Test
    fun `short media uses one window`() {
        val windows = LanguageProbePlanner.plan(durationMs = 10_000L)
        assertEquals(1, windows.size)
        assertTrue(windows.single().endMs <= 10_000L)
    }

    @Test
    fun `very short media covers what exists`() {
        val windows = LanguageProbePlanner.plan(durationMs = 10_000L)
        assertEquals(1, windows.size)
        assertEquals(0L, windows.single().startMs)
        assertEquals(10_000L, windows.single().endMs)
    }

    @Test
    fun `unknown duration still produces a bounded window`() {
        val windows = LanguageProbePlanner.plan(durationMs = 0L)
        assertEquals(1, windows.size)
        assertEquals(LanguageProbePlanner.DEFAULT_WINDOW_MS, windows.single().durationMs)
    }

    @Test
    fun `max windows is respected`() {
        assertEquals(1, LanguageProbePlanner.plan(durationMs = 10 * 60_000L, maxWindows = 1).size)
        assertEquals(2, LanguageProbePlanner.plan(durationMs = 10 * 60_000L, maxWindows = 2).size)
    }
}
