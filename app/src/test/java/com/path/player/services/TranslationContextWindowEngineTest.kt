package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationContextWindowEngineTest {

    private fun capabilities(context: Int) = TranslationCapabilities(
        providerId = "fake",
        displayName = "Fake",
        offlineAfterDownload = true,
        requiresNetworkForFirstUse = false,
        requiresNetworkAlways = false,
        contextWindowCues = context,
        supportsGlossaryVerification = false,
        modelDownloadBytes = null,
        notes = ""
    )

    private class RecordingProvider(
        override val capabilities: TranslationCapabilities
    ) : SubtitleTranslationProvider {
        override val id: String = "fake"
        override val displayName: String = "Fake"
        val requests = mutableListOf<List<String>>()

        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> {
            requests += request.cues.map { it.text }
            return request.cues.map { cue ->
                TranslatedCue(cue.startMs, cue.endMs, "ترجمهٔ ${cue.text}")
            }
        }
    }

    private fun cues() = listOf(
        SubtitleCue(0, 1_000, "I wanted to tell you"),
        SubtitleCue(1_000, 2_000, "that the meeting moved"),
        SubtitleCue(2_000, 3_000, "to Monday.")
    )

    private val firstPair = "I wanted to tell you that the meeting moved"
    private val allThree = "I wanted to tell you that the meeting moved to Monday."

    @Test
    fun `a requested window below the provider limit is honoured`() = runBlocking {
        val provider = RecordingProvider(capabilities(3))
        SubtitleTranslationEngine(provider, requestedContextWindowCues = 2)
            .translate("en", "fa", cues())
        assertEquals(firstPair, provider.requests.first().single())
        assertTrue(provider.requests.none { it.singleOrNull() == allThree })
    }

    @Test
    fun `a requested window wider than the provider limit is clamped`() = runBlocking {
        val provider = RecordingProvider(capabilities(2))
        SubtitleTranslationEngine(provider, requestedContextWindowCues = 9)
            .translate("en", "fa", cues())
        assertEquals(firstPair, provider.requests.first().single())
        assertTrue(provider.requests.none { it.singleOrNull() == allThree })
    }

    @Test
    fun `requesting one cue disables contextual grouping`() = runBlocking {
        val provider = RecordingProvider(capabilities(3))
        SubtitleTranslationEngine(provider, requestedContextWindowCues = 1)
            .translate("en", "fa", cues())
        assertTrue(provider.requests.flatten().none { text -> text == firstPair || text == allThree })
        assertEquals(cues().map { it.text }, provider.requests.first())
    }

    @Test
    fun `a single cue provider never sees a joined sentence even when asked`() = runBlocking {
        val provider = RecordingProvider(capabilities(1))
        SubtitleTranslationEngine(provider, requestedContextWindowCues = 3)
            .translate("en", "fa", cues())
        assertTrue(provider.requests.flatten().none { text -> text == firstPair || text == allThree })
        assertEquals(cues().map { it.text }, provider.requests.first())
    }

    @Test
    fun `the default window uses the provider capability`() = runBlocking {
        val provider = RecordingProvider(capabilities(2))
        SubtitleTranslationEngine(provider).translate("en", "fa", cues())
        assertEquals(firstPair, provider.requests.first().single())
    }
}
