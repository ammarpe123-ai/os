package com.path.player.studio

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslatedTranscriptProvenanceTest {

    @Test
    fun `a translated transcript records source language and translation provider`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/1",
            languageTag = "fa",
            cues = listOf(SubtitleCue(0L, 1_200L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 1L,
            providerId = "vosk-android",
            modelId = "vosk-model-small-en-us-0.15",
            translatedFrom = "en-US",
            translationProviderId = "mlkit-translate"
        )
        assertEquals("fa", transcript.languageTag)
        assertEquals("en-US", transcript.translatedFrom)
        assertEquals("mlkit-translate", transcript.translationProviderId)
        assertEquals("vosk-android", transcript.providerId)
    }

    @Test
    fun `an untranslated transcript leaves translation fields empty`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/2",
            languageTag = "fa-IR",
            cues = listOf(SubtitleCue(0L, 900L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 2L
        )
        assertNull(transcript.translatedFrom)
        assertNull(transcript.translationProviderId)
    }
}
