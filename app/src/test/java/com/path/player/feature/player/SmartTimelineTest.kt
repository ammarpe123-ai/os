package com.path.player.feature.player

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartTimelineTest {
    private fun cue(startMs: Long, endMs: Long, text: String = "متن") =
        SubtitleCue(startMs, endMs, text)

    @Test
    fun `empty timeline has no markers and is safe at zero duration`() {
        val timeline = SmartTimelineBuilder.empty()
        assertTrue(timeline.isEmpty)
        assertFalse(timeline.hasChapters)
        assertEquals(0f, timeline.fraction(5_000L), 0f)
        assertEquals(0L, timeline.clamp(5_000L))
    }

    @Test
    fun `no cues keeps the timeline empty but keeps duration and resume`() {
        val timeline = SmartTimelineBuilder.fromCues(
            cues = emptyList(),
            durationMs = 120_000L,
            resumeMs = 30_000L
        )
        assertTrue(timeline.markers.isEmpty())
        assertTrue(timeline.silences.isEmpty())
        assertEquals(30_000L, timeline.resumeMs)
        assertEquals(120_000L, timeline.durationMs)
    }

    @Test
    fun `long pauses become chapter markers`() {
        val cues = listOf(
            cue(0L, 2_000L),
            cue(2_500L, 4_000L),
            cue(40_000L, 42_000L),
            cue(42_500L, 44_000L)
        )
        val timeline = SmartTimelineBuilder.fromCues(cues, durationMs = 60_000L)

        assertEquals(2, timeline.markers.size)
        assertEquals(0L, timeline.markers[0].positionMs)
        assertEquals(40_000L, timeline.markers[1].positionMs)
    }

    @Test
    fun `short clips keep silence shading but drop chapters`() {
        val cues = listOf(cue(0L, 1_000L), cue(10_000L, 12_000L))
        val timeline = SmartTimelineBuilder.fromCues(cues, durationMs = 20_000L)

        assertTrue(timeline.markers.isEmpty())
        assertTrue(timeline.silences.isNotEmpty())
    }

    @Test
    fun `markers and silences are clamped to the real duration`() {
        val cues = listOf(cue(0L, 1_000L), cue(50_000L, 52_000L))
        val timeline = SmartTimelineBuilder.fromCues(cues, durationMs = 45_000L)

        assertTrue(timeline.markers.all { it.positionMs <= 45_000L })
        assertTrue(timeline.silences.all { it.endMs <= 45_000L })
    }

    @Test
    fun `next and previous markers follow player semantics`() {
        val timeline = SmartTimeline(
            durationMs = 100_000L,
            markers = listOf(
                SmartTimelineMarker(0L, "یک"),
                SmartTimelineMarker(30_000L, "دو"),
                SmartTimelineMarker(70_000L, "سه")
            )
        )

        assertEquals("دو", timeline.currentMarker(45_000L)?.label)
        assertEquals("سه", timeline.nextMarker(45_000L)?.label)
        // Deep inside a chapter, "previous" restarts that chapter.
        assertEquals(30_000L, timeline.previousMarker(45_000L)?.positionMs)
        // Near the start of a chapter, "previous" moves to the prior chapter.
        assertEquals(0L, timeline.previousMarker(30_500L)?.positionMs)
        assertNull(timeline.previousMarker(0L))
        assertNull(timeline.nextMarker(99_000L))
    }

    @Test
    fun `fraction and clamp stay inside the bar`() {
        val timeline = SmartTimeline(durationMs = 200_000L)

        assertEquals(0.25f, timeline.fraction(50_000L), 0.0001f)
        assertEquals(1f, timeline.fraction(999_000L), 0.0001f)
        assertEquals(0f, timeline.fraction(-5_000L), 0.0001f)
        assertEquals(200_000L, timeline.clamp(999_000L))
    }

    @Test
    fun `silence lookup covers start and excludes end`() {
        val timeline = SmartTimeline(
            durationMs = 100_000L,
            silences = listOf(SmartTimelineSilence(10_000L, 20_000L))
        )

        assertTrue(timeline.isSilentAt(10_000L))
        assertTrue(timeline.isSilentAt(19_999L))
        assertFalse(timeline.isSilentAt(20_000L))
        assertFalse(timeline.isSilentAt(5_000L))
    }

    @Test
    fun `resume marker is clamped and null-safe`() {
        val timeline = SmartTimelineBuilder.fromCues(
            cues = listOf(cue(0L, 1_000L)),
            durationMs = 10_000L,
            resumeMs = 50_000L
        )

        assertEquals(10_000L, timeline.resumeMs)
        assertNull(SmartTimelineBuilder.fromCues(listOf(cue(0L, 1_000L)), 10_000L).resumeMs)
    }

    @Test
    fun `markers are ordered and unique`() {
        val cues = listOf(
            cue(0L, 1_000L),
            cue(30_000L, 31_000L),
            cue(60_000L, 61_000L)
        )
        val timeline = SmartTimelineBuilder.fromCues(cues, durationMs = 90_000L)

        assertEquals(timeline.markers.map { it.positionMs }.sorted(), timeline.markers.map { it.positionMs })
        assertEquals(timeline.markers.map { it.positionMs }.distinct(), timeline.markers.map { it.positionMs })
    }
}
