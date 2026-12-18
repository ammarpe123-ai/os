package com.path.player.subtitles

/** A measurable problem found in a subtitle timeline. No text is generated. */
enum class SubtitleIssueKind {
    OVERLAP,
    LONG_GAP,
    TOO_SHORT,
    TOO_LONG,
    TOO_FAST,
    TOO_SLOW,
    LINE_TOO_LONG,
    TOO_MANY_LINES,
    DUPLICATE_TEXT,
    EMPTY_TEXT
}

enum class SubtitleIssueSeverity { INFO, WARNING, ERROR }

data class SubtitleIssue(
    val kind: SubtitleIssueKind,
    val severity: SubtitleIssueSeverity,
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val measured: Double,
    val threshold: Double
)

data class SubtitleQualityReport(
    val cueCount: Int,
    val speechDurationMs: Long,
    val averageCharactersPerSecond: Double,
    val maxCharactersPerSecond: Double,
    /** A bounded sample of issues for display; exact totals live in the count maps. */
    val issues: List<SubtitleIssue>,
    val readabilityScore: Int,
    val issueCounts: Map<SubtitleIssueKind, Int> = issues.groupingBy { it.kind }.eachCount(),
    val severityCounts: Map<SubtitleIssueSeverity, Int> = issues.groupingBy { it.severity }.eachCount(),
    val totalIssueCount: Int = issues.size,
    /** True when [issues] holds only a sample because the exact count exceeded the cap. */
    val truncated: Boolean = false
) {
    fun count(kind: SubtitleIssueKind): Int = issueCounts[kind] ?: 0

    val errorCount: Int get() = severityCounts[SubtitleIssueSeverity.ERROR] ?: 0
    val warningCount: Int get() = severityCounts[SubtitleIssueSeverity.WARNING] ?: 0
    val infoCount: Int get() = severityCounts[SubtitleIssueSeverity.INFO] ?: 0
}

/**
 * Deterministic subtitle quality checks derived only from cue text and timing. Thresholds are
 * conventional readability limits, not a model prediction.
 */
object SubtitleQuality {
    const val MAX_CHARACTERS_PER_SECOND = 21.0
    const val MIN_CUE_DURATION_MS = 700L
    const val MAX_CUE_DURATION_MS = 7_000L
    const val MAX_LINE_CHARACTERS = 42
    const val MAX_LINES = 2
    const val LONG_GAP_MS = 3_000L
    const val SLOW_CHARACTERS_PER_SECOND = 5.0
    const val MAX_ISSUES = 1_000

