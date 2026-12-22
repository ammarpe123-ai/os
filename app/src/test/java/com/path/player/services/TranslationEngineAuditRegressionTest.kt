package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** OS 5.2 audit TR-1: one oversized cue must not abort the whole subtitle file. */
class TranslationEngineAuditRegressionTest {

    private class PrefixProvider : SubtitleTranslationProvider {
        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
            request.cues.map { TranslatedCue(it.startMs, it.endMs, "ترجمه ${it.text}") }
    }

    @Test
    fun `a single cue over the batch character budget is translated instead of aborting`() = runBlocking {
        val engine = SubtitleTranslationEngine(
            PrefixProvider(),
            maxCuesPerBatch = 5,
            maxCharactersPerBatch = 256
        )
        val longCue = SubtitleCue(0L, 5_000L, "a".repeat(300))
        val result = engine.translate("en", "fa", listOf(longCue))
        assertEquals(1, result.size)
        assertTrue(result.single().text.startsWith("ترجمه "))
    }

    @Test
    fun `an absurdly long cue is still refused`() {
        val engine = SubtitleTranslationEngine(PrefixProvider())
        val tooLong = SubtitleCue(
            0L,
            5_000L,
            "a".repeat(SubtitleTranslationEngine.MAX_SINGLE_CUE_CHARACTERS + 1)
        )
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { engine.translate("en", "fa", listOf(tooLong)) }
        }
    }
}
