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

    @Test
    fun `a singleton cluster is unknown instead of self matching`() {
        val result = SpeakerClusterer.cluster(
            listOf(floatArrayOf(1f, 0f, 0f)),
            listOf(2_000L)
        )
        assertTrue(result.segments.single().isUnknown)
        assertEquals(0.0, result.segments.single().confidence, 1e-9)
        assertEquals(0, result.speakerCount)
    }

    @Test
    fun `confidence is not inflated by comparing a segment with itself`() {
        val result = SpeakerClusterer.cluster(
            listOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(0.98f, 0.2f, 0f)),
            listOf(2_000L, 2_000L)
        )
        assertFalse(result.segments.any { it.isUnknown })
        // Leave-one-out similarity of the two close vectors is below the 1.0 a self-match gives.
        assertTrue(result.segments.all { it.confidence < 1.0 })
    }

    @Test
    fun `zero vectors are unknown and never become a speaker`() {
        val result = SpeakerClusterer.cluster(
            listOf(FloatArray(3), FloatArray(3), floatArrayOf(1f, 0f, 0f)),
            listOf(2_000L, 2_000L, 2_000L)
        )
        assertTrue(result.segments[0].isUnknown)
        assertTrue(result.segments[1].isUnknown)
        assertEquals(0.0, result.segments[0].confidence, 1e-9)
        assertEquals(0, result.speakerCount)
    }

    @Test
    fun `non-finite vectors are unknown without crashing the clusterer`() {
        val nan = floatArrayOf(Float.NaN, 0f, 0f)
        val infinite = floatArrayOf(Float.POSITIVE_INFINITY, 0f, 0f)
        val result = SpeakerClusterer.cluster(
            listOf(nan, infinite, floatArrayOf(1f, 0f, 0f)),
            listOf(2_000L, 2_000L, 2_000L)
        )
        assertTrue(result.segments[0].isUnknown)
        assertTrue(result.segments[1].isUnknown)
        assertTrue(result.segments[0].confidence.isFinite())
        assertTrue(result.segments[1].confidence.isFinite())
    }

    @Test
    fun `ambiguous dissimilar segments stay unknown rather than being forced together`() {
        val result = SpeakerClusterer.cluster(
            listOf(
                floatArrayOf(1f, 0f, 0f),
                floatArrayOf(0f, 1f, 0f),
                floatArrayOf(0f, 0f, 1f)
            ),
            listOf(2_000L, 2_000L, 2_000L)
        )
        assertTrue(result.segments.all { it.isUnknown })
        assertEquals(0, result.speakerCount)
    }

    @Test
    fun `three separated speaker groups are all recovered`() {
        val embeddings = listOf(
            floatArrayOf(1f, 0f, 0f), floatArrayOf(0.99f, 0.01f, 0f),
            floatArrayOf(0f, 1f, 0f), floatArrayOf(0.01f, 0.99f, 0f),
            floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0.01f, 0.99f)
        )
        val result = SpeakerClusterer.cluster(embeddings, List(6) { 2_000L })
        assertEquals(3, result.speakerCount)
        assertFalse(result.segments.any { it.isUnknown })
        assertEquals(result.segments[0].speakerId, result.segments[1].speakerId)
        assertEquals(result.segments[2].speakerId, result.segments[3].speakerId)
        assertEquals(result.segments[4].speakerId, result.segments[5].speakerId)
    }
}
