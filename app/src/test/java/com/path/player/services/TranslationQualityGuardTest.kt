package com.path.player.services

import com.path.player.subtitles.SubtitleCue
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
    fun `guard rejects duplicated output for different source cues`() {
        val issues = TranslationQualityGuard.issues(
            cues = listOf(
                TranslatedCue(0L, 1_000L, "سلام"),
                TranslatedCue(1_000L, 2_000L, "سلام")
            ),
            targetLanguageTag = "fa",
            sourceCues = listOf(
                SubtitleCue(0L, 1_000L, "hello"),
                SubtitleCue(1_000L, 2_000L, "goodbye")
            )
        )
        assertTrue(issues.any { it.contains("تکراری") })
    }

    @Test
    fun `guard rejects latin dominant output for persian target`() {
        val issues = TranslationQualityGuard.issues(
            listOf(TranslatedCue(0L, 1_000L, "hello world this is english")),
            "fa"
        )
        assertTrue(issues.any { it.contains("فارسی نیست") })
    }

    @Test
    fun `guard rejects replacement characters and overlong output`() {
        val issues = TranslationQualityGuard.issues(
            listOf(
                TranslatedCue(0L, 4_000L, "س\uFFFDلام"),
                TranslatedCue(4_000L, 8_000L, "س".repeat(321))
            ),
            "fa"
        )
        assertTrue(issues.any { it.contains("خراب") })
        assertTrue(issues.any { it.contains("بلند") })
    }

    @Test
    fun `guard rejects cue count mismatch`() {
        val issues = TranslationQualityGuard.issues(
            cues = listOf(TranslatedCue(0L, 1_000L, "سلام")),
            targetLanguageTag = "fa",
            sourceCues = listOf(
                SubtitleCue(0L, 1_000L, "hello"),
                SubtitleCue(1_000L, 2_000L, "goodbye")
            )
        )
        assertTrue(issues.any { it.contains("تعداد") })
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
