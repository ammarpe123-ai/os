package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleGlossaryTest {

    private val cues = listOf(
        SubtitleCue(0, 2_000, "کهکشان راه شیری بسیار بزرگ است."),
        SubtitleCue(2_500, 4_500, "ما در کهکشان راه شیری زندگی می‌کنیم."),
        SubtitleCue(5_000, 7_000, "کهکشان‌های دیگر هم وجود دارند."),
        SubtitleCue(7_500, 9_000, "این یک جملهٔ معمولی است.")
    )

    @Test
    fun `repeated term is extracted with real occurrences`() {
        val entries = SubtitleGlossary.build(cues)
        val entry = entries.firstOrNull { it.normalizedTerm == "کهکشان" }
        assertTrue(entry != null)
        assertEquals(2, entry!!.frequency)
        assertTrue(entry.occurrences.isNotEmpty())
        assertTrue(entry.occurrences.all { it.context.isNotBlank() })
        assertEquals(0L, entry.occurrences.first().startMs)
    }

    @Test
    fun `stop words are not glossary terms`() {
        val entries = SubtitleGlossary.build(cues)
        assertFalse(entries.any { it.normalizedTerm == "این" })
        assertFalse(entries.any { it.normalizedTerm == "است" })
    }

    @Test
    fun `repeated two word phrase is extracted`() {
        val entries = SubtitleGlossary.build(cues)
        assertTrue(entries.any { it.normalizedTerm == "کهکشان راه" })
    }

    @Test
    fun `term limit is honored`() {
        val entries = SubtitleGlossary.build(cues, maxTerms = 2)
        assertEquals(2, entries.size)
    }

    @Test
    fun `single occurrence term is not a glossary candidate`() {
        val entries = SubtitleGlossary.build(listOf(SubtitleCue(0, 2_000, "واژهٔ یگانه")))
        assertFalse(entries.any { it.normalizedTerm == "یگانه" })
    }

    @Test
    fun `empty input produces no terms`() {
        assertTrue(SubtitleGlossary.build(emptyList()).isEmpty())
    }
}
