package com.path.player.ui.os6

import com.path.player.library.LibraryVideo
import com.path.player.studio.TranscriptCue
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Repeatable JVM micro-benchmark for [MediaIntelligenceIndex] on a 5,000-cue library.
 *
 * Methodology: build the index once (that is the per-snapshot cost, not the per-keystroke cost),
 * then measure [MediaIntelligenceIndex.query] for a single-token query. [WARMUP] queries are
 * discarded, then [SAMPLES] timed queries are recorded and the median/p95/max are printed. The
 * 16 ms target is recorded in `docs/OS6.0-PHASE2-LIBRARY-REPORT.md`; this test intentionally does
 * **not** assert a wall-clock bound so shared CI hardware cannot make it flaky. It asserts only
 * correctness, so a broken index still fails here.
 */
class MediaIntelligenceIndexBenchmarkTest {

    private fun transcript(uri: String, count: Int): VideoTranscript = VideoTranscript(
        mediaUri = uri,
        languageTag = "fa",
        cues = (0 until count).map { index ->
            val text = if (index % 100 == 77) "عبارت ویژهٔ هدف $index" else "سطر معمولی $index برای سنجش"
            TranscriptCue(startMs = index * 1_500L, endMs = index * 1_500L + 1_400L, text = text)
        },
        source = TranscriptSource.LOCAL_ASR,
        updatedAtMs = 1L
    )

    @Test
    fun `5k cue query returns correct hit and reports latency`() {
        val seriesCount = 50
        val cuesPerSeries = 100
        val videos = (0 until seriesCount).map { index ->
            LibraryVideo(
                uri = "content://v$index",
                displayName = "سریال شمارهٔ $index",
                sizeBytes = 1024L * 1024L,
                lastModified = index.toLong()
            )
        }
        val transcripts = (0 until seriesCount).associate { index ->
            "content://v$index" to transcript("content://v$index", cuesPerSeries)
        }

        val buildStart = System.nanoTime()
        val index = MediaIntelligenceIndex.build(videos, transcripts)
        val buildMs = (System.nanoTime() - buildStart) / 1_000_000.0

        assertEquals(5_000, index.cueCount)

        val query = "ویژهٔ هدف"
        repeat(WARMUP) { index.query(query) }

        val samples = DoubleArray(SAMPLES)
        var lastHitStart = -1L
        for (sample in 0 until SAMPLES) {
            val start = System.nanoTime()
            val result = index.query(query)
            samples[sample] = (System.nanoTime() - start) / 1_000_000.0
            lastHitStart = result.dialogueHits.first().startMs
        }

        val sorted = samples.sorted()
        val median = sorted[sorted.size / 2]
        val p95 = sorted[(sorted.size * 95) / 100]
        val max = sorted.last()

        println(
            "MediaIntelligenceIndex 5k-cue benchmark: " +
                "build=%.2fms warmup=%d samples=%d median=%.3fms p95=%.3fms max=%.3fms".format(
                    buildMs, WARMUP, SAMPLES, median, p95, max
                )
        )

        // Correctness, not timing: the first cue (index 77 of series 0) is the known hit.
        assertEquals(77 * 1_500L, lastHitStart)
    }

    private companion object {
        const val WARMUP = 100
        const val SAMPLES = 200
    }
}
