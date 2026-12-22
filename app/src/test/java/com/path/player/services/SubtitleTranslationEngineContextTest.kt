package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.TranslationGlossary
import com.path.player.subtitles.TranslationTerm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTranslationEngineContextTest {

    private val joined = "I wanted to tell you that the meeting moved to Monday."

    private fun capabilities(context: Int) = TranslationCapabilities(
        providerId = "fake",
        displayName = "Fake",
        offlineAfterDownload = true,
        requiresNetworkForFirstUse = false,
        requiresNetworkAlways = false,
        contextWindowCues = context,
        supportsGlossaryVerification = true,
        modelDownloadBytes = null,
        notes = ""
    )

    private class FakeProvider(
        override val capabilities: TranslationCapabilities,
        private val joinedText: String,
        private val joinedTranslation: String,
        private val cueTranslation: (String) -> String = { "ترجمهٔ $it" },
        private val joinedFailure: Exception? = null
    ) : SubtitleTranslationProvider {
        override val id: String = "fake"
        override val displayName: String = "Fake"
        val requests = mutableListOf<List<String>>()

        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> {
            requests += request.cues.map { it.text }
            return request.cues.map { cue ->
                if (cue.text == joinedText) {
                    joinedFailure?.let { throw it }
                    TranslatedCue(cue.startMs, cue.endMs, joinedTranslation)
                } else {
                    TranslatedCue(cue.startMs, cue.endMs, cueTranslation(cue.text))
                }
            }
        }
    }

    private fun cues() = listOf(
        SubtitleCue(0, 1_000, "I wanted to tell you"),
        SubtitleCue(1_000, 2_000, "that the meeting moved"),
        SubtitleCue(2_000, 3_000, "to Monday.")
    )

    @Test
    fun `a context provider receives one bounded joined sentence`() = runBlocking {
        val provider = FakeProvider(
            capabilities = capabilities(3),
            joinedText = joined,
            joinedTranslation = "می‌خواستم بگویم، جلسه به دوشنبه منتقل شد، و این خبر تازه‌ای است."
        )
        val result = SubtitleTranslationEngine(provider).translate("en", "fa", cues())
        assertEquals(3, result.size)
        assertEquals(listOf(0L, 1_000L, 2_000L), result.map { it.startMs })
        assertTrue(result.all { it.text.isNotBlank() })
        assertEquals(1, provider.requests.size)
        assertEquals(listOf(joined), provider.requests.single())
    }

    @Test
    fun `an unsplittable group falls back to cue by cue translation`() = runBlocking {
        val provider = FakeProvider(
            capabilities = capabilities(3),
            joinedText = joined,
            joinedTranslation = "کوتاه"
        )
        val result = SubtitleTranslationEngine(provider).translate("en", "fa", cues())
        assertEquals(3, result.size)
        assertTrue(result.all { it.text.isNotBlank() })
        assertTrue(provider.requests.size >= 2)
        assertTrue(provider.requests.drop(1).all { it.size == 1 })
    }

    @Test
    fun `cancellation from a context call is never swallowed`() {
        val provider = FakeProvider(
            capabilities = capabilities(3),
            joinedText = joined,
            joinedTranslation = "",
            joinedFailure = CancellationException("stop")
        )
        assertThrows(CancellationException::class.java) {
            runBlocking { SubtitleTranslationEngine(provider).translate("en", "fa", cues()) }
        }
    }

    @Test
    fun `the cache avoids a second provider call`() = runBlocking {
        val provider = FakeProvider(
            capabilities = capabilities(3),
            joinedText = joined,
            joinedTranslation = "می‌خواستم بگویم، جلسه به دوشنبه منتقل شد، و این خبر تازه‌ای است."
        )
        val engine = SubtitleTranslationEngine(provider, cache = TranslationCache())
        engine.translate("en", "fa", cues())
        val calls = provider.requests.size
        engine.translate("en", "fa", cues())
        assertEquals(calls, provider.requests.size)
    }

    @Test
    fun `changing the glossary invalidates the cache`() = runBlocking {
        val provider = FakeProvider(
            capabilities = capabilities(3),
            joinedText = joined,
            joinedTranslation = "هری، جلسه به دوشنبه منتقل شد، و این خبر تازه‌ای است."
        )
        val cache = TranslationCache()
        SubtitleTranslationEngine(
            provider,
            glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری"))),
            cache = cache
        ).translate("en", "fa", listOf(SubtitleCue(0, 1_000, "Harry arrived.")))
        val calls = provider.requests.size
        SubtitleTranslationEngine(
            provider,
            glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری پاتر"))),
            cache = cache
        ).translate("en", "fa", listOf(SubtitleCue(0, 1_000, "Harry arrived.")))
        assertTrue(provider.requests.size > calls)
    }

    @Test
    fun `a rejected required term keeps the source line`() = runBlocking {
        val provider = FakeProvider(
            capabilities = capabilities(1),
            joinedText = joined,
            joinedTranslation = "",
            cueTranslation = { "هري رسید." }
        )
        val result = SubtitleTranslationEngine(
            provider,
            glossary = TranslationGlossary.of(listOf(TranslationTerm("Harry", "هری")))
        ).translate("en", "fa", listOf(SubtitleCue(0, 1_000, "Harry arrived.")))
        assertTrue(result.single().untranslated)
        assertEquals("Harry arrived.", result.single().text)
    }
}
