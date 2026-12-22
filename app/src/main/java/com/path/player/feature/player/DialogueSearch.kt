package com.path.player.feature.player

import com.path.player.subtitles.SubtitleCue
import java.util.Locale

/**
 * In-player dialogue lookup. It only searches cue text that already exists for the active
 * media and never invents context or a timeline entry.
 */
object DialogueSearch {
    const val DEFAULT_LIMIT = 40
    const val BROWSE_LIMIT = 20

    fun fold(value: String): String = buildString(value.length) {
        value.lowercase(Locale.ROOT).forEach { character ->
            when (character) {
                '\u064A', '\u0649' -> append('\u06CC')
                '\u0643' -> append('\u06A9')
                '\u0629', '\u06C0' -> append('\u0647')
                '\u0623', '\u0625' -> append('\u0627')
                in '\u064B'..'\u0652', '\u0670', '\u0640' -> Unit
                '\u200C', '\u200D', '\u200E', '\u200F', '\u061C', '\uFEFF' -> Unit
                in '\u06F0'..'\u06F9' -> append('0' + (character - '\u06F0'))
                in '\u0660'..'\u0669' -> append('0' + (character - '\u0660'))
                else -> if (!character.isWhitespace()) append(character)
            }
        }
    }

    fun query(
        cues: List<SubtitleCue>,
        query: String,
        limit: Int = DEFAULT_LIMIT
    ): List<SubtitleCue> {
        if (limit <= 0) return emptyList()
        val folded = fold(query.trim())
        if (folded.isEmpty()) return cues.take(limit.coerceAtMost(BROWSE_LIMIT))
        return cues.asSequence()
            .filter { fold(it.text).contains(folded) }
            .take(limit)
            .toList()
    }
}