    fun analyze(cues: List<SubtitleCue>): SubtitleQualityReport {
        if (cues.isEmpty()) {
            return SubtitleQualityReport(0, 0L, 0.0, 0.0, emptyList(), 100)
        }
        val ordered = cues.sortedBy { it.startMs }
        val issues = ArrayList<SubtitleIssue>()
        val issueCounts = HashMap<SubtitleIssueKind, Int>()
        val severityCounts = HashMap<SubtitleIssueSeverity, Int>()
        var totalIssues = 0
        var penalty = 0.0
        var speechDuration = 0L
        var cursor = 0L
        var cpsTotal = 0.0
        var maxCps = 0.0
        var previous: SubtitleCue? = null
        // Highest end seen so far. Nested intervals must overlap against this, not only
        // the immediately previous cue, or a short cue inside a long one hides the overlap.
        var coveredEnd = Long.MIN_VALUE

        fun add(issue: SubtitleIssue) {
            issueCounts.merge(issue.kind, 1, Int::plus)
            severityCounts.merge(issue.severity, 1, Int::plus)
            totalIssues++
            penalty += when (issue.severity) {
                SubtitleIssueSeverity.ERROR -> 6.0
                SubtitleIssueSeverity.WARNING -> 1.5
                SubtitleIssueSeverity.INFO -> 0.25
            }
            if (issues.size < MAX_ISSUES) issues += issue
        }

        ordered.forEachIndexed { index, cue ->
            val start = maxOf(cue.startMs, cursor)
            if (cue.endMs > start) {
                speechDuration += cue.endMs - start
                cursor = cue.endMs
            }

            val duration = (cue.endMs - cue.startMs).coerceAtLeast(1L)
            val characters = visibleCharacterCount(cue.text)
            val cps = characters * 1_000.0 / duration
            cpsTotal += cps
            maxCps = maxOf(maxCps, cps)

            if (cue.text.isBlank()) {
                add(SubtitleIssue(SubtitleIssueKind.EMPTY_TEXT, SubtitleIssueSeverity.ERROR, index, cue.startMs, cue.endMs, 0.0, 1.0))
            }
            if (duration < MIN_CUE_DURATION_MS) {
                add(SubtitleIssue(SubtitleIssueKind.TOO_SHORT, SubtitleIssueSeverity.WARNING, index, cue.startMs, cue.endMs, duration.toDouble(), MIN_CUE_DURATION_MS.toDouble()))
            }
            if (duration > MAX_CUE_DURATION_MS) {
                add(SubtitleIssue(SubtitleIssueKind.TOO_LONG, SubtitleIssueSeverity.WARNING, index, cue.startMs, cue.endMs, duration.toDouble(), MAX_CUE_DURATION_MS.toDouble()))
            }
            if (cps > MAX_CHARACTERS_PER_SECOND) {
                add(SubtitleIssue(SubtitleIssueKind.TOO_FAST, SubtitleIssueSeverity.WARNING, index, cue.startMs, cue.endMs, cps, MAX_CHARACTERS_PER_SECOND))
            } else if (duration >= 2_000L && cps < SLOW_CHARACTERS_PER_SECOND && characters > 0) {
                add(SubtitleIssue(SubtitleIssueKind.TOO_SLOW, SubtitleIssueSeverity.INFO, index, cue.startMs, cue.endMs, cps, SLOW_CHARACTERS_PER_SECOND))
            }

            val lines = cue.text.lines().filter { it.isNotBlank() }
            if (lines.size > MAX_LINES) {
                add(SubtitleIssue(SubtitleIssueKind.TOO_MANY_LINES, SubtitleIssueSeverity.WARNING, index, cue.startMs, cue.endMs, lines.size.toDouble(), MAX_LINES.toDouble()))
            }
            val longest = lines.maxOfOrNull { it.trim().length } ?: 0
            if (longest > MAX_LINE_CHARACTERS) {
                add(SubtitleIssue(SubtitleIssueKind.LINE_TOO_LONG, SubtitleIssueSeverity.WARNING, index, cue.startMs, cue.endMs, longest.toDouble(), MAX_LINE_CHARACTERS.toDouble()))
            }

            if (coveredEnd != Long.MIN_VALUE) {
                if (cue.startMs < coveredEnd) {
                    add(SubtitleIssue(SubtitleIssueKind.OVERLAP, SubtitleIssueSeverity.ERROR, index, cue.startMs, cue.endMs, (coveredEnd - cue.startMs).toDouble(), 0.0))
                }
                val gap = cue.startMs - coveredEnd
                if (gap >= LONG_GAP_MS) {
                    add(SubtitleIssue(SubtitleIssueKind.LONG_GAP, SubtitleIssueSeverity.INFO, index, coveredEnd, cue.startMs, gap.toDouble(), LONG_GAP_MS.toDouble()))
                }
            }
            previous?.let { prior ->
                if (normalizedText(cue.text) == normalizedText(prior.text)) {
                    add(SubtitleIssue(SubtitleIssueKind.DUPLICATE_TEXT, SubtitleIssueSeverity.WARNING, index, cue.startMs, cue.endMs, 1.0, 1.0))
                }
            }
            coveredEnd = maxOf(coveredEnd, cue.endMs)
            previous = cue
        }

        val averageCps = cpsTotal / ordered.size
        return SubtitleQualityReport(
            cueCount = ordered.size,
            speechDurationMs = speechDuration,
            averageCharactersPerSecond = averageCps,
            maxCharactersPerSecond = maxCps,
            issues = issues,
            readabilityScore = (100.0 - penalty).coerceIn(0.0, 100.0).toInt(),
            issueCounts = issueCounts,
            severityCounts = severityCounts,
            totalIssueCount = totalIssues,
            truncated = totalIssues > issues.size
        )
    }

    fun charactersPerSecond(cue: SubtitleCue): Double {
        val duration = (cue.endMs - cue.startMs).coerceAtLeast(1L)
        return visibleCharacterCount(cue.text) * 1_000.0 / duration
    }

    /** Counts visible characters, excluding whitespace and direction marks. */
    fun visibleCharacterCount(text: String): Int = text.count { character ->
        !character.isWhitespace() && character != '\u200E' && character != '\u200F' &&
            character != '\u202A' && character != '\u202B' && character != '\u202C'
    }

    private fun normalizedText(text: String): String =
        text.filter { it.isLetterOrDigit() }.lowercase(java.util.Locale.ROOT)
}
