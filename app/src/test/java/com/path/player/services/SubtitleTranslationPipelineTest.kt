package com.path.player.services

import com.path.player.subtitles.SubtitleFormat
import kotlinx.coroutines.runBlocking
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
        assertTrue(output.contains("00:00:01,000 --> 00:00:02,500"))
        assertTrue(output.contains("00:00:03,000 --> 00:00:04,000"))
        assertTrue(output.contains("ترجمه: Hello"))
        assertTrue(output.contains("ترجمه: World"))
    }

    @Test
    fun preservesWebVttCueSettingsAndHeaderBlocks(): Unit = runBlocking {
        val source = "WEBVTT\n\nNOTE original source\n\nintro\n00:00:01.000 --> 00:00:02.000 align:start\nHello"
        val output = SubtitleTranslationPipeline(provider).translate(
            source, SubtitleFormat.WEBVTT, "en", "fa"
        )
        assertTrue(output.startsWith("WEBVTT"))
        assertTrue(output.contains("NOTE original source"))
        assertTrue(output.contains("intro"))
        assertTrue(output.contains("00:00:01.000 --> 00:00:02.000 align:start"))
        assertTrue(output.contains("ترجمه: Hello"))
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
