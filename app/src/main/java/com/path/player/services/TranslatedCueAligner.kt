package com.path.player.services

/**
 * Distributes one context-aware translated sentence back across the source cues it came from.
 *
 * ML Kit translates a joined sentence more naturally than isolated fragments, but the subtitle
 * still needs one text per original cue with unchanged timing. This aligner prefers clause
 * boundaries (punctuation) so names and phrases are not cut mid-clause, and only falls back to
 * word-level distribution when the translation has fewer clauses than cues. It returns null when
 * a faithful one-to-one split is impossible, so the caller can translate cues individually
 * instead of inventing empty or duplicated text.
 */
object TranslatedCueAligner {
    private val CLAUSE_BOUNDARY = Regex("(?<=[.!?؟。…;؛،,:])\\s+")

    fun align(translated: String, sourceTexts: List<String>): List<String>? {
        val text = translated.trim()
        if (sourceTexts.isEmpty() || text.isEmpty()) return null
        if (sourceTexts.size == 1) return listOf(text)

        val lengths = sourceTexts.map { it.trim().length.coerceAtLeast(1) }
        val totalSource = lengths.sum()
        val clauses = splitClauses(text)
        if (clauses.size >= sourceTexts.size) {
            splitByClauses(clauses, lengths, totalSource)?.let { return it }
        }
        return BoundedSentenceBatcher.split(text, lengths)
    }

    private fun splitClauses(text: String): List<String> =
        CLAUSE_BOUNDARY.split(text).map { it.trim() }.filter { it.isNotEmpty() }

    private fun splitByClauses(
        clauses: List<String>,
        lengths: List<Int>,
        totalSource: Int
    ): List<String>? {
        val totalTranslated = clauses.sumOf { it.length + 1 }
        val output = ArrayList<String>(lengths.size)
        var index = 0
        var assignedCharacters = 0
        var cumulativeSource = 0
        lengths.forEachIndexed { position, length ->
            cumulativeSource += length
            val remainingCues = lengths.size - position
            if (clauses.size - index < remainingCues) return null
            val target = (cumulativeSource.toDouble() / totalSource * totalTranslated).toInt()
            val part = StringBuilder()
            while (index < clauses.size) {
                part.append(clauses[index]).append(' ')
                assignedCharacters += clauses[index].length + 1
                index++
                val remainingClauses = clauses.size - index
                if (remainingClauses < remainingCues - 1) return null
                if (remainingClauses == remainingCues - 1) break
                if (assignedCharacters >= target) break
            }
            val trimmed = part.toString().trim()
            if (trimmed.isEmpty()) return null
            output += trimmed
        }
        if (index != clauses.size) {
            // The final cue absorbs a trailing clause only when it would otherwise be lost.
            if (output.isEmpty()) return null
            val trailing = clauses.drop(index).joinToString(" ").trim()
            if (trailing.isNotEmpty()) output[output.lastIndex] = (output.last() + " " + trailing).trim()
        }
        return output.takeIf { parts -> parts.all { it.isNotBlank() } }
    }
}
