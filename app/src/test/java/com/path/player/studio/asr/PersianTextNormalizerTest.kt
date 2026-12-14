package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianTextNormalizerTest {

    @Test
    fun `maps arabic letter variants to persian forms`() {
        // Arabic kaf (U+0643) and Arabic yeh (U+064A) must become Persian kaf/yeh.
        val result = PersianTextNormalizer.normalize("\u0643\u062A\u0627\u0628 \u0645\u064A")
        assertEquals("\u06A9\u062A\u0627\u0628 \u0645\u06CC", result.normalized)
        assertTrue(result.changes.contains(PersianNormalizationChange.CHARACTER_FORMS))
    }

    @Test
    fun `removes diacritics and tatweel without changing words`() {
        val result = PersianTextNormalizer.normalize("\u0643\u064E\u062A\u064E\u0628\u064E \u06A9\u0640\u0640\u062A\u0627\u0628")
        assertEquals("\u06A9\u062A\u0628 \u06A9\u062A\u0627\u0628", result.normalized)
        assertTrue(result.changes.contains(PersianNormalizationChange.DIACRITICS))
        assertTrue(result.changes.contains(PersianNormalizationChange.TATWEEL))
    }

    @Test
    fun `unifies arabic indic digits to persian digits`() {
        val result = PersianTextNormalizer.normalize("\u0661\u0662\u0663")
        assertEquals("\u06F1\u06F2\u06F3", result.normalized)
        assertTrue(result.changes.contains(PersianNormalizationChange.DIGITS))
    }

    @Test
    fun `tidies spacing and punctuation`() {
        assertEquals("سلام دنیا", PersianTextNormalizer.normalize("  سلام   دنیا  ").normalized)
        assertEquals("سلام، دنیا", PersianTextNormalizer.normalize("سلام،دنیا").normalized)
        assertEquals("سلام، دنیا", PersianTextNormalizer.normalize("سلام ،دنیا").normalized)
        assertEquals("سلام! دنیا", PersianTextNormalizer.normalize("سلام!!! دنیا").normalized)
    }

    @Test
    fun `normalizes spaces around zwnj`() {
        val result = PersianTextNormalizer.normalize("می\u200C رود")
        assertEquals("می\u200Cرود", result.normalized)
        assertTrue(result.changes.contains(PersianNormalizationChange.ZERO_WIDTH))
    }

    @Test
    fun `does not add or remove words`() {
        val raw = "این یک جملهٔ فارسی است"
        val normalized = PersianTextNormalizer.normalize(raw).normalized
        assertEquals(raw.split(' ').size, normalized.split(' ').size)
    }

    @Test
    fun `normalizeWords preserves timing and confidence`() {
        val words = listOf(AsrWord("\u0643\u062A\u0627\u0628", 100L, 500L, 0.7f))
        val normalized = PersianTextNormalizer.normalizeWords(words)
        assertEquals("\u06A9\u062A\u0627\u0628", normalized.single().text)
        assertEquals(100L, normalized.single().startMs)
        assertEquals(500L, normalized.single().endMs)
        assertEquals(0.7f, normalized.single().confidence!!, 0.0001f)
    }

    @Test
    fun `detects persian language tags`() {
        assertTrue(PersianTextNormalizer.isPersianLanguage("fa"))
        assertTrue(PersianTextNormalizer.isPersianLanguage("fa-IR"))
        assertTrue(PersianTextNormalizer.isPersianLanguage("fa_IR"))
        assertFalse(PersianTextNormalizer.isPersianLanguage("en-US"))
        assertFalse(PersianTextNormalizer.isPersianLanguage(null))
    }

    @Test
    fun `classifies dominant scripts`() {
        assertEquals(TextScript.PERSIAN_ARABIC, ScriptDetector.classify("سلام دنیا"))
        assertEquals(TextScript.LATIN, ScriptDetector.classify("hello world"))
        assertEquals(TextScript.MIXED, ScriptDetector.classify("سلام hello"))
        assertEquals(TextScript.NEUTRAL, ScriptDetector.classify("12345 !!!"))
    }
}
