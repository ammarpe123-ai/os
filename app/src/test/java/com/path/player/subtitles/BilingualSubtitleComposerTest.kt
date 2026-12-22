package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BilingualSubtitleComposerTest {

    private fun cue(start: Long, text: String) = SubtitleCue(start, start + 1_000, text)

    @Test
    fun `translation first keeps timing and order`() {
        val source = listOf(cue(0, "Hello"), cue(1_000, "Goodbye"))
        val translated = listOf(cue(0, "سلام"), cue(1_000, "خداحافظ"))
        val result = BilingualSubtitleComposer.compose(
            source,
            translated,
            BilingualLineOrder.TRANSLATION_FIRST
        )
        assertEquals(2, result.size)
        assertEquals("سلام\nHello", result[0].text)
        assertEquals("خداحافظ\nGoodbye", result[1].text)
        assertEquals(1_000L, result[1].startMs)
        assertEquals(2_000L, result[1].endMs)
    }

    @Test
    fun `source first is configurable`() {
        val result = BilingualSubtitleComposer.compose(
            listOf(cue(0, "Hello")),
            listOf(cue(0, "سلام")),
            BilingualLineOrder.SOURCE_FIRST
        )
        assertEquals("Hello\nسلام", result.single().text)
    }

    @Test
    fun `an unchanged translation is not duplicated`() {
        val result = BilingualSubtitleComposer.compose(
            listOf(cue(0, "Microsoft")),
            listOf(cue(0, "Microsoft"))
        )
        assertEquals("Microsoft", result.single().text)
    }

    @Test
    fun `an untranslated cue keeps one source line`() {
        val result = BilingualSubtitleComposer.compose(
            listOf(cue(0, "Harry arrived.")),
            listOf(cue(0, "Harry arrived."))
        )
        assertEquals("Harry arrived.", result.single().text)
    }

    @Test
    fun `timing mismatch is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            BilingualSubtitleComposer.compose(
                listOf(cue(0, "Hello")),
                listOf(SubtitleCue(0, 2_000, "سلام"))
            )
        }
    }

    @Test
    fun `cue identifiers and settings survive composition`() {
        val result = BilingualSubtitleComposer.compose(
            listOf(SubtitleCue(0, 1_000, "Hello", identifier = "1", settings = "align:start")),
            listOf(SubtitleCue(0, 1_000, "سلام"))
        )
        assertEquals("1", result.single().identifier)
        assertEquals("align:start", result.single().settings)
    }
}
