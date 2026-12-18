package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationQualityGuardTest {
    @Test
    fun `sentence batcher joins continuations but stops at punctuation`() {
        val groups = BoundedSentenceBatcher.groups(
            listOf("این یک", "جملهٔ", "کامل است.", "جملهٔ بعدی", "ادامه دارد")
        )
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4)), groups)
    }

    @Test
    fun `sentence batcher respects cue and character caps`() {
        val groups = BoundedSentenceBatcher.groups(
            texts = List(6) { "کلمه" },
            maxCharacters = 12,
            maxCues = 2
        )
        assertTrue(groups.all { it.size <= 2 })
        assertTrue(groups.size >= 3)
    }

    @Test
    fun `split returns one non-empty segment per cue`() {
        val parts = BoundedSentenceBatcher.split(
            translated = "این یک جملهٔ کامل فارسی است",
            sourceLengths = listOf(10, 4, 12)
        )
        assertEquals(3, parts?.size)
        assertTrue(parts!!.all { it.isNotBlank() })
        assertEquals("این یک جملهٔ کامل فارسی است", parts.joinToString(" "))
    }

    @Test
    fun `split refuses when there are fewer words than cues`() {
        assertNull(BoundedSentenceBatcher.split("یک", listOf(10, 10)))
    }

    @Test
    fun `guard rejects blank and non Persian output`() {
        val blank = TranslationQualityGuard.issues(
            listOf(TranslatedCue(0L, 1_000L, "  ")),
            "fa"
        )
        assertEquals(1, blank.size)

        val english = TranslationQualityGuard.issues(
            listOf(TranslatedCue(0L, 1_000L, "hello")),
            "fa"
        )
        assertEquals(1, english.size)

        val persian = TranslationQualityGuard.issues(
            listOf(TranslatedCue(0L, 1_000L, "سلام")),
            "fa"
        )
        assertTrue(persian.isEmpty())
    }

    @Test
    fun `guard rejects unreadable cps`() {
        val issues = TranslationQualityGuard.issues(
            listOf(TranslatedCue(0L, 100L, "س".repeat(20))),
            "fa"
        )
        assertTrue(issues.any { it.contains("سرعت") })
    }
}
