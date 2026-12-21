package com.path.player.subtitles.diarization

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class DiarizationPipelineTest {

    private val sampleRate = 16_000

    /** A voiced-like harmonic band around [base], distinct enough to represent one speaker. */
    private fun band(base: Double, seconds: Double): FloatArray {
        val count = (seconds * sampleRate).toInt()
        val harmonics = doubleArrayOf(1.0, 2.0, 3.0, 4.0, 5.0)
        return FloatArray(count) { index ->
            var value = 0.0
            harmonics.forEachIndexed { order, harmonic ->
                value += sin(2.0 * PI * base * harmonic * index / sampleRate + order) / (order + 1)
            }
            (0.2 * value).toFloat()
        }
    }

    private fun segment(startMs: Long, speakerBase: Double): AudioSegment =
        AudioSegment(startMs, startMs + 1_500L, band(speakerBase, 1.5))

    @Test
    fun `clusters two alternating speakers and keeps them apart`() {
        val segments = listOf(
            segment(0L, 180.0),
            segment(2_000L, 2_600.0),
            segment(4_000L, 180.0),
            segment(6_000L, 2_600.0)
        )
        val report = DiarizationPipeline.diarize(
            segments,
            sampleRate,
            DiarizationOptions(mergeDistanceThreshold = 0.5)
        )
        assertEquals(2, report.speakerCount)
        assertEquals(report.segments[0].speakerId, report.segments[2].speakerId)
        assertEquals(report.segments[1].speakerId, report.segments[3].speakerId)
        assertTrue(report.segments[0].speakerId != report.segments[1].speakerId)

        val reference = listOf(0, 1, 0, 1)
        val predicted = report.segments.map { if (it.isUnknown) -1 else it.speakerId }
        val score = DiarizationEvaluator.score(reference, predicted)
        assertEquals(1.0, score.accuracy, 1e-9)
    }

    @Test
    fun `assigns cues to the overlapping speaker`() {
        val report = DiarizationReport(
            segments = listOf(
                DiarizedSegment(0L, 2_000L, speakerId = 0, confidence = 0.9, isUnknown = false),
                DiarizedSegment(2_000L, 4_000L, speakerId = 1, confidence = 0.9, isUnknown = false)
            ),
            speakerCount = 2,
            unknownSegments = 0
        )
        val cues = listOf(
            SubtitleCue(0L, 1_500L, "first"),
            SubtitleCue(2_200L, 3_800L, "second")
        )
        assertEquals(listOf(0, 1), DiarizationPipeline.assignToCues(cues, report))
    }

    @Test
    fun `cue without a confident overlap is unknown`() {
        val report = DiarizationReport(
            segments = listOf(
                DiarizedSegment(0L, 1_000L, SpeakerClusterer.UNKNOWN_SPEAKER, 0.0, true)
            ),
            speakerCount = 0,
            unknownSegments = 1
        )
        val cues = listOf(SubtitleCue(0L, 900L, "only"))
        assertEquals(listOf(-1), DiarizationPipeline.assignToCues(cues, report))
    }

    @Test
    fun `empty audio yields an empty report`() {
        val report = DiarizationPipeline.diarize(emptyList(), sampleRate)
        assertTrue(report.isEmpty)
        assertEquals(0, report.speakerCount)
    }
    @Test
    fun `silence and noise never become a confident speaker`() {
        val silence = AudioSegment(0L, 1_500L, FloatArray(sampleRate))
        val noise = AudioSegment(2_000L, 3_500L, FloatArray(sampleRate) { index ->
            if (index % 2 == 0) 0.01f else -0.01f
        })

        val report = DiarizationPipeline.diarize(listOf(silence, noise), sampleRate)

        assertEquals(0, report.speakerCount)
        assertTrue(report.segments.all { it.isUnknown })
    }

}
