package com.path.player.subtitles

import java.util.Locale

/** One user-defined term that must survive translation unchanged in meaning. */
data class TranslationTerm(
    val source: String,
    val target: String,
    /** When true a translation that drops the target term is rejected, never shown silently. */
    val required: Boolean = true,
    /** Restrict the entry to this source language (base code). Null means any source. */
    val sourceLanguageTag: String? = null,
    /** Restrict the entry to this target language (base code). Null means any target. */
    val targetLanguageTag: String? = null
) {
    fun normalized(): TranslationTerm? {
        val cleanSource = source.trim()
        val cleanTarget = target.trim()
        if (cleanSource.length < MIN_TERM_LENGTH || cleanTarget.isEmpty()) return null
        if (cleanSource.length > MAX_TERM_LENGTH || cleanTarget.length > MAX_TERM_LENGTH) return null
        if (cleanSource.equals(cleanTarget, ignoreCase = true)) return null
        val sourceTag = if (sourceLanguageTag.isNullOrBlank()) {
            null
        } else {
            normalizeTag(sourceLanguageTag) ?: return null
        }
        val targetTag = if (targetLanguageTag.isNullOrBlank()) {
            null
        } else {
            normalizeTag(targetLanguageTag) ?: return null
        }
        if (sourceTag != null && sourceTag == targetTag) return null
        return copy(
            source = cleanSource,
            target = cleanTarget,
            sourceLanguageTag = sourceTag,
            targetLanguageTag = targetTag
        )
    }

    /** True when this entry applies to a concrete pair. Null tags mean "any". */
    fun matchesPair(sourceTag: String?, targetTag: String?): Boolean {
        val source = normalizeTag(sourceTag)
        val target = normalizeTag(targetTag)
        return (sourceLanguageTag == null || sourceLanguageTag == source) &&
            (targetLanguageTag == null || targetLanguageTag == target)
    }

    companion object {
        const val MIN_TERM_LENGTH = 2
        const val MAX_TERM_LENGTH = 80
        const val MAX_ENTRIES = 200

        fun normalizeTag(value: String?): String? {
            val trimmed = value?.trim()?.replace('_', '-')?.lowercase(Locale.ROOT) ?: return null
            if (trimmed.isEmpty()) return null
            val base = trimmed.substringBefore('-')
            return base.takeIf { it.matches(Regex("[a-z]{2,3}")) }
        }
    }
}

/** Two entries claim the same source word for the same pair with different target spellings. */
data class GlossaryConflict(
    val source: String,
    val sourceLanguageTag: String?,
    val targetLanguageTag: String?,
    val keptTarget: String,
    val ignoredTarget: String
) {
    val pairLabel: String
        get() = "${sourceLanguageTag ?: "?"}→${targetLanguageTag ?: "?"}"
}

sealed interface TermEnforcement {
    /** [text] is safe to show. [repaired] marks a deterministic source-term substitution. */
    data class Accepted(val text: String, val repaired: Boolean = false) : TermEnforcement

    /** Required terms are missing and could not be restored without guessing. */
    data class Rejected(val missing: List<TranslationTerm>) : TermEnforcement
}

/**
 * Local terminology memory for names, places and fixed phrases.
 *
 * ML Kit has no per-app glossary API, so this layer cannot force the model to choose a term.
 * It guarantees three honest outcomes instead: a translation that already contains the agreed
 * term is accepted, a name the model left untranslated is replaced deterministically with the
 * agreed term, and a translation that dropped a required term is rejected so the caller keeps
 * the source line and warns the user. It never invents a translation.
 *
 * Entries can be scoped to a language pair. Unscoped entries (older data and the default editor
 * behaviour) still apply to every pair, so existing glossaries keep working.
 */
