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

    fun removeDuplicateCues(cues: List<SubtitleCue>): SubtitleFixResult {
        val ordered = cues.sortedBy { it.startMs }
        val result = ArrayList<SubtitleCue>(ordered.size)
        var removed = 0
        ordered.forEach { cue ->
            val previous = result.lastOrNull()
            if (previous != null && normalized(previous.text) == normalized(cue.text) &&
                normalized(cue.text).isNotEmpty()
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
            val trimmedPreviousDuration = current.startMs - previous.startMs
            if (trimmedPreviousDuration >= MIN_REPAIRED_DURATION_MS) {
                ordered[index - 1] = previous.copy(endMs = current.startMs)
                resolved++
                continue
            }
            val shiftedDuration = current.endMs - previous.endMs
            if (shiftedDuration >= MIN_REPAIRED_DURATION_MS) {
                ordered[index] = current.copy(startMs = previous.endMs)
                resolved++
            } else {
                unresolved++
            }
        }
        return SubtitleFixResult(ordered.toList(), 0, resolved, unresolved)
    }

    private fun normalized(text: String): String =
        text.filter { it.isLetterOrDigit() }.lowercase(java.util.Locale.ROOT)
}
