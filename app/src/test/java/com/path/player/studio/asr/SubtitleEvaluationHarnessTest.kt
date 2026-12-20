package com.path.player.studio.asr

import com.path.player.subtitles.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleEvaluationHarnessTest {
    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("subtitle-eval/$name")) {
            "Missing fixture $name"
        }.bufferedReader().use { it.readText() }

    @Test
    fun `english fixture has reproducible WER and CER`() {
        val samples = SubtitleEvaluationHarness.parseTsv(fixture("synthetic-en.tsv"))
        assertEquals(2, samples.size)
        val report = SubtitleEvaluationHarness.evaluate(samples).transcript
        assertEquals(11, report.word.referenceWords)
        assertEquals(1, report.word.errors)
        assertEquals(1.0 / 11.0, report.wer, 1e-9)
        assertEquals(45, report.character.referenceCharacters)
        assertEquals(1, report.character.distance)
        assertEquals(1.0 / 45.0, report.cer, 1e-9)
    }

    @Test
    fun `persian fixture has reproducible WER and CER`() {
        val samples = SubtitleEvaluationHarness.parseTsv(fixture("synthetic-fa.tsv"))
        assertEquals(2, samples.size)
        val report = SubtitleEvaluationHarness.evaluate(samples).transcript
        assertEquals(4, report.word.referenceWords)
        assertEquals(2, report.word.errors)
        assertEquals(0.5, report.wer, 1e-9)
        assertEquals(18, report.character.referenceCharacters)
        assertEquals(1, report.character.distance)
        assertEquals(1.0 / 18.0, report.cer, 1e-9)
    }

    @Test
    fun `cue metrics report reading load and overlaps`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "abcdefghij"),
            SubtitleCue(1_000, 1_500, "abcdefghijklmnopqrst"),
            SubtitleCue(1_400, 3_000, "a".repeat(80))
        )
        val metrics = SubtitleEvaluationHarness.cueMetrics(cues)
        assertEquals(3, metrics.cueCount)
        assertEquals(2, metrics.cuesOverCps)
        assertEquals(1, metrics.cuesWithOverlongLine)
        assertEquals(0, metrics.cuesWithTooManyLines)
        assertEquals(1, metrics.shortCues)
        assertEquals(0, metrics.longCues)
        assertEquals(1, metrics.overlaps)
        assertEquals(0, metrics.longGaps)
        assertEquals(50.0, metrics.maxCharactersPerSecond, 1e-9)
    }

    @Test
    fun `long gaps are counted separately from overlaps`() {
        val metrics = SubtitleEvaluationHarness.cueMetrics(
            listOf(
                SubtitleCue(0, 1_000, "one"),
                SubtitleCue(5_000, 6_000, "two")
            )
        )
        assertEquals(0, metrics.overlaps)
        assertEquals(1, metrics.longGaps)
    }

    @Test
    fun `empty cue list is handled`() {
        val metrics = SubtitleEvaluationHarness.cueMetrics(emptyList())
        assertEquals(0, metrics.cueCount)
        assertEquals(0.0, metrics.meanCharactersPerSecond, 0.0)
    }
}
