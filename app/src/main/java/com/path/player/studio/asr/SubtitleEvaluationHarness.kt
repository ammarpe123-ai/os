package com.path.player.studio.asr

import com.path.player.subtitles.SubtitleCue

/**
 * Thresholds used only for reporting readability. They are conventional subtitle
 * guidelines, not a claim about any particular audience.
 */
data class SubtitleReadabilityConfig(
    val maxCharactersPerSecond: Double = 21.0,
    val maxCharactersPerLine: Int = 42,
    val maxLines: Int = 2,
    val minCueDurationMs: Long = 700L,
    val maxCueDurationMs: Long = 7_000L,
    val maxGapMs: Long = 2_000L
)

data class SubtitleCueMetrics(
    val cueCount: Int,
    val meanCharactersPerSecond: Double,
    val maxCharactersPerSecond: Double,
    val cuesOverCps: Int,
    val cuesWithOverlongLine: Int,
    val cuesWithTooManyLines: Int,
    val shortCues: Int,
    val longCues: Int,
    val overlaps: Int,
    val longGaps: Int
)

data class SubtitleEvaluation(
    val transcript: PersianEvaluationReport,
    val cues: SubtitleCueMetrics
)

/**
 * Deterministic evaluation harness for WER/CER and subtitle readability.
 *
 * It scores a supplied reference against a supplied hypothesis; it never creates a
 * reference, never invents scores, and never downloads a dataset. Fixtures live in
 * `app/src/test/resources/subtitle-eval` and are explicitly synthetic.
 */
object SubtitleEvaluationHarness {
    fun parseTsv(text: String): List<PersianEvaluationSample> =
        text.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapIndexed { index, line ->
                val columns = line.split('\t')
                when (columns.size) {
                    2 -> PersianEvaluationSample(
                        id = "line-${index + 1}",
                        reference = columns[0],
                        hypothesis = columns[1]
                    )
                    3 -> PersianEvaluationSample(
                        id = columns[0],
                        reference = columns[1],
                        hypothesis = columns[2]
                    )
                    else -> error("Expected 2 or 3 tab-separated columns on line ${index + 1}.")
                }
            }
            .toList()

    fun evaluate(
        samples: List<PersianEvaluationSample>,
        cues: List<SubtitleCue> = emptyList(),
        config: SubtitleReadabilityConfig = SubtitleReadabilityConfig()
    ): SubtitleEvaluation = SubtitleEvaluation(
        transcript = PersianWerEvaluator.evaluateCorpus(samples),
        cues = cueMetrics(cues, config)
    )

    fun cueMetrics(
        cues: List<SubtitleCue>,
        config: SubtitleReadabilityConfig = SubtitleReadabilityConfig()
    ): SubtitleCueMetrics {
        if (cues.isEmpty()) {
            return SubtitleCueMetrics(0, 0.0, 0.0, 0, 0, 0, 0, 0, 0, 0)
        }
        val cpsValues = ArrayList<Double>(cues.size)
        var overCps = 0
        var overlong = 0
        var tooManyLines = 0
        var short = 0
        var long = 0
        var overlaps = 0
        var gaps = 0
        cues.forEachIndexed { index, cue ->
            val duration = (cue.endMs - cue.startMs).coerceAtLeast(1L)
            val cps = cue.text.length * 1_000.0 / duration
            cpsValues += cps
            if (cps > config.maxCharactersPerSecond) overCps++
            if (cue.text.lines().any { it.length > config.maxCharactersPerLine }) overlong++
            if (cue.text.lines().size > config.maxLines) tooManyLines++
            if (duration < config.minCueDurationMs) short++
            if (duration > config.maxCueDurationMs) long++
            val previous = cues.getOrNull(index - 1) ?: return@forEachIndexed
            if (cue.startMs < previous.endMs) overlaps++
            if (cue.startMs - previous.endMs > config.maxGapMs) gaps++
        }
        return SubtitleCueMetrics(
            cueCount = cues.size,
            meanCharactersPerSecond = cpsValues.average(),
            maxCharactersPerSecond = cpsValues.max(),
            cuesOverCps = overCps,
            cuesWithOverlongLine = overlong,
            cuesWithTooManyLines = tooManyLines,
            shortCues = short,
            longCues = long,
            overlaps = overlaps,
            longGaps = gaps
        )
    }

    fun format(report: SubtitleEvaluation): String = buildString {
        append(PersianWerEvaluator.format(report.transcript))
        append(" | cues=").append(report.cues.cueCount)
        append(" meanCPS=").append(String.format(java.util.Locale.US, "%.2f", report.cues.meanCharactersPerSecond))
        append(" overCPS=").append(report.cues.cuesOverCps)
        append(" overlaps=").append(report.cues.overlaps)
    }
}
