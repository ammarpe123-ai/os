package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianSubtitleFormatterTest {
    @Test
    fun `arabic letter forms become persian`() {
        val result = PersianSubtitleFormatter.format("كتاب من")
        assertEquals("کتاب من", result.text)
        assertTrue(result.changes.contains(PersianFormatChange.NORMALIZATION))
    }

    @Test
    fun `mi prefix gets a zwnj only when already separated`() {
        assertEquals("می‌روم", PersianSubtitleFormatter.format("می روم").text)
        assertEquals("نمی‌دانم", PersianSubtitleFormatter.format("نمی دانم").text)
        assertEquals("می", PersianSubtitleFormatter.format("می").text)
    }

    @Test
    fun `plural ha gets a zwnj without touching the word`() {
        assertEquals("کتاب‌ها", PersianSubtitleFormatter.format("کتاب ها").text)
        assertEquals("خانه‌های", PersianSubtitleFormatter.format("خانه های").text)
    }

    @Test
    fun `formal style converts latin punctuation for persian text`() {
        val result = PersianSubtitleFormatter.format("سلام, حالت چطور است?", PersianSubtitleStyle.FORMAL)
        assertEquals("سلام، حالت چطور است؟", result.text)
        assertTrue(result.changes.contains(PersianFormatChange.PUNCTUATION))
    }

    @Test
    fun `colloquial style keeps punctuation`() {
        val result = PersianSubtitleFormatter.format("سلام, حالت چطور است?", PersianSubtitleStyle.COLLOQUIAL)
        assertEquals("سلام, حالت چطور است?", result.text)
        assertFalse(result.changes.contains(PersianFormatChange.PUNCTUATION))
    }

    @Test
    fun `latin-only text is not punctuation-rewritten`() {
        assertEquals(
            "Hello, world?",
            PersianSubtitleFormatter.format("Hello, world?", PersianSubtitleStyle.FORMAL).text
        )
    }

    @Test
    fun `mixed script persian text still gets persian punctuation`() {
        val result = PersianSubtitleFormatter.format(
            "Microsoft Word را باز کن, و Save را بزن?",
            PersianSubtitleStyle.FORMAL
        )
        assertEquals("Microsoft Word را باز کن، و Save را بزن؟", result.text)
    }

    @Test
    fun `a latin brand keeps its own comma inside persian text`() {
        val result = PersianSubtitleFormatter.format(
            "شرکت Microsoft, Inc. را ببین.",
            PersianSubtitleStyle.FORMAL
        )
        assertTrue(result.text.contains("Microsoft, Inc."))
        assertTrue(result.text.contains("را ببین."))
    }

    @Test
    fun `diacritics are removed without changing letters`() {
        assertEquals("کتاب", PersianSubtitleFormatter.format("كَتاب").text)
    }

    @Test
    fun `repeated spaces do not create duplicated content`() {
        val result = PersianSubtitleFormatter.format("می  روم")
        assertEquals("می‌روم", result.text)
    }

    @Test
    fun `blank input is returned unchanged`() {
        val result = PersianSubtitleFormatter.format("   ")
        assertEquals("   ", result.text)
        assertTrue(result.changes.isEmpty())
    }

    @Test
    fun `formatting never drops non-space characters`() {
        val input = "من کتاب ها را می خوانم, واقعاً?"
        val output = PersianSubtitleFormatter.format(input).text
        fun signature(value: String) = PersianTextNormalizer.normalize(value).normalized
            .filterNot { it.isWhitespace() || it == '\u200C' }
            .replace(',', '،')
            .replace('?', '؟')
        assertEquals(signature(input), signature(output))
    }
}
