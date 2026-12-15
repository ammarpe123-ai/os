package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerTurnSegmentationTest {

    @Test
    fun `continuous speech is one turn`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "اول"),
            SubtitleCue(1_200, 2_200, "دوم"),
            SubtitleCue(2_400, 3_400, "سوم")
        )
        val report = SpeakerTurnSegmentation.segment(cues, pauseThresholdMs = 1_200)
        assertEquals(1, report.turns.size)
        assertEquals(1, report.speakerCount)
        assertEquals(listOf(0, 1, 2), report.turns.first().cueIndices)
    }

    @Test
    fun `a long pause starts a new turn`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "اول"),
            SubtitleCue(5_000, 6_000, "دوم")
        )
        val report = SpeakerTurnSegmentation.segment(cues, pauseThresholdMs = 1_200)
        assertEquals(2, report.turns.size)
        assertEquals(2, report.speakerCount)
        assertEquals(0, report.turns[0].speakerIndex)
        assertEquals(1, report.turns[1].speakerIndex)
    }

    @Test
    fun `turns alternate between two labels`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "اول"),
            SubtitleCue(3_000, 4_000, "دوم"),
            SubtitleCue(6_000, 7_000, "سوم"),
            SubtitleCue(9_000, 10_000, "چهارم")
        )
        val report = SpeakerTurnSegmentation.segment(cues, pauseThresholdMs = 1_000, maxSpeakers = 2)
        assertEquals(listOf(0, 1, 0, 1), report.turns.map { it.speakerIndex })
        assertEquals(2, report.speakerCount)
    }

    @Test
    fun `one label never alternates`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "اول"),
            SubtitleCue(5_000, 6_000, "دوم")
        )
        val report = SpeakerTurnSegmentation.segment(cues, pauseThresholdMs = 1_000, maxSpeakers = 1)
        assertEquals(1, report.turns.size)
        assertEquals(1, report.speakerCount)
    }

    @Test
    fun `empty input produces an empty report`() {
        val report = SpeakerTurnSegmentation.segment(emptyList())
        assertTrue(report.isEmpty)
        assertEquals(0, report.speakerCount)
    }

    @Test
    fun `turn times cover the cues it owns`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "اول"),
            SubtitleCue(3_000, 4_500, "دوم")
        )
        val report = SpeakerTurnSegmentation.segment(cues, pauseThresholdMs = 1_000)
        assertEquals(0L, report.turns[0].startMs)
        assertEquals(1_000L, report.turns[0].endMs)
        assertEquals(3_000L, report.turns[1].startMs)
        assertEquals(4_500L, report.turns[1].endMs)
    }
}
