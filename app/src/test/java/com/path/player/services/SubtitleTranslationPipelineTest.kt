package com.path.player.services

import com.path.player.subtitles.SubtitleFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class SubtitleTranslationPipelineTest {
    private val provider = object : SubtitleTranslationProvider {
        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
            request.cues.map { cue ->
                TranslatedCue(cue.startMs, cue.endMs, "ترجمه: ${cue.text}")
            }
    }

    @Test
    fun translatesSrtWithoutChangingCueTimestamps(): Unit = runBlocking {
        val source = "1\n00:00:01,000 --> 00:00:02,500\nHello\n\n2\n00:00:03,000 --> 00:00:04,000\nWorld"
        val output = SubtitleTranslationPipeline(provider).translate(
            source, SubtitleFormat.SRT, "en", "fa"
        )
        assertEquals(0, output.untranslatedCues)
        assertTrue(output.text.contains("00:00:01,000 --> 00:00:02,500"))
        assertTrue(output.text.contains("00:00:03,000 --> 00:00:04,000"))
        assertTrue(output.text.contains("ترجمه: Hello"))
        assertTrue(output.text.contains("ترجمه: World"))
    }

    @Test
    fun preservesWebVttCueSettingsAndHeaderBlocks(): Unit = runBlocking {
        val source = "WEBVTT\n\nNOTE original source\n\nintro\n00:00:01.000 --> 00:00:02.000 align:start\nHello"
        val output = SubtitleTranslationPipeline(provider).translate(
            source, SubtitleFormat.WEBVTT, "en", "fa"
        )
        assertTrue(output.text.startsWith("WEBVTT"))
        assertTrue(output.text.contains("NOTE original source"))
        assertTrue(output.text.contains("intro"))
        assertTrue(output.text.contains("00:00:01.000 --> 00:00:02.000 align:start"))
        assertTrue(output.text.contains("ترجمه: Hello"))
    }

    @Test
    fun preservesWebVttSignatureMetadataAndExposesItForABilingualRewrite(): Unit = runBlocking {
        val source = "WEBVTT\nKind: captions\nLanguage: en\n\n" +
            "NOTE original source\n\n" +
            "00:00:01.000 --> 00:00:02.000\nHello"
        val output = SubtitleTranslationPipeline(provider).translate(
            source, SubtitleFormat.WEBVTT, "en", "fa"
        )
        assertTrue(output.text.startsWith("WEBVTT\nKind: captions\nLanguage: en\n\n"))
        assertEquals(listOf("Kind: captions", "Language: en"), output.headerLines)
        assertTrue(output.headerBlocks.any { it.startsWith("NOTE") })
        assertTrue(output.text.contains("ترجمه: Hello"))
    }

    @Test
    fun oneUntranslatableCueKeepsEveryOtherCueAndTheTimeline(): Unit = runBlocking {
        val partial = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
                request.cues.map { cue ->
                    if (cue.text == "Nope") {
                        TranslatedCue(cue.startMs, cue.endMs, cue.text, untranslated = true)
                    } else {
                        TranslatedCue(cue.startMs, cue.endMs, "ترجمه: ${cue.text}")
                    }
                }
        }
        val source = "1\n00:00:01,000 --> 00:00:02,000\nHello\n\n" +
            "2\n00:00:03,000 --> 00:00:04,000\nNope\n\n" +
            "3\n00:00:05,000 --> 00:00:06,000\nWorld"

        val output = SubtitleTranslationPipeline(partial).translate(source, SubtitleFormat.SRT, "en", "fa")

        assertEquals(1, output.untranslatedCues)
        assertTrue(output.text.contains("ترجمه: Hello"))
        assertTrue(output.text.contains("ترجمه: World"))
        // The rejected cue keeps its source line and its original timing.
        assertTrue(output.text.contains("00:00:03,000 --> 00:00:04,000\nNope"))
        assertFalse(output.text.contains("ترجمه: Nope"))
    }

    @Test
    fun aFullyFailedTranslationIsRefused(): Unit = runBlocking {
        val failing = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
                request.cues.map { TranslatedCue(it.startMs, it.endMs, it.text, untranslated = true) }
        }
        val source = "1\n00:00:01,000 --> 00:00:02,000\nHello\n\n" +
            "2\n00:00:03,000 --> 00:00:04,000\nWorld"
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                SubtitleTranslationPipeline(failing).translate(source, SubtitleFormat.SRT, "en", "fa")
            }
        }
    }

    @Test
    fun rejectsMalformedSubtitleInsteadOfReturningAnEmptyTranslation(): Unit = runBlocking {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                SubtitleTranslationPipeline(provider).translate(
                    "not a subtitle", SubtitleFormat.SRT, "en", "fa"
                )
            }
        }
    }
}
