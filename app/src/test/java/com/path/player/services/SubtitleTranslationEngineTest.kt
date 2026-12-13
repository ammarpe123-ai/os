package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SubtitleTranslationEngineTest {
    private class RecordingProvider : SubtitleTranslationProvider {
        val batchSizes = mutableListOf<Int>()
        override suspend fun translate(request: TranslationRequest): List<TranslatedCue> {
            batchSizes += request.cues.size
            return request.cues.map { cue ->
                TranslatedCue(cue.startMs, cue.endMs, "ترجمه: ${cue.text}")
            }
        }
    }

    @Test
    fun splitsLargeSubtitleIntoBoundedBatchesAndPreservesBothCueBoundaries(): Unit = runBlocking {
        val provider = RecordingProvider()
        val engine = SubtitleTranslationEngine(provider, maxCuesPerBatch = 2, maxCharactersPerBatch = 256)
        val source = listOf(
            SubtitleCue(100L, 180L, "Hello"),
            SubtitleCue(200L, 290L, "World"),
            SubtitleCue(300L, 420L, "Again")
        )
        val result = engine.translate("en", "fa", source)

        assertEquals(listOf(2, 1), provider.batchSizes)
        assertEquals(source.map { it.startMs }, result.map { it.startMs })
        assertEquals(source.map { it.endMs }, result.map { it.endMs })
        assertEquals(3, result.size)
    }

    @Test
    fun rejectsMissingOrBlankTranslatedCues(): Unit = runBlocking {
        val provider = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest) =
                listOf(TranslatedCue(request.cues.first().startMs, request.cues.first().endMs, " "))
        }
        val engine = SubtitleTranslationEngine(provider)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { engine.translate("en", "fa", listOf(SubtitleCue(0L, 100L, "Hello"))) }
        }
    }

    @Test
    fun rejectsProviderThatChangesCueTiming(): Unit = runBlocking {
        val provider = object : SubtitleTranslationProvider {
            override suspend fun translate(request: TranslationRequest) =
                listOf(TranslatedCue(0L, 999L, "سلام"))
        }
        val engine = SubtitleTranslationEngine(provider)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { engine.translate("en", "fa", listOf(SubtitleCue(0L, 100L, "Hello"))) }
        }
    }

    @Test
    fun rejectsInvalidLanguageEmptySourceAndInvalidCueRange(): Unit = runBlocking {
        val engine = SubtitleTranslationEngine(RecordingProvider())
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { engine.translate("en", "en", listOf(SubtitleCue(0L, 100L, "Hello"))) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { engine.translate("en", "fa", emptyList()) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { engine.translate("en", "fa", listOf(SubtitleCue(100L, 100L, "Invalid"))) }
        }
    }
}
