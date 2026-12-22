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

        // A whole untranslated sentence is rejected; short tokens and single words are
        // covered separately by the relaxed checks below.
        val english = TranslationQualityGuard.issues(
            listOf(TranslatedCue(0L, 1_000L, "hello there friend")),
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
        val repeated = "این یک ترجمهٔ تکراری و کاملاً یکسان است"
        val issues = TranslationQualityGuard.issues(
            cues = listOf(
                TranslatedCue(0L, 1_000L, repeated),
                TranslatedCue(1_000L, 2_000L, repeated)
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
    fun `guard allows a short repeated answer for different source cues`() {
        val issues = TranslationQualityGuard.issues(
            cues = listOf(
                TranslatedCue(0L, 1_000L, "بله."),
                TranslatedCue(1_000L, 2_000L, "بله.")
            ),
            targetLanguageTag = "fa",
            sourceCues = listOf(
                SubtitleCue(0L, 1_000L, "Yes."),
                SubtitleCue(1_000L, 2_000L, "Yeah.")
            )
        )
        assertTrue(issues.none { it.contains("تکراری") })
    }

    @Test
    fun `guard warns when a source number is missing from the translation`() {
        val issues = TranslationQualityGuard.advisoryIssues(
            cues = listOf(TranslatedCue(0L, 2_000L, "قطار حرکت می‌کند.")),
            sourceCues = listOf(SubtitleCue(0L, 2_000L, "The train leaves at 7:45."))
        )
        assertTrue(issues.any { it.contains("عدد") })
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
    fun `a short untranslated sentence is still blocking`() {
        val issues = TranslationQualityGuard.blockingIssues(
            cues = listOf(TranslatedCue(0L, 2_000L, "Hello world")),
            targetLanguageTag = "fa",
            sourceCues = listOf(SubtitleCue(0L, 2_000L, "سلام دنیا"))
        )
        assertTrue(issues.any { it.contains("فارسی نیست") })
    }

    @Test
    fun `numbers acronyms and short latin tokens pass a persian target`() {
        val cues = listOf(
            TranslatedCue(0L, 1_000L, "۱۲۳"),
            TranslatedCue(1_000L, 2_000L, "OK"),
            TranslatedCue(2_000L, 3_000L, "NASA TV"),
            TranslatedCue(3_000L, 4_000L, "https://example.com/x")
        )
        assertTrue(TranslationQualityGuard.blockingIssues(cues, "fa").isEmpty())
    }

    @Test
    fun `a brand name inside a persian sentence passes`() {
        val issues = TranslationQualityGuard.blockingIssues(
            listOf(TranslatedCue(0L, 2_000L, "ویندوز Microsoft را باز کن")),
            "fa"
        )
        assertTrue(issues.isEmpty())
    }

    @Test
    fun `an untranslated sentence is blocking but a single token is not`() {
        val sentence = TranslationQualityGuard.blockingIssues(
            cues = listOf(TranslatedCue(0L, 2_000L, "this line was never translated")),
            targetLanguageTag = "fa",
            sourceCues = listOf(SubtitleCue(0L, 2_000L, "this line was never translated"))
        )
        assertEquals(1, sentence.size)
        assertTrue(sentence.first().contains("فارسی نیست"))

        val single = TranslationQualityGuard.blockingIssues(
            cues = listOf(TranslatedCue(0L, 2_000L, "Christopher")),
            targetLanguageTag = "fa",
            sourceCues = listOf(SubtitleCue(0L, 2_000L, "Christopher"))
        )
        assertTrue(single.isEmpty())
    }

    @Test
    fun `a provider-marked cue is blocking and reported by index`() {
        val cues = listOf(
            TranslatedCue(0L, 1_000L, "سلام"),
            TranslatedCue(1_000L, 2_000L, "hello", untranslated = true)
        )
        val source = listOf(
            SubtitleCue(0L, 1_000L, "hello"),
            SubtitleCue(1_000L, 2_000L, "hello there")
        )
        assertEquals(setOf(1), TranslationQualityGuard.failingCueIndices(cues, "fa", source))
        assertTrue(TranslationQualityGuard.blockingIssues(cues, "fa", source).single().contains("ترجمه انجام نشد"))
    }

    @Test
    fun `only the failing cue is reported so the rest can be delivered`() {
        val cues = listOf(
            TranslatedCue(0L, 1_000L, "سلام"),
            TranslatedCue(1_000L, 2_000L, ""),
            TranslatedCue(2_000L, 3_000L, "دنیا")
        )
        assertEquals(setOf(1), TranslationQualityGuard.failingCueIndices(cues, "fa"))
    }

    @Test
    fun `cps is advisory and never blocks an otherwise valid translation`() {
        val cues = listOf(TranslatedCue(0L, 100L, "س".repeat(20)))
        assertTrue(TranslationQualityGuard.issues(cues, "fa").any { it.contains("سرعت") })
        assertTrue(TranslationQualityGuard.blockingIssues(cues, "fa").isEmpty())
        // requireValid must not throw for a readability warning.
        TranslationQualityGuard.requireValid(cues, "fa")
    }

    @Test
    fun `a non persian target skips the persian letter gate`() {
        val cues = listOf(TranslatedCue(0L, 2_000L, "this line is english"))
        assertTrue(TranslationQualityGuard.blockingIssues(cues, "en").isEmpty())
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
