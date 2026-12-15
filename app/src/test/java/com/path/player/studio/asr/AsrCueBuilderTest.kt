package com.path.player.studio.asr

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrCueBuilderTest {

    @Test
    fun `aggregates real word confidence per cue`() {
        val cues = AsrCueBuilder.buildCues(
            listOf(
                AsrWord("a", 0L, 200L, 0.4f),
                AsrWord("b", 250L, 500L, 0.8f)
            )
        )
        assertEquals(1, cues.size)
        assertEquals(0.6f, cues[0].confidence!!, 0.0001f)
        assertEquals(0.4f, cues[0].minWordConfidence!!, 0.0001f)
        assertEquals(2, cues[0].wordCount)
    }

    @Test
    fun `missing engine confidence stays unknown`() {
        val cues = AsrCueBuilder.buildCues(
            listOf(
                AsrWord("a", 0L, 200L),
                AsrWord("b", 250L, 500L)
            )
        )
        assertNull(cues.single().confidence)
        assertNull(cues.single().minWordConfidence)
    }

    @Test
    fun `minimum duration extends a short cue`() {
        val cues = AsrCueBuilder.buildCues(
            listOf(AsrWord("a", 0L, 200L)),
            minCueDurationMs = 600L
        )
        assertEquals(600L, cues.single().endMs)
    }

    @Test
    fun `extends into small silence but not a large one`() {
        // The period forces a cue boundary; the 400 ms silence is then bridgeable.
        val words = listOf(AsrWord("a.", 0L, 400L), AsrWord("b", 800L, 1_200L))
        assertEquals(800L, AsrCueBuilder.buildCues(words, extendEndToNextCueMs = 400L)[0].endMs)
        assertEquals(400L, AsrCueBuilder.buildCues(words, extendEndToNextCueMs = 100L)[0].endMs)
    }

    @Test
    fun `minimum duration never overlaps the next cue`() {
        val words = listOf(AsrWord("a.", 0L, 200L), AsrWord("b", 300L, 500L))
        val cues = AsrCueBuilder.buildCues(words, minCueDurationMs = 600L)
        assertEquals(2, cues.size)
        assertTrue(cues[0].endMs <= cues[1].startMs)
    }

    @Test
    fun `build maps the detailed cues without changing timing or text`() {
        val words = listOf(
            AsrWord("hello", 0L, 400L, 0.9f),
            AsrWord("world", 500L, 900L, 0.8f),
            AsrWord("again", 3_000L, 3_500L, 0.7f)
        )
        val detailed = AsrCueBuilder.buildCues(words)
        val legacy = AsrCueBuilder.build(words)
        assertEquals(detailed.map { SubtitleCue(it.startMs, it.endMs, it.text) }, legacy)
    }

    @Test
    fun `rejects invalid timing options`() {
        assertThrows(IllegalArgumentException::class.java) {
            AsrCueBuilder.buildCues(
                listOf(AsrWord("a", 0L, 200L)),
                maxCueDurationMs = 2_000L,
                minCueDurationMs = 3_000L
            )
        }
    }
}
