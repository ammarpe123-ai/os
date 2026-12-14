package com.path.player.studio.asr

import java.util.Locale

/** Deterministic, meaning-preserving transformations applied to Persian ASR output. */
enum class PersianNormalizationChange {
    CHARACTER_FORMS,
    DIACRITICS,
    TATWEEL,
    DIGITS,
    ZERO_WIDTH,
    SPACING,
    PUNCTUATION
}

data class PersianNormalizationResult(
    val raw: String,
    val normalized: String,
    val changes: Set<PersianNormalizationChange>
) {
    val changed: Boolean get() = raw != normalized
}

/** Dominant writing system of a text sample. */
enum class TextScript { PERSIAN_ARABIC, LATIN, MIXED, NEUTRAL }

object ScriptDetector {
    private const val DOMINANT_THRESHOLD = 0.8
    private const val MINORITY_THRESHOLD = 0.2

    fun classify(text: String): TextScript {
        var arabic = 0
        var latin = 0
        for (character in text) {
            if (!character.isLetter()) continue
            val code = character.code
            when {
                code in 0x0600..0x06FF ||
                    code in 0x0750..0x077F ||
                    code in 0xFB50..0xFDFF ||
                    code in 0xFE70..0xFEFF -> arabic++
                code in 0x0041..0x005A ||
                    code in 0x0061..0x007A ||
                    code in 0x00C0..0x024F -> latin++
            }
        }
        val total = arabic + latin
        if (total == 0) return TextScript.NEUTRAL
        val arabicShare = arabic.toDouble() / total
        val latinShare = latin.toDouble() / total
        return when {
            arabicShare >= DOMINANT_THRESHOLD -> TextScript.PERSIAN_ARABIC
            latinShare >= DOMINANT_THRESHOLD -> TextScript.LATIN
            arabicShare >= MINORITY_THRESHOLD && latinShare >= MINORITY_THRESHOLD -> TextScript.MIXED
            arabic > latin -> TextScript.PERSIAN_ARABIC
            else -> TextScript.LATIN
        }
    }
}

/**
 * Canonicalizes Persian/Arabic letter forms and spacing in recognised text.
 *
 * The goal is consistency, not correction: letters are mapped to their Persian
 * equivalents, optional diacritics and tatweel are dropped, digits are unified,
 * and whitespace around punctuation is tidied. Words are never added, removed
 * or reordered, and the raw transcript is kept separately by the caller so the
 * normalization is always reversible and auditable.
 */
object PersianTextNormalizer {
    private val CHARACTER_FORMS = mapOf(
        '\u064A' to '\u06CC', // ARABIC YEH -> PERSIAN YEH
        '\u0649' to '\u06CC', // ARABIC ALEF MAKSURA -> PERSIAN YEH
        '\u0643' to '\u06A9', // ARABIC KAF -> PERSIAN KEHEH
        '\u0629' to '\u0647', // TEH MARBUTA -> HEH
        '\u06C0' to '\u0647', // HEH WITH YEH ABOVE -> HEH
        '\u0623' to '\u0627', // ALEF WITH HAMZA ABOVE -> ALEF
        '\u0625' to '\u0627'  // ALEF WITH HAMZA BELOW -> ALEF
    )

    private val REMOVED_CHARACTERS = setOf(
        '\u0640', // TATWEEL
        '\u200B', // ZERO WIDTH SPACE
        '\u200D', // ZERO WIDTH JOINER
        '\u200E', // LEFT-TO-RIGHT MARK
        '\u200F', // RIGHT-TO-LEFT MARK
        '\u061C', // ARABIC LETTER MARK
        '\uFEFF'  // ZERO WIDTH NO-BREAK SPACE
    )

    private val DIACRITICS = ('\u064B'..'\u0652').toSet() + '\u0670'

    private val SPACE_BEFORE_PUNCTUATION = setOf('،', '؛', '؟', '!', '.', ',', ':', ';', '»', ')', ']', '}')
    private val SPACE_AFTER_PUNCTUATION = setOf('«', '(', '[', '{')
    private val SENTENCE_PUNCTUATION = setOf('،', '؛', '؟', '!', '?', '،')

