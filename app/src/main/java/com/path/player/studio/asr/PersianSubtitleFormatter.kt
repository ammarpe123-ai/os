package com.path.player.studio.asr

/** Presentation style for Persian subtitles. It changes punctuation/spacing, never wording. */
enum class PersianSubtitleStyle { FORMAL, COLLOQUIAL }

enum class PersianFormatChange { NORMALIZATION, ZWNJ, PUNCTUATION }

data class PersianFormatResult(
    val text: String,
    val changes: Set<PersianFormatChange>
)

/**
 * Orthographic cleanup for Persian subtitle text.
 *
 * It applies the meaning-preserving [PersianTextNormalizer] first, then conservative
 * zero-width-non-joiner rules for the verbal prefix «می/نمی» and the plural suffix «ها»
 * only when the two parts are already separated by a space. It never rewrites words,
 * never adds or removes content, and never converts Latin text that is not dominantly
 * Persian. [PersianSubtitleStyle.FORMAL] also converts Latin sentence punctuation to
 * Persian forms; [PersianSubtitleStyle.COLLOQUIAL] keeps the translator's punctuation.
 * Wording register is a translator capability, and the bundled ML Kit model does not
 * expose one, so no style claims are made about vocabulary.
 */
object PersianSubtitleFormatter {
    private val PERSIAN_LETTER = "\\u0600-\\u06FF"
    private val MI_PREFIX = Regex("(^|[\\s(«\"'])(ن?می)\\s+(?=[$PERSIAN_LETTER])")
    private val PLURAL_SUFFIX = Regex("([$PERSIAN_LETTER])\\s+(ها|های|هایی)(?=\\s|$|[،؛؟!.,:;»)\\]}])")
    private val ELLIPSIS = Regex("\\.{3,}")

    fun format(
        raw: String,
        style: PersianSubtitleStyle = PersianSubtitleStyle.FORMAL
    ): PersianFormatResult {
        if (raw.isBlank()) return PersianFormatResult(raw, emptySet())
        val changes = linkedSetOf<PersianFormatChange>()
        val normalized = PersianTextNormalizer.normalize(raw)
        if (normalized.changed) changes += PersianFormatChange.NORMALIZATION
        var text = normalized.normalized

        val withZwnj = attachZwnj(text)
        if (withZwnj != text) {
            changes += PersianFormatChange.ZWNJ
            text = withZwnj
        }

        if (style == PersianSubtitleStyle.FORMAL && containsPersianLetter(text)) {
            val punctuated = convertPersianPunctuation(ELLIPSIS.replace(text, "…"))
            if (punctuated != text) {
                changes += PersianFormatChange.PUNCTUATION
                text = PersianTextNormalizer.normalize(punctuated).normalized
            }
        }
        return PersianFormatResult(text.trim(), changes)
    }

    private fun containsPersianLetter(text: String): Boolean =
        text.any { it.isLetter() && it.code in 0x0600..0x06FF }

    /**
     * Converts Latin comma/semicolon/question mark only where Persian text is involved.
     * A fully Latin token such as "Microsoft," keeps its punctuation, so a brand or a
     * Latin phrase inside a Persian cue is not rewritten.
     */
    private fun convertPersianPunctuation(text: String): String {
        val tokens = Regex("\\S+|\\s+").findAll(text).map { it.value }.toList()
        if (tokens.isEmpty()) return text
        val persianToken = BooleanArray(tokens.size) { index ->
            tokens[index].any { it.isLetter() && it.code in 0x0600..0x06FF }
        }
        fun nearestNonSpace(from: Int, step: Int): Int? {
            var index = from
            while (index in tokens.indices) {
                if (tokens[index].isNotBlank()) return index
                index += step
            }
            return null
        }
        val output = StringBuilder(text.length)
        tokens.forEachIndexed { index, token ->
            if (token.isBlank()) {
                output.append(token)
                return@forEachIndexed
            }
            val punctuationOnly = token.none { it.isLetterOrDigit() }
            val persian = persianToken[index] || (punctuationOnly &&
                (nearestNonSpace(index - 1, -1)?.let { persianToken[it] } == true ||
                    nearestNonSpace(index + 1, 1)?.let { persianToken[it] } == true))
            if (!persian) {
                output.append(token)
                return@forEachIndexed
            }
            token.forEach { character ->
                output.append(
                    when (character) {
                        ',' -> '،'
                        ';' -> '؛'
                        '?' -> '؟'
                        else -> character
                    }
                )
            }
        }
        return output.toString()
    }


    private fun attachZwnj(text: String): String {
        var result = MI_PREFIX.replace(text) { match ->
            val boundary = match.groupValues[1]
            val prefix = match.groupValues[2]
            "$boundary$prefix\u200C"
        }
        result = PLURAL_SUFFIX.replace(result) { match ->
            "${match.groupValues[1]}\u200C${match.groupValues[2]}"
        }
        return result
    }
}
