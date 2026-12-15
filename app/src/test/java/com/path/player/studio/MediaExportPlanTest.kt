package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaExportPlanTest {

    @Test
    fun `valid range is accepted`() {
        val plan = MediaExportPlanner.plan(MediaExportRequest(60_000, 5_000, 15_000))
        assertEquals(5_000L, plan.startMs)
        assertEquals(15_000L, plan.endMs)
        assertEquals(10_000L, plan.durationMs)
        assertFalse(plan.isAudioOnly)
    }

    @Test
    fun `end is clamped to the source duration`() {
        val plan = MediaExportPlanner.plan(MediaExportRequest(30_000, 20_000, 90_000))
        assertEquals(30_000L, plan.endMs)
    }

    @Test
    fun `audio only mode is preserved`() {
        val plan = MediaExportPlanner.plan(
            MediaExportRequest(60_000, 0, 5_000, MediaExportMode.AUDIO_ONLY)
        )
        assertTrue(plan.isAudioOnly)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `reversed range is rejected`() {
        MediaExportPlanner.plan(MediaExportRequest(60_000, 10_000, 5_000))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unknown duration is rejected`() {
        MediaExportPlanner.plan(MediaExportRequest(0, 0, 5_000))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `too short clip is rejected`() {
        MediaExportPlanner.plan(MediaExportRequest(60_000, 1_000, 1_200))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `clip beyond the maximum is rejected`() {
        MediaExportPlanner.plan(
            MediaExportRequest(
                sourceDurationMs = 7L * 60L * 60L * 1_000L,
                startMs = 0,
                endMs = 7L * 60L * 60L * 1_000L
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative start is rejected`() {
        MediaExportPlanner.plan(MediaExportRequest(60_000, -1, 5_000))
    }
}
