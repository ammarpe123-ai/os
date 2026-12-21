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
    fun `translated cues keep their source text and language provenance`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/3",
            languageTag = "fa",
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 3L,
            translatedFrom = "en",
            translationProviderId = "mlkit-translate",
            sourceCues = listOf(SubtitleCue(0L, 1_000L, "hello")),
            sourceLanguageTag = "en",
            detectionEvidence = "auto:container_tag+text_identification:0.91"
        )
        assertEquals("hello", transcript.cues.single().sourceText)
        assertEquals("en", transcript.sourceLanguageTag)
        assertEquals("auto:container_tag+text_identification:0.91", transcript.detectionEvidence)
        assertEquals("hello", transcript.toSourceSubtitleCues().single().text)
    }

    @Test
    fun `editing translated text keeps its source text`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/4",
            languageTag = "fa",
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 4L,
            translatedFrom = "en",
            translationProviderId = "mlkit-translate",
            sourceCues = listOf(SubtitleCue(0L, 1_000L, "hello"))
        )
        val edited = TranscriptProvenance.merge(
            transcript.cues,
            listOf(SubtitleCue(0L, 1_000L, "سلام دنیا"))
        )
        assertEquals("hello", edited.single().sourceText)
        assertEquals("سلام دنیا", edited.single().text)
    }


    @Test
    fun `translated transcript keeps ASR confidence for review`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/6",
            languageTag = "fa",
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 6L,
            rawCues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            cueConfidence = listOf(0.4f),
            translatedFrom = "en",
            translationProviderId = "mlkit-translate",
            sourceCues = listOf(SubtitleCue(0L, 1_000L, "hello"))
        )
        assertEquals(1, transcript.lowConfidenceCueCount)
        assertEquals(0.4f, transcript.cues.single().confidence)
        assertEquals("hello", transcript.cues.single().sourceText)
    }

    @Test
    fun `backup round trip keeps source language evidence`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/5",
            languageTag = "fa",
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 5L,
            translatedFrom = "en",
            translationProviderId = "mlkit-translate",
            sourceCues = listOf(SubtitleCue(0L, 1_000L, "hello")),
            sourceLanguageTag = "en",
            detectionEvidence = "auto:text_identification:0.88"
        )
        val backup = OsBackup(
            createdAtMs = 1L,
            appVersion = "4.1.0",
            transcripts = listOf(BackupTranscript.from(transcript))
        )
        val restored = BackupCodec.decode(BackupCodec.encode(backup)).transcripts.single().toTranscript()
        assertEquals("en", restored.sourceLanguageTag)
        assertEquals("auto:text_identification:0.88", restored.detectionEvidence)
        assertEquals("hello", restored.cues.single().sourceText)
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
