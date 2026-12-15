package com.path.player.studio

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptModelsTest {

    @Test
    fun `fromDocument preserves raw text confidence and provenance`() {
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/1",
            languageTag = "fa-IR",
            cues = listOf(
                SubtitleCue(0L, 1_000L, "سلام دنیا"),
                SubtitleCue(1_000L, 2_000L, "خوب")
            ),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 1L,
            rawCues = listOf(
                SubtitleCue(0L, 1_000L, "سلام دنيا"),
                SubtitleCue(1_000L, 2_000L, "خوب")
            ),
            cueConfidence = listOf(0.4f, 0.9f),
            providerId = "vosk-android",
            modelId = "vosk-small-fa-0.42"
        )

        assertTrue(transcript.hasRawText)
        assertEquals("سلام دنيا", transcript.cues[0].rawText)
        assertNull(transcript.cues[1].rawText)
        assertEquals(1, transcript.lowConfidenceCueCount)
        assertEquals("سلام دنيا", transcript.toRawSubtitleCues()[0].text)
        assertEquals("سلام دنیا", transcript.toSubtitleCues()[0].text)
        assertEquals("vosk-android", transcript.providerId)
        assertEquals("vosk-small-fa-0.42", transcript.modelId)
    }

    @Test
    fun `raw cues must align with normalized cues`() {
        assertThrows(IllegalArgumentException::class.java) {
            VideoTranscript.fromDocument(
                mediaUri = "content://video/1",
                languageTag = "fa-IR",
                cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
                source = TranscriptSource.LOCAL_ASR,
                updatedAtMs = 1L,
                rawCues = emptyList()
            )
        }
    }

    @Test
    fun `timing-only edits keep raw text and confidence`() {
        val previous = listOf(
            TranscriptCue(0L, 1_000L, "سلام", rawText = "سلام", confidence = 0.7f),
            TranscriptCue(1_000L, 2_000L, "دنیا", confidence = 0.9f)
        )
        val shifted = listOf(
            SubtitleCue(500L, 1_500L, "سلام"),
            SubtitleCue(1_500L, 2_500L, "دنیا")
        )

        val merged = TranscriptProvenance.merge(previous, shifted)

        assertEquals("سلام", merged[0].rawText)
        assertEquals(0.7f, merged[0].confidence)
        assertEquals(0.9f, merged[1].confidence)
    }

    @Test
    fun `text edits drop stale raw text and confidence`() {
        val previous = listOf(
            TranscriptCue(0L, 1_000L, "سلام", rawText = "سلام خام", confidence = 0.7f)
        )

        val merged = TranscriptProvenance.merge(
            previous,
            listOf(SubtitleCue(0L, 1_000L, "سلام دنیا"))
        )

        assertNull(merged.single().rawText)
        assertNull(merged.single().confidence)
    }

    @Test
    fun `structural insert keeps untouched provenance`() {
        val previous = listOf(
            TranscriptCue(0L, 1_000L, "یک", rawText = "يك", confidence = 0.5f),
            TranscriptCue(1_000L, 2_000L, "دو", confidence = 0.8f)
        )
        val inserted = listOf(
            SubtitleCue(0L, 1_000L, "یک"),
            SubtitleCue(1_000L, 2_000L, "دو"),
            SubtitleCue(2_000L, 3_000L, "جدید")
        )

        val merged = TranscriptProvenance.merge(previous, inserted)

        assertEquals("يك", merged[0].rawText)
        assertEquals(0.5f, merged[0].confidence)
        assertEquals(0.8f, merged[1].confidence)
        assertNull(merged[2].rawText)
        assertNull(merged[2].confidence)
    }
}
