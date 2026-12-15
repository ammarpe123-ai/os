package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleQualityFixerTest {

    @Test
    fun `consecutive identical cues are removed`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "همان جمله"),
            SubtitleCue(2_100, 4_000, "همان جمله"),
            SubtitleCue(4_100, 6_000, "جملهٔ دیگر")
        )
        val result = SubtitleQualityFixer.removeDuplicateCues(cues)
        assertEquals(2, result.cues.size)
        assertEquals(1, result.removed)
    }

    @Test
    fun `non consecutive duplicates are kept`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "الف"),
            SubtitleCue(2_100, 4_000, "ب"),
            SubtitleCue(4_100, 6_000, "الف")
        )
        val result = SubtitleQualityFixer.removeDuplicateCues(cues)
        assertEquals(3, result.cues.size)
        assertEquals(0, result.removed)
    }

    @Test
    fun `overlap is resolved by trimming the previous cue`() {
        val cues = listOf(
            SubtitleCue(0, 3_000, "اول"),
            SubtitleCue(2_500, 5_000, "دوم")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(1, result.resolved)
        assertEquals(0, result.unresolved)
        assertEquals(2_500L, result.cues[0].endMs)
        assertEquals(2_500L, result.cues[1].startMs)
    }

    @Test
    fun `overlap is resolved by shifting the next cue when trimming is impossible`() {
        val cues = listOf(
            SubtitleCue(0, 100, "اول"),
            SubtitleCue(50, 1_000, "دوم")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(1, result.resolved)
        assertEquals(100L, result.cues[1].startMs)
        assertEquals(1_000L, result.cues[1].endMs)
    }

    @Test
    fun `ambiguous overlap is left untouched and counted`() {
        val cues = listOf(
            SubtitleCue(0, 100, "اول"),
            SubtitleCue(50, 150, "دوم")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(0, result.resolved)
        assertEquals(1, result.unresolved)
        assertEquals(50L, result.cues[1].startMs)
    }

    @Test
    fun `clean timeline is unchanged`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "الف"),
            SubtitleCue(2_100, 4_000, "ب")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(0, result.resolved)
        assertEquals(0, result.unresolved)
        assertEquals(cues, result.cues)
    }
}
