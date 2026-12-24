package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every displayed summary sentence must resolve to a real cue in the exact source transcript.
 * Unsupported sentences are dropped, and an all-dropped result is an honest unavailable state.
 * Authored in Phase 4; execution is deferred with the rest of the OS 6.0 suite.
 */
class SummaryGroundingTest {

    private fun transcript(vararg lines: Pair<Long, String>) = VideoTranscript(
        mediaUri = "content://movie",
        languageTag = "fa",
        cues = lines.map { (start, text) ->
            TranscriptCue(startMs = start, endMs = start + 1_500, text = text)
        },
        source = TranscriptSource.LOCAL_ASR,
        updatedAtMs = 5_000L
    )

    private fun line(startMs: Long, text: String, endMs: Long = startMs + 1_500) =
        TranscriptSummaryLine(startMs = startMs, endMs = endMs, text = text, score = 1.0)

    @Test
    fun `supported line keeps its cue id and cue text`() {
        val source = transcript(0L to "سلام دنیا", 2_000L to "کتاب روی میز است")
        val result = SummaryGrounding.ground(source, listOf(line(0L, "سلام دنیا")))
        val sentence = result.sentences.single()

        assertTrue(result.isAvailable)
        assertEquals(listOf(0), sentence.cueIds)
        assertEquals(0L, sentence.startMs)
        assertEquals(1_500L, sentence.endMs)
        assertEquals("سلام دنیا", source.cues[0].text)
        assertEquals("سلام دنیا", sentence.text)
        assertEquals(listOf(0), result.citedCueIds)
    }

    @Test
    fun `fabricated text at a real cue time is dropped`() {
        val source = transcript(0L to "سلام دنیا")
        val result = SummaryGrounding.ground(source, listOf(line(0L, "جمله‌ای که در متن نیست")))

        assertTrue(result.sentences.isEmpty())
        assertFalse(result.isAvailable)
        assertEquals(SummaryGroundingIssue.TEXT_MISMATCH, result.dropped.single().issue)
    }

    @Test
    fun `line timing that matches no cue is dropped`() {
        val source = transcript(0L to "سلام دنیا")
        val result = SummaryGrounding.ground(source, listOf(line(9_000L, "سلام دنیا")))

        assertTrue(result.sentences.isEmpty())
        assertEquals(SummaryGroundingIssue.TIMING_MISMATCH, result.dropped.single().issue)
    }

    @Test
    fun `blank line is dropped without becoming a sentence`() {
        val result = SummaryGrounding.ground(transcript(0L to "سلام"), listOf(line(0L, "   ")))
        assertEquals(SummaryGroundingIssue.EMPTY_TEXT, result.dropped.single().issue)
        assertFalse(result.isAvailable)
    }

    @Test
    fun `unsupported sentences are removed while supported ones stay`() {
        val source = transcript(0L to "سلام دنیا", 2_000L to "کتاب روی میز است")
        val result = SummaryGrounding.ground(
            source,
            listOf(line(0L, "سلام دنیا"), line(2_000L, "این جمله ساخته شده است"))
        )

        assertEquals(1, result.sentences.size)
        assertEquals(listOf(0), result.sentences.single().cueIds)
        assertEquals(1, result.dropped.size)
        assertEquals(SummaryGroundingIssue.TEXT_MISMATCH, result.dropped.single().issue)
    }

    @Test
    fun `empty transcript yields an unavailable grounded summary`() {
        val result = SummaryGrounding.summarizeAndGround(transcript())
        assertFalse(result.isAvailable)
        assertTrue(result.sentences.isEmpty())
        assertTrue(result.citedCueIds.isEmpty())
        assertEquals("content://movie", result.mediaUri)
    }

    @Test
    fun `summarize and ground cites only ids that exist in the transcript`() {
        val source = transcript(
            0L to "شهر تهران بزرگ است",
            2_000L to "تهران هوا دارد",
            4_000L to "سفر تهران خوب بود",
            6_000L to "کتاب دیگر"
        )
        val result = SummaryGrounding.summarizeAndGround(source, maxLines = 3, maxSentences = 3)

        assertTrue(result.isAvailable)
        result.sentences.forEach { sentence ->
            assertTrue(sentence.cueIds.isNotEmpty())
            sentence.cueIds.forEach { id ->
                assertTrue(id in source.cues.indices)
                assertEquals(source.cues[id].startMs, sentence.startMs)
                assertEquals(source.cues[id].endMs, sentence.endMs)
            }
            assertEquals(sentence.text, source.cues[sentence.cueIds.first()].text.trim())
        }
    }

    @Test
    fun `identical cues in the same slot cite every matching id`() {
        val source = transcript(0L to "سلام", 0L to "سلام")
        val result = SummaryGrounding.ground(source, listOf(line(0L, "سلام")))
        assertEquals(listOf(0, 1), result.sentences.single().cueIds)
    }

    @Test
    fun `max sentence limit is respected`() {
        val source = transcript(0L to "یک", 1_000L to "دو", 2_000L to "سه")
        val result = SummaryGrounding.ground(
            source,
            listOf(line(0L, "یک"), line(1_000L, "دو"), line(2_000L, "سه")),
            maxSentences = 2
        )
        assertEquals(2, result.sentences.size)
    }

    @Test
    fun `extra whitespace in a candidate still grounds to the source cue`() {
        val source = transcript(0L to "سلام   دنیا")
        val result = SummaryGrounding.ground(source, listOf(line(0L, " سلام دنیا ")))
        assertEquals(1, result.sentences.size)
        assertEquals("سلام   دنیا", result.sentences.single().text)
    }
}
