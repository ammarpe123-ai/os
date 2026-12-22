package com.path.player.feature.player

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogueSearchTest {

    private val cues = listOf(
        SubtitleCue(0, 1_000, "سلام، حالت چطور است؟"),
        SubtitleCue(1_000, 2_000, "می‌روم خانه"),
        SubtitleCue(2_000, 3_000, "Harry arrived at 7:45."),
        SubtitleCue(3_000, 4_000, "خداحافظ")
    )

    @Test
    fun `a persian query matches without the zwnj`() {
        val result = DialogueSearch.query(cues, "میروم")
        assertEquals(1, result.size)
        assertEquals(1_000L, result.single().startMs)
    }

    @Test
    fun `a latin query is case insensitive`() {
        val result = DialogueSearch.query(cues, "harry")
        assertEquals(1, result.size)
        assertEquals(2_000L, result.single().startMs)
    }

    @Test
    fun `spaces in the query do not block a match`() {
        val result = DialogueSearch.query(cues, "می روم")
        assertEquals(1, result.size)
    }

    @Test
    fun `a blank query returns only the bounded browse list`() {
        val result = DialogueSearch.query(cues, "   ")
        assertEquals(4, result.size)
    }

    @Test
    fun `arabic letter forms match their persian equivalents`() {
        val arabic = listOf(SubtitleCue(0, 1_000, "كتاب من")) // Arabic kaf + yeh
        assertEquals(1, DialogueSearch.query(arabic, "کتاب").size)
    }

    @Test
    fun `persian and arabic digits are searchable as ascii digits`() {
        assertEquals(1, DialogueSearch.query(cues, "7:45").size)
        val persianDigit = listOf(SubtitleCue(0, 1_000, "ساعت ۷:۴۵"))
        assertEquals(1, DialogueSearch.query(persianDigit, "7:45").size)
    }

    @Test
    fun `an absent query returns nothing`() {
        assertTrue(DialogueSearch.query(cues, "ناموجود").isEmpty())
    }

    @Test
    fun `the result limit is enforced`() {
        val result = DialogueSearch.query(cues, " ", limit = 2)
        assertEquals(2, result.size)
    }

    @Test
    fun `the original cue order and timing are preserved`() {
        val result = DialogueSearch.query(cues, "ا")
        assertEquals(result.sortedBy { it.startMs }, result)
        assertTrue(result.all { cue -> cues.any { it.startMs == cue.startMs && it.endMs == cue.endMs } })
    }
}
