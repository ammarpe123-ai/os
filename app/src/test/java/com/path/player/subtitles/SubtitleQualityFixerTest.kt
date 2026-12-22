package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleQualityFixerTest {

    @Test
    fun `overlapping identical cues are removed`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "همان جمله"),
            SubtitleCue(1_500, 4_000, "همان جمله"),
            SubtitleCue(4_100, 6_000, "جملهٔ دیگر")
        )
        val result = SubtitleQualityFixer.removeDuplicateCues(cues)
        assertEquals(2, result.cues.size)
        assertEquals(1, result.removed)
    }

    @Test
    fun `legitimate repeated dialogue at different times is kept`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "نمی‌دانم."),
            SubtitleCue(2_100, 4_000, "نمی‌دانم."),
            SubtitleCue(4_100, 6_000, "باشه.")
        )
        val result = SubtitleQualityFixer.removeDuplicateCues(cues)
        assertEquals(3, result.cues.size)
        assertEquals(0, result.removed)
    }

    @Test
    fun `simultaneous bilingual cues are not shifted`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "Hello"),
            SubtitleCue(0, 2_000, "سلام"),
            SubtitleCue(2_100, 4_000, "Next line")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(0, result.resolved)
        assertEquals(1, result.unresolved)
        assertEquals(0L, result.cues[1].startMs)
        assertEquals(2_000L, result.cues[1].endMs)
    }

    @Test
    fun `simultaneous bilingual cues with unequal durations are not shifted`() {
        val cues = listOf(
            SubtitleCue(0, 2_000, "Hello"),
            SubtitleCue(0, 2_700, "سلام، این جمله کمی طولانی‌تر است."),
            SubtitleCue(2_800, 4_000, "Next line")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(0, result.resolved)
        assertEquals(1, result.unresolved)
        assertEquals(2_700L, result.cues[1].endMs)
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

    @Test
    fun `shifting a start never reorders cues past the next one`() {
        // P must be trimmed but is too short; C can only be fixed by shifting its start to
        // P.end. Doing so would move C past N, so the repair must leave the pair unresolved
        // and keep the list ordered and writable.
        val cues = listOf(
            SubtitleCue(0, 1_000, "P"),
            SubtitleCue(100, 2_500, "C"),
            SubtitleCue(200, 2_600, "N")
        )
        val result = SubtitleQualityFixer.resolveOverlaps(cues)
        assertEquals(listOf(0L, 100L, 200L), result.cues.map { it.startMs })
        assertTrue(result.cues.zipWithNext().all { (a, b) -> a.startMs <= b.startMs })
        // SrtWriter rejects unordered cues, so this must not throw.
        SrtWriter.write(result.cues)
    }
}
