package com.path.player.subtitles.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerClustererTest {

    @Test
    fun `separates two well-spaced speaker groups`() {
        val embeddings = listOf(
            floatArrayOf(1f, 0f, 0f),
            floatArrayOf(0.98f, 0.02f, 0f),
            floatArrayOf(0f, 1f, 0f),
            floatArrayOf(0.01f, 0.99f, 0f)
        )
        val result = SpeakerClusterer.cluster(embeddings, listOf(2_000L, 2_000L, 2_000L, 2_000L))
        assertEquals(2, result.speakerCount)
        // The first two segments share a speaker, the last two share another.
        assertEquals(result.segments[0].speakerId, result.segments[1].speakerId)
        assertEquals(result.segments[2].speakerId, result.segments[3].speakerId)
        assertTrue(result.segments[0].speakerId != result.segments[2].speakerId)
        assertFalse(result.segments.any { it.isUnknown })
    }

    @Test
    fun `short segments are marked unknown instead of guessed`() {
        val embeddings = listOf(floatArrayOf(1f, 0f), floatArrayOf(1f, 0f))
        val result = SpeakerClusterer.cluster(embeddings, listOf(100L, 100L))
        assertTrue(result.segments.all { it.isUnknown })
        assertEquals(0, result.speakerCount)
    }

    @Test
    fun `max speakers forces merging beyond the threshold`() {
        val embeddings = (0 until 4).map { index ->
            val vector = FloatArray(4)
            vector[index] = 1f
            vector
        }
        val result = SpeakerClusterer.cluster(
            embeddings,
            List(4) { 2_000L },
            DiarizationOptions(maxSpeakers = 2, mergeDistanceThreshold = 0.0)
        )
        assertTrue(result.speakerCount <= 2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `input beyond the CPU cap is rejected`() {
        SpeakerClusterer.cluster(
            List(20) { floatArrayOf(1f, 0f) },
            List(20) { 2_000L },
            DiarizationOptions(maxAnalysisSegments = 10)
        )
    }

    @Test
    fun `empty input yields an empty result`() {
        val result = SpeakerClusterer.cluster(emptyList(), emptyList())
        assertTrue(result.segments.isEmpty())
        assertEquals(0, result.speakerCount)
    }
}
