package com.path.player.subtitles

data class SubtitleFixResult(
    val cues: List<SubtitleCue>,
    val removed: Int,
    val resolved: Int,
    val unresolved: Int
)

/**
 * Conservative, deterministic repairs. Text is never rewritten; only clearly invalid timing
 * is adjusted and only exact consecutive duplicates are removed. Anything ambiguous is left
 * untouched and counted as unresolved so the user decides.
 */
object SubtitleQualityFixer {
    const val MIN_REPAIRED_DURATION_MS = 300L
    const val SIMULTANEOUS_START_TOLERANCE_MS = 250L
    const val SIMULTANEOUS_END_TOLERANCE_MS = 1_000L
    const val SIMULTANEOUS_DURATION_TOLERANCE_MS = 500L

    fun removeDuplicateCues(cues: List<SubtitleCue>): SubtitleFixResult {
        val ordered = cues.sortedBy { it.startMs }
        val result = ArrayList<SubtitleCue>(ordered.size)
        var removed = 0
        ordered.forEach { cue ->
            val previous = result.lastOrNull()
            if (previous != null && normalized(previous.text) == normalized(cue.text) &&
                normalized(cue.text).isNotEmpty() && overlaps(previous, cue)
            ) {
                removed++
            } else {
                result += cue
            }
        }
        return SubtitleFixResult(result, removed, 0, 0)
    }

    fun resolveOverlaps(cues: List<SubtitleCue>): SubtitleFixResult {
        val ordered = cues.sortedBy { it.startMs }.toMutableList()
        var resolved = 0
        var unresolved = 0
        for (index in 1 until ordered.size) {
            val previous = ordered[index - 1]
            val current = ordered[index]
            if (current.startMs >= previous.endMs) continue
            if (isIntentionalSimultaneous(previous, current)) {
                unresolved++
                continue
            }
            val trimmedPreviousDuration = current.startMs - previous.startMs
            if (trimmedPreviousDuration >= MIN_REPAIRED_DURATION_MS) {
                ordered[index - 1] = previous.copy(endMs = current.startMs)
                resolved++
                continue
            }
            val shiftedDuration = current.endMs - previous.endMs
            // Shifting the start forward must not push this cue past the next one; that would
            // return an unordered list that writers reject and that reorders dialogue. Leave
            // the pair unresolved instead.
            val nextStart = ordered.getOrNull(index + 1)?.startMs
            val keepsOrder = nextStart == null || previous.endMs <= nextStart
            if (shiftedDuration >= MIN_REPAIRED_DURATION_MS && keepsOrder) {
                ordered[index] = current.copy(startMs = previous.endMs)
                resolved++
            } else {
                unresolved++
            }
        }
        return SubtitleFixResult(ordered.toList(), 0, resolved, unresolved)
    }

    private fun overlaps(first: SubtitleCue, second: SubtitleCue): Boolean =
        second.startMs < first.endMs && second.endMs > first.startMs

    /** Simultaneous cues with different text are bilingual pairs, not a timing defect. */
    private fun isIntentionalSimultaneous(first: SubtitleCue, second: SubtitleCue): Boolean {
        val firstDuration = first.endMs - first.startMs
        val secondDuration = second.endMs - second.startMs
        return normalized(first.text) != normalized(second.text) &&
            kotlin.math.abs(first.startMs - second.startMs) <= SIMULTANEOUS_START_TOLERANCE_MS &&
            minOf(firstDuration, secondDuration) >= MIN_REPAIRED_DURATION_MS &&
            (
                kotlin.math.abs(first.endMs - second.endMs) <= SIMULTANEOUS_END_TOLERANCE_MS ||
                    kotlin.math.abs(firstDuration - secondDuration) <= SIMULTANEOUS_DURATION_TOLERANCE_MS
                )
    }

    private fun normalized(text: String): String =
        text.filter { it.isLetterOrDigit() }.lowercase(java.util.Locale.ROOT)
}
