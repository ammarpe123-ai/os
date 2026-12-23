package com.path.player.services

import com.path.player.subtitles.SubtitleFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTranslationPipelineRejectedCueTest {

    private class RejectingProvider : SubtitleTranslationProvider {
        override val id: String = "rejecting"
        override val displayName: String = "Rejecting"

        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
            request.cues.map { cue ->
                if (cue.text.contains("second")) {
                    TranslatedCue(
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        text = cue.text,
                        untranslated = true,
                        rejectionReason = TranslationRejectionReason.QUALITY_GUARD
                    )
                } else {
                    TranslatedCue(cue.startMs, cue.endMs, "ترجمهٔ ${cue.text}")
                }
            }
    }

    private val source = """
        1
        00:00:00,000 --> 00:00:01,000
        first line

        2
        00:00:01,000 --> 00:00:02,000
        second line

        3
        00:00:02,000 --> 00:00:03,000
        third line
    """.trimIndent() + "\n"

    @Test
    fun `a rejected cue keeps its source line and reason`() = runBlocking {
        val outcome = SubtitleTranslationPipeline(RejectingProvider())
            .translate(source, SubtitleFormat.SRT, "en", "fa")

        assertEquals(1, outcome.untranslatedCues)
        val rejected = outcome.rejectedCues.single()
        assertEquals(1, rejected.index)
        assertEquals("second line", rejected.sourceText)
        assertEquals(TranslationRejectionReason.QUALITY_GUARD, rejected.reason)
        assertEquals(1_000L, rejected.startMs)
        assertEquals(2_000L, rejected.endMs)

        assertEquals(
            listOf(0L to 1_000L, 1_000L to 2_000L, 2_000L to 3_000L),
            outcome.translatedCues.map { it.startMs to it.endMs }
        )
        assertTrue(outcome.text.contains("second line"))
        assertNotNull(outcome.sourceCues)
        assertEquals(3, outcome.sourceCues.size)
    }

    @Test
    fun `a fully failed translation is still refused`() {
        val provider = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
                request.cues.map { cue ->
                    TranslatedCue(
                        cue.startMs,
                        cue.endMs,
                        cue.text,
                        untranslated = true,
                        rejectionReason = TranslationRejectionReason.PROVIDER_FAILED
                    )
                }
        }
        var failed = false
        try {
            runBlocking { SubtitleTranslationPipeline(provider).translate(source, SubtitleFormat.SRT, "en", "fa") }
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }
}
