package com.path.player.services

import com.path.player.subtitles.BilingualLineOrder
import com.path.player.subtitles.BilingualSubtitleComposer
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.WebVttWriter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** OS 5.2 audit TR-4 and SUB-1: validate real pipeline output and keep WebVTT headers. */
class TranslationPipelineAuditRegressionTest {

    private class PrefixProvider : SubtitleTranslationProvider {
        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
            request.cues.map { TranslatedCue(it.startMs, it.endMs, "ترجمه ${it.text}") }
    }

    @Test
    fun `the pipeline refuses a fully echoed source for a persian target`() {
        val echo = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
                request.cues.map { TranslatedCue(it.startMs, it.endMs, it.text) }
        }
        val srt = "1\n00:00:01,000 --> 00:00:02,000\nHello there\n\n" +
            "2\n00:00:03,000 --> 00:00:04,000\nGoodbye friend\n"
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { SubtitleTranslationPipeline(echo).translate(srt, SubtitleFormat.SRT, "en", "fa") }
        }
    }

    @Test
    fun `the pipeline keeps a partially echoed file and counts the rejected cue`() = runBlocking {
        val mixed = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
                request.cues.map { cue ->
                    if (cue.text == "Goodbye friend") {
                        TranslatedCue(cue.startMs, cue.endMs, cue.text)
                    } else {
                        TranslatedCue(cue.startMs, cue.endMs, "ترجمه: ${cue.text}")
                    }
                }
        }
        val srt = "1\n00:00:01,000 --> 00:00:02,000\nHello there\n\n" +
            "2\n00:00:03,000 --> 00:00:04,000\nGoodbye friend\n\n" +
            "3\n00:00:05,000 --> 00:00:06,000\nSee you\n"
        val outcome = SubtitleTranslationPipeline(mixed).translate(srt, SubtitleFormat.SRT, "en", "fa")
        assertEquals(1, outcome.untranslatedCues)
        assertTrue(outcome.text.contains("ترجمه: Hello there"))
        assertTrue(outcome.text.contains("Goodbye friend"))
        assertTrue(outcome.text.contains("ترجمه: See you"))
    }

    @Test
    fun `the pipeline refuses a persian echo for an english target`() {
        val echo = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
                request.cues.map { TranslatedCue(it.startMs, it.endMs, it.text) }
        }
        val srt = "1\n00:00:01,000 --> 00:00:02,000\nاین خط ترجمه نشد\n"
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { SubtitleTranslationPipeline(echo).translate(srt, SubtitleFormat.SRT, "fa", "en") }
        }
    }

    @Test
    fun `the pipeline exposes webvtt header blocks for bilingual export`() = runBlocking {
        val source = "WEBVTT\n\nSTYLE\n::cue { color: red }\n\nNOTE source note\n\n" +
            "00:00:01.000 --> 00:00:02.000\nHello\n"
        val outcome = SubtitleTranslationPipeline(PrefixProvider()).translate(
            source, SubtitleFormat.WEBVTT, "en", "fa"
        )
        assertTrue(outcome.headerBlocks.any { it.startsWith("STYLE") })
        assertTrue(outcome.headerBlocks.any { it.startsWith("NOTE") })
        val bilingual = WebVttWriter.write(
            BilingualSubtitleComposer.compose(
                outcome.sourceCues,
                outcome.translatedCues,
                BilingualLineOrder.SOURCE_FIRST
            ),
            outcome.headerBlocks
        )
        assertTrue(bilingual.contains("NOTE source note"))
        assertTrue(bilingual.contains("STYLE"))
    }
}
