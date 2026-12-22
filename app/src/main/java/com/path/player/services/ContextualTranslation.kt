package com.path.player.services

import com.path.player.subtitles.SubtitleCue

/**
 * Groups only genuine sentence fragments so one provider call can see bounded context.
 *
 * The previous implementation grouped every run of cues without terminal punctuation and then
 * split the translated sentence proportionally by character count. That is unsafe: Persian word
 * order and length differ from English, so the split could attach half a sentence to the wrong
 * cue. This planner is deliberately conservative:
 *
 * - a cue that already ends a sentence is never joined to the next cue;
 * - a long cue is never treated as a fragment, even without punctuation;
 * - a likely new sentence (Latin uppercase start after a non-trivial cue) is not joined;
 * - a dialogue dash or an all-caps speaker label starts a new group;
 * - the cue and character caps stay bounded.
 */
object ContextualCueGroupPlanner {
    /** Longer than this is a full line, not a fragment, even when punctuation is missing. */
    const val MAX_FRAGMENT_CHARACTERS = 42

    private val TERMINAL = setOf('.', '!', '?', '؟', '。', '…', '؛', ';', ':')
    private val DIALOGUE_DASHES = setOf('-', '–', '—', '―')

    fun plan(
        cues: List<SubtitleCue>,
        maxCues: Int = 3,
        maxCharacters: Int = 600
    ): List<List<Int>> {
        require(maxCues >= 1) { "maxCues must be positive." }
        require(maxCharacters > 0) { "maxCharacters must be positive." }
        if (cues.isEmpty()) return emptyList()
        val groups = ArrayList<List<Int>>()
        var current = ArrayList<Int>()
        var characters = 0
        cues.forEachIndexed { index, cue ->
            val text = cue.text.trim()
            if (current.isEmpty()) {
                current += index
                characters = text.length
                return@forEachIndexed
            }
            val previous = cues[current.last()].text.trim()
            val canJoin = current.size < maxCues &&
                characters + 1 + text.length <= maxCharacters &&
                isContinuation(previous, text)
            if (canJoin) {
                current += index
                characters += 1 + text.length
            } else {
                groups += current
                current = ArrayList<Int>().apply { add(index) }
                characters = text.length
            }
        }
        if (current.isNotEmpty()) groups += current
        return groups
    }

    fun isContinuation(previous: String, next: String): Boolean {
        val previousTrimmed = previous.trim()
        val nextTrimmed = next.trim()
        if (previousTrimmed.isEmpty() || nextTrimmed.isEmpty()) return false
        if (previousTrimmed.last() in TERMINAL) return false
        if (previousTrimmed.length > MAX_FRAGMENT_CHARACTERS) return false
        if (nextTrimmed.first() in DIALOGUE_DASHES) return false
        if (nextTrimmed.first().isUpperCase() && previousTrimmed.length > 12) return false
        // A speaker label such as "ALI:" or "[door slams]" starts a new turn, not a fragment.
        val colon = nextTrimmed.indexOf(':')
        if (colon in 1..24 && nextTrimmed.substring(0, colon).none { it.isLowerCase() }) return false
        if (nextTrimmed.startsWith("[")) return false
        return true
    }
}

/**
 * Splits one context-aware translation back across its source cues and validates every part.
 *
 * It returns null instead of guessing: the engine then translates the cues individually, which
 * is slower but never shows a fragment that failed the Persian output check or duplicated text.
 */
object ContextualCueAssembler {
    fun split(
        translated: String,
        sources: List<SubtitleCue>,
        targetLanguageTag: String
    ): List<String>? {
        if (sources.size <= 1) return if (sources.isEmpty()) null else listOf(translated.trim())
        val parts = TranslatedCueAligner.align(translated, sources.map { it.text }) ?: return null
        if (parts.size != sources.size) return null
        if (parts.any { it.isBlank() }) return null
        // A duplicated part for different source cues is a split failure, not a translation.
        val normalizedParts = parts.map { it.trim() }
        if (normalizedParts.toSet().size != normalizedParts.size) return null
        parts.forEachIndexed { index, part ->
            val source = sources[index]
            val issues = TranslationQualityGuard.blockingIssues(
                listOf(TranslatedCue(source.startMs, source.endMs, part)),
                targetLanguageTag,
                listOf(source)
            )
            if (issues.isNotEmpty()) return null
        }
        return normalizedParts
    }
}
