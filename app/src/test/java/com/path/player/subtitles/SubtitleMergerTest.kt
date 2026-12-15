package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleMergerTest {

    private val persian = listOf(
        SubtitleCue(0, 2_000, "سلام"),
        SubtitleCue(2_500, 4_000, "خوش آمدی")
    )
    private val english = listOf(
        SubtitleCue(0, 2_000, "Hello"),
        SubtitleCue(2_500, 4_000, "Welcome")
    )

    @Test
    fun `two languages are preserved in time order`() {
        val merged = SubtitleMerger.merge(persian, english)
        assertEquals(4, merged.size)
        assertEquals(listOf(0L, 0L, 2_500L, 2_500L), merged.map { it.startMs })
    }

    @Test
    fun `identical duplicate cues are removed`() {
        val merged = SubtitleMerger.merge(persian, persian)
        assertEquals(2, merged.size)
    }

    @Test
    fun `offset shifts the addition`() {
        val merged = SubtitleMerger.merge(persian, english, additionOffsetMs = 10_000)
        val shifted = merged.filter { it.startMs >= 10_000L }
        assertEquals(2, shifted.size)
        assertEquals(10_000L, shifted.first().startMs)
        assertEquals(12_500L, shifted.last().startMs)
    }

    @Test
    fun `negative offset clamps cues at zero and drops invalid ones`() {
        val addition = listOf(
            SubtitleCue(0, 1_000, "کوتاه"),
            SubtitleCue(5_000, 7_000, "بعدی")
        )
        val merged = SubtitleMerger.merge(emptyList(), addition, additionOffsetMs = -5_000)
        assertEquals(1, merged.size)
        assertEquals(0L, merged.first().startMs)
        assertEquals(2_000L, merged.first().endMs)
    }

    @Test
    fun `duplicates can be kept when requested`() {
        val merged = SubtitleMerger.merge(persian, persian, removeIdenticalDuplicates = false)
        assertEquals(4, merged.size)
    }

    @Test
    fun `empty addition returns the base track`() {
        val merged = SubtitleMerger.merge(persian, emptyList())
        assertEquals(persian, merged)
    }

    @Test
    fun `result is sorted by start then end`() {
        val base = listOf(SubtitleCue(5_000, 6_000, "دیر"))
        val addition = listOf(SubtitleCue(0, 3_000, "زود"), SubtitleCue(0, 1_000, "زودتر"))
        val merged = SubtitleMerger.merge(base, addition)
        assertEquals(listOf(0L, 0L, 5_000L), merged.map { it.startMs })
        assertTrue(merged[0].endMs <= merged[1].endMs)
    }
}
