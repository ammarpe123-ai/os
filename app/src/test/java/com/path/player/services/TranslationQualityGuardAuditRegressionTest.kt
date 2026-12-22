package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertTrue
import org.junit.Test

/** OS 5.2 audit TR-2 and TR-3: readability is advisory, and a real name is not "not Persian". */
class TranslationQualityGuardAuditRegressionTest {

    @Test
    fun `an overlong but valid translation is advisory not blocking`() {
        val long = "سلام ".repeat(120).trim()
        val blocking = TranslationQualityGuard.blockingIssues(
            cues = listOf(TranslatedCue(0L, 60_000L, long)),
            targetLanguageTag = "fa",
            sourceCues = listOf(SubtitleCue(0L, 60_000L, "hello ".repeat(120).trim()))
        )
        assertTrue("overlong is readability, not correctness: $blocking", blocking.isEmpty())
        val advisory = TranslationQualityGuard.advisoryIssues(
            cues = listOf(TranslatedCue(0L, 60_000L, long))
        )
        assertTrue(advisory.any { it.contains("بلند") })
    }

    @Test
    fun `a title case proper noun phrase is not rejected for a persian target`() {
        val blocking = TranslationQualityGuard.blockingIssues(
            cues = listOf(TranslatedCue(0L, 2_000L, "New York")),
            targetLanguageTag = "fa",
            sourceCues = listOf(SubtitleCue(0L, 2_000L, "New York"))
        )
        assertTrue("a name should not be blocking: $blocking", blocking.isEmpty())
    }

    @Test
    fun `a title case english sentence from a persian source is still rejected`() {
        val blocking = TranslationQualityGuard.blockingIssues(
            cues = listOf(TranslatedCue(0L, 2_000L, "This Line Was Never Translated")),
            targetLanguageTag = "fa",
            sourceCues = listOf(SubtitleCue(0L, 2_000L, "این خط هرگز ترجمه نشد"))
        )
        assertTrue(blocking.any { it.contains("فارسی نیست") })
    }
}