class TranslationGlossary private constructor(
    val entries: List<TranslationTerm>,
    val conflicts: List<GlossaryConflict> = emptyList()
) {

    fun isEmpty(): Boolean = entries.isEmpty()

    /** Entries that apply to a concrete pair, preserving order. */
    fun forPair(sourceLanguageTag: String?, targetLanguageTag: String?): TranslationGlossary {
        if (entries.isEmpty()) return this
        val scoped = entries.filter { it.matchesPair(sourceLanguageTag, targetLanguageTag) }
        return when {
            scoped.isEmpty() -> EMPTY
            scoped.size == entries.size -> this
            else -> TranslationGlossary(scoped, conflicts)
        }
    }

    fun enforce(sourceText: String, translatedText: String): TermEnforcement {
        if (entries.isEmpty()) return TermEnforcement.Accepted(translatedText)
        val required = entries.filter { it.required && containsTerm(sourceText, it.source) }
        if (required.isEmpty()) return TermEnforcement.Accepted(translatedText)
        var repaired = translatedText
        var changed = false
        required.forEach { entry ->
            if (containsTerm(repaired, entry.target)) return@forEach
            if (containsTerm(repaired, entry.source)) {
                repaired = replaceIgnoreCase(repaired, entry.source, entry.target)
                changed = true
            }
        }
        val missing = required.filterNot { containsTerm(repaired, it.target) }
        return if (missing.isEmpty()) {
            TermEnforcement.Accepted(repaired, repaired = changed)
        } else {
            TermEnforcement.Rejected(missing)
        }
    }

    companion object {
        val EMPTY = TranslationGlossary(emptyList())

        fun of(entries: List<TranslationTerm>): TranslationGlossary {
            val seen = LinkedHashMap<String, TranslationTerm>()
            val conflicts = ArrayList<GlossaryConflict>()
            entries.mapNotNull { it.normalized() }.forEach { entry ->
                val key = entry.source.lowercase(Locale.ROOT) + "|" +
                    entry.sourceLanguageTag.orEmpty() + "|" + entry.targetLanguageTag.orEmpty()
                val existing = seen[key]
                if (existing == null) {
                    if (seen.size < TranslationTerm.MAX_ENTRIES) seen[key] = entry
                } else if (!existing.target.equals(entry.target, ignoreCase = true)) {
                    // Keep the first spelling; surface the collision instead of silently
                    // rewriting a character's name with whichever entry happened to be last.
                    conflicts += GlossaryConflict(
                        source = existing.source,
                        sourceLanguageTag = existing.sourceLanguageTag,
                        targetLanguageTag = existing.targetLanguageTag,
                        keptTarget = existing.target,
                        ignoredTarget = entry.target
                    )
                }
            }
            val clean = seen.values.toList()
            return if (clean.isEmpty()) EMPTY else TranslationGlossary(clean, conflicts)
        }

        private fun containsTerm(text: String, term: String): Boolean =
            findTerm(text, term) != null

        private fun replaceIgnoreCase(text: String, from: String, to: String): String {
            if (from.isEmpty()) return text
            val result = StringBuilder(text.length)
            var cursor = 0
            while (true) {
                val at = findTerm(text.substring(cursor), from)?.plus(cursor)
                    ?: run {
                        result.append(text, cursor, text.length)
                        return result.toString()
                    }
                result.append(text, cursor, at).append(to)
                cursor = at + from.length
            }
        }

        /**
         * Term boundaries exclude letters, digits and ZWNJ so a glossary entry cannot match
         * inside a different word (e.g. «علی» inside «علیه», or "Ali" inside "Alice").
         */
        private fun findTerm(text: String, term: String): Int? {
            if (term.isEmpty()) return null
            val lowerText = text.lowercase(Locale.ROOT)
            val lowerTerm = term.lowercase(Locale.ROOT)
            var at = lowerText.indexOf(lowerTerm)
            while (at >= 0) {
                val before = lowerText.getOrNull(at - 1)
                val after = lowerText.getOrNull(at + lowerTerm.length)
                if ((before == null || !before.isTermCharacter()) &&
                    (after == null || !after.isTermCharacter())
                ) {
                    return at
                }
                at = lowerText.indexOf(lowerTerm, at + 1)
            }
            return null
        }

        private fun Char.isTermCharacter(): Boolean = isLetterOrDigit() || this == '\u200C'
    }
}
