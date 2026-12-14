package com.path.player.studio

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptInsightsTest {
    private fun cue(start: Long, end: Long, text: String) = SubtitleCue(start, end, text)
    private fun transcriptCue(start: Long, end: Long, text: String) = TranscriptCue(start, end, text)

    @Test
    fun `chapters split on long pauses only`() {
        val cues = listOf(
            cue(0, 2_000, "خوش آمدید"),
            cue(2_500, 4_000, "به بخش اول"),
            cue(30_000, 32_000, "بخش دوم"),
            cue(33_000, 34_000, "ادامهٔ بخش دوم")
        )
        val chapters = TranscriptInsights.chapters(cues, gapMs = 10_000)

        assertEquals(2, chapters.size)
        assertEquals(0L, chapters[0].startMs)
        assertEquals(4_000L, chapters[0].endMs)
        assertEquals(2, chapters[0].cueCount)
        assertEquals(30_000L, chapters[1].startMs)
        assertEquals("بخش دوم", chapters[1].title)
    }

    @Test
    fun `single chapter covers the whole transcript`() {
        val chapters = TranscriptInsights.chapters(
            listOf(cue(0, 1_000, "یک"), cue(1_200, 2_000, "دو"))
        )
        assertEquals(1, chapters.size)
        assertEquals(2, chapters.single().cueCount)
    }

    @Test
    fun `empty transcript has no chapters or silences`() {
        assertTrue(TranscriptInsights.chapters(emptyList()).isEmpty())
        assertTrue(TranscriptInsights.silences(emptyList()).isEmpty())
        assertEquals(0L, TranscriptInsights.speechDurationMs(emptyList()))
    }

    @Test
    fun `silences include leading gap and inter-cue gaps`() {
        val cues = listOf(
            cue(2_000, 4_000, "سلام"),
            cue(8_000, 9_000, "دوباره")
        )
        val silences = TranscriptInsights.silences(cues, minSilenceMs = 1_500)

        assertEquals(2, silences.size)
        assertEquals(0L, silences[0].startMs)
        assertEquals(2_000L, silences[0].endMs)
        assertEquals(4_000L, silences[1].startMs)
        assertEquals(8_000L, silences[1].endMs)
    }

    @Test
    fun `short gaps are not reported as silence`() {
        val silences = TranscriptInsights.silences(
            listOf(cue(0, 2_000, "الف"), cue(2_400, 3_000, "ب")),
            minSilenceMs = 1_000
        )
        assertTrue(silences.isEmpty())
    }

    @Test
    fun `speech duration clamps overlapping cues`() {
        val cues = listOf(cue(0, 5_000, "الف"), cue(3_000, 7_000, "ب"))
        assertEquals(7_000L, TranscriptInsights.speechDurationMs(cues))
    }

    @Test
    fun `long titles are truncated with an ellipsis`() {
        val long = "این یک جملهٔ بسیار طولانی برای عنوان فصل است که باید کوتاه شود"
        val chapters = TranscriptInsights.chapters(listOf(cue(0, 1_000, long)))
        assertTrue(chapters.single().title.endsWith("…"))
        assertTrue(chapters.single().title.length <= 43)
    }

    @Test
    fun `summary selects repeated informative lines in chronological order`() {
        val cues = listOf(
            transcriptCue(0, 1_000, "سلام و درود"),
            transcriptCue(1_000, 2_000, "امنیت داده بسیار مهم است"),
            transcriptCue(2_000, 3_000, "امنیت داده در همه جا لازم است"),
            transcriptCue(3_000, 4_000, "و در پایان")
        )
        val summary = TranscriptInsights.summarizeTranscript(cues, maxLines = 3)
        assertTrue(summary.isNotEmpty())
        assertTrue(summary.zipWithNext().all { (left, right) -> right.startMs >= left.startMs })
        assertTrue(summary.any { it.text.contains("امنیت داده") })
    }

    @Test
    fun `summary rejects an invalid line limit`() {
        try {
            TranscriptInsights.summarizeTranscript(emptyList(), maxLines = 0)
            throw AssertionError("Expected an exception")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.isNotBlank())
        }
    }

    @Test
    fun `persian text is suggested as persian`() {
        val cues = listOf(
            transcriptCue(0, 1_000, "این یک آزمایش برای زبان فارسی است"),
            transcriptCue(1_000, 2_000, "که در آن واژه‌های فارسی زیاد است")
        )
        val suggestion = TranscriptInsights.suggestTranscriptLanguage(cues)
        assertNotNull(suggestion)
        assertEquals("fa", suggestion!!.languageTag)
        assertTrue(suggestion.confidence > 0.5f)
    }

    @Test
    fun `latin text is suggested as english`() {
        val cues = listOf(
            transcriptCue(0, 1_000, "This is a test of the language suggestion feature"),
            transcriptCue(1_000, 2_000, "The transcript has enough words for analysis")
        )
        val suggestion = TranscriptInsights.suggestTranscriptLanguage(cues)
        assertNotNull(suggestion)
        assertEquals("en", suggestion!!.languageTag)
    }

    @Test
    fun `too little text yields no language suggestion`() {
        assertNull(TranscriptInsights.suggestTranscriptLanguage(listOf(transcriptCue(0, 1_000, "hi"))))
    }

    @Test
    fun `silence detection reports leading inter cue and trailing gaps`() {
        val cues = listOf(
            transcriptCue(3_000, 4_000, "یک"),
            transcriptCue(8_000, 9_000, "دو")
        )
        val silences = TranscriptInsights.detectTranscriptSilences(
            cues = cues,
            minSilenceMs = 2_000L,
            durationMs = 15_000L
        )
        assertEquals(3, silences.size)
        assertEquals(0L, silences[0].startMs)
        assertEquals(3_000L, silences[0].endMs)
        assertEquals(4_000L, silences[1].startMs)
        assertEquals(8_000L, silences[1].endMs)
        assertEquals(9_000L, silences[2].startMs)
        assertEquals(15_000L, silences[2].endMs)
    }

    @Test
    fun `informative word count ignores stop words`() {
        val count = TranscriptInsights.informativeTranscriptWordCount(
            listOf(transcriptCue(0, 1_000, "the video and the player"))
        )
        assertEquals(2, count)
    }
}
