package com.path.player.studio

import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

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
    fun `timestamp editor round trip stays parseable under persian locale`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("fa"))
            val formatted = formatTimestamp(65_000L)
            assertEquals("01:05", formatted)
            assertEquals(65_000L, parseTimestampInput(formatted))
            assertEquals(65_000L, parseTimestampInput("۰۱:۰۵"))
            assertEquals(65_000L, parseTimestampInput("٠١:٠٥"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `timestamp parser rejects negative and overflowing values`() {
        assertNull(parseTimestampInput("-1"))
        assertNull(parseTimestampInput("1:-2"))
        assertNull(parseTimestampInput("1:2:-3"))
        assertNull(parseTimestampInput("999999999999999999"))
        assertNull(parseTimestampInput("9999999999999:00:00"))
    }

    @Test
    fun `splitting an overlapping cue keeps document order exportable`() {
        val cues = listOf(
            SubtitleCue(0L, 10_000L, "one two three"),
            SubtitleCue(5_000L, 6_000L, "overlap")
        )

        val split = SubtitleStudioEditor.splitCue(cues, 0, 8_000L)

        assertEquals(listOf(0L, 5_000L, 8_000L), split.map { it.startMs })
        assertTrue(SrtWriter.write(split).isNotBlank())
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