    private val WHITESPACE = Regex("[\\s\\u00A0\\u2007\\u202F]+")
    private val REPEATED_SENTENCE_PUNCTUATION = Regex("([،؛؟!?])\\1+")
    private val SPACES_AROUND_ZWNJ = Regex("\\s*\\u200C\\s*")
    private val REPEATED_ZWNJ = Regex("\\u200C{2,}")

    fun isPersianLanguage(languageTag: String?): Boolean {
        val normalized = languageTag?.trim()?.lowercase(Locale.ROOT)?.replace('_', '-')
            ?: return false
        return normalized == "fa" ||
            normalized.startsWith("fa-") ||
            normalized == "persian" ||
            normalized == "fas" ||
            normalized == "per"
    }

    fun normalize(raw: String): PersianNormalizationResult {
        if (raw.isEmpty()) {
            return PersianNormalizationResult(raw, raw, emptySet())
        }
        val changes = linkedSetOf<PersianNormalizationChange>()
        val mapped = StringBuilder(raw.length)
        for (character in raw) {
            when {
                character in DIACRITICS -> changes += PersianNormalizationChange.DIACRITICS
                character == '\u0640' -> changes += PersianNormalizationChange.TATWEEL
                character in REMOVED_CHARACTERS -> changes += PersianNormalizationChange.ZERO_WIDTH
                character in '\u0660'..'\u0669' -> {
                    changes += PersianNormalizationChange.DIGITS
                    mapped.append('\u06F0' + (character - '\u0660'))
                }
                character == '\u066B' -> {
                    changes += PersianNormalizationChange.DIGITS
                    mapped.append('.')
                }
                character == '\u066C' -> {
                    changes += PersianNormalizationChange.DIGITS
                    mapped.append(',')
                }
                else -> {
                    val replacement = CHARACTER_FORMS[character]
                    if (replacement != null) {
                        changes += PersianNormalizationChange.CHARACTER_FORMS
                        mapped.append(replacement)
                    } else {
                        mapped.append(character)
                    }
                }
            }
        }

        if (SPACES_AROUND_ZWNJ.containsMatchIn(mapped) || REPEATED_ZWNJ.containsMatchIn(mapped)) {
            changes += PersianNormalizationChange.ZERO_WIDTH
        }
        val beforeSpacing = mapped.toString()
        var text = WHITESPACE.replace(mapped, " ")
        text = REPEATED_ZWNJ.replace(text, "\u200C")
        text = SPACES_AROUND_ZWNJ.replace(text, "\u200C")
        if (text != beforeSpacing) changes += PersianNormalizationChange.SPACING

        val punctuationNormalized = REPEATED_SENTENCE_PUNCTUATION.replace(text, "$1")
        if (punctuationNormalized != text) {
            changes += PersianNormalizationChange.PUNCTUATION
            text = punctuationNormalized
        }

        val tidy = StringBuilder(text.length)
        for (index in text.indices) {
            val character = text[index]
            val previous = tidy.lastOrNull()
            if (character == ' ' && previous != null && previous in SPACE_AFTER_PUNCTUATION) continue
            if (character in SPACE_BEFORE_PUNCTUATION && previous == ' ') {
                tidy.setLength(tidy.length - 1)
            }
            if (previous != null &&
                previous in SENTENCE_PUNCTUATION &&
                character != ' ' &&
                character !in SPACE_BEFORE_PUNCTUATION
            ) {
                tidy.append(' ')
            }
            tidy.append(character)
        }
        text = tidy.toString().trim()
        if (text != punctuationNormalized) changes += PersianNormalizationChange.SPACING

        return PersianNormalizationResult(raw, text, changes)
    }

    /**
     * Normalizes each word's text while preserving its exact timing and any
     * confidence value. A word that would normalize to blank keeps its raw form
     * so no token is silently lost.
     */
    fun normalizeWords(words: List<AsrWord>): List<AsrWord> = words.map { word ->
        val result = normalize(word.text)
        if (result.normalized.isBlank()) word else word.copy(text = result.normalized)
    }
}
