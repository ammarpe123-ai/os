package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import java.io.IOException
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Groups consecutive cues that belong to one sentence so ML Kit sees bounded context.
 * A group never crosses sentence-ending punctuation or the character/cue caps.
 */
object BoundedSentenceBatcher {
    private val SENTENCE_ENDINGS = setOf('.', '!', '?', '؟', '。', '…', '؛', ';', ':')

    fun groups(
        texts: List<String>,
        maxCharacters: Int = 600,
        maxCues: Int = 4
    ): List<List<Int>> {
        require(maxCharacters > 0 && maxCues > 0)
        val groups = ArrayList<List<Int>>()
        var current = ArrayList<Int>()
        var characters = 0
        texts.forEachIndexed { index, raw ->
            val text = raw.trim()
            val canJoin = current.isNotEmpty() &&
                current.size < maxCues &&
                characters + 1 + text.length <= maxCharacters &&
                !endsSentence(texts[current.last()])
            if (!canJoin && current.isNotEmpty()) {
                groups += current
                current = ArrayList()
                characters = 0
            }
            current += index
            characters += text.length + if (current.size > 1) 1 else 0
        }
        if (current.isNotEmpty()) groups += current
        return groups
    }

    /**
     * Splits one translated sentence back across its source cues by word count.
     * Returns null when there are fewer words than cues, so the caller can translate
     * each cue separately instead of inventing empty text.
     */
    fun split(translated: String, sourceLengths: List<Int>): List<String>? {
        if (sourceLengths.isEmpty()) return emptyList()
        val words = translated.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size < sourceLengths.size) return null
        val totalCharacters = sourceLengths.sum().coerceAtLeast(1)
        val output = ArrayList<String>(sourceLengths.size)
        var consumed = 0
        var remainingWords = words.size
        var remainingCharacters = totalCharacters
        sourceLengths.forEachIndexed { index, length ->
            val remainingCues = sourceLengths.size - index
            val count = if (remainingCues == 1) {
                remainingWords
            } else {
                val proportional = (length.toDouble() / remainingCharacters * remainingWords).roundToInt()
                proportional.coerceIn(1, remainingWords - (remainingCues - 1))
            }
            output += words.subList(consumed, consumed + count).joinToString(" ")
            consumed += count
            remainingWords -= count
            remainingCharacters -= length
        }
        return output
    }

    private fun endsSentence(text: String): Boolean =
        text.trimEnd().lastOrNull() in SENTENCE_ENDINGS
}

/**
 * Translation output checks.
 *
 * [blockingIssues] are correctness failures that must reach the user instead of a silently
 * substituted source line. [advisoryIssues] are readability problems: they are reported but
 * never abort a job, because one hard-to-read cue must not discard an otherwise valid
 * translation. Soft readability scoring for the whole document stays the job of
 * [com.path.player.subtitles.SubtitleQuality].
 */
object TranslationQualityGuard {
    const val MAX_CHARACTERS_PER_SECOND = 80.0
    const val MAX_LINE_CHARACTERS = 120
    const val MAX_LINES = 4
    const val MAX_CUE_CHARACTERS = 320

    /**
     * A Latin-only cue with no whitespace can legitimately stay untranslated: numbers, URLs,
     * acronyms and single words such as "OK" or "TV". A multi-word Latin phrase is accepted
     * only when every word is an acronym or product label ("NASA TV", "PDF Word").
     */
    const val MAX_ACRONYM_LETTERS = 6

    /** Upper bound on a Latin title-case name that may legitimately stay untranslated. */
    const val MAX_PROPER_NOUN_WORDS = 6

    /**
     * Latin letters must outnumber Persian letters by this factor before a mixed cue counts
     * as "not Persian". Brand names inside a Persian sentence stay valid ("Microsoft ویندوز").
     */
    const val LATIN_DOMINANCE_FACTOR = 4

    /**
     * Identical output for different source cues is only suspicious when it is a whole
     * sentence. Short repeated answers ("Yes." / "Yeah." → «بله.») are legitimate.
     */
    const val MIN_DUPLICATE_TRANSLATION_CHARACTERS = 20

    private val PERSIAN_LETTER = Regex("[\u0600-\u06FF]")
    private val LATIN_LETTER = Regex("[A-Za-z]")
    private val ANY_LETTER = Regex("\\p{L}")
    private val DIGIT_RUN = Regex("[0-9\u06F0-\u06F9\u0660-\u0669]+")
    private val REPLACEMENT_CHARACTER = '\uFFFD'

    /** All problems, blocking first, for diagnostics and tests. */
    fun issues(
        cues: List<TranslatedCue>,
        targetLanguageTag: String,
        sourceCues: List<SubtitleCue>? = null
    ): List<String> = blockingIssues(cues, targetLanguageTag, sourceCues) +
        advisoryIssues(cues, sourceCues)

    /** Correctness failures only; an empty list means the translation may be attached. */
    fun blockingIssues(
        cues: List<TranslatedCue>,
        targetLanguageTag: String,
        sourceCues: List<SubtitleCue>? = null
    ): List<String> {
        val issues = ArrayList<String>()
        if (sourceCues != null && sourceCues.size != cues.size) {
            issues += "تعداد دیالوگ‌های ترجمه با متن اصلی یکی نیست."
        }
        cues.indices.forEach { index ->
            issues += cueIssues(index, cues, targetLanguageTag, sourceCues)
        }
        return issues
    }

    /**
     * Indices whose translation cannot be trusted. Callers keep the valid cues and fall back
     * to the source line only for these, so one bad cue never discards a whole transcript.
     */
    fun failingCueIndices(
        cues: List<TranslatedCue>,
        targetLanguageTag: String,
        sourceCues: List<SubtitleCue>? = null
    ): Set<Int> {
        if (sourceCues != null && sourceCues.size != cues.size) return cues.indices.toSet()
        val failing = LinkedHashSet<Int>()
        cues.indices.forEach { index ->
            if (cueIssues(index, cues, targetLanguageTag, sourceCues).isNotEmpty()) failing += index
        }
        return failing
    }

    private fun cueIssues(
        index: Int,
        cues: List<TranslatedCue>,
        targetLanguageTag: String,
        sourceCues: List<SubtitleCue>?
    ): List<String> {
        val cue = cues[index]
        val text = cue.text.trim()
        val issues = ArrayList<String>(2)
        if (cue.untranslated) {
            issues += "دیالوگ ${index + 1}: ترجمه انجام نشد."
        }
        if (text.isEmpty()) {
            issues += "دیالوگ ${index + 1}: ترجمه خالی است."
            return issues
        }
        if (text.indexOf(REPLACEMENT_CHARACTER) >= 0) {
            issues += "دیالوگ ${index + 1}: ترجمه نویسهٔ خراب دارد."
        }
        val persian = targetLanguageTag.substringBefore('-').lowercase(Locale.ROOT) == "fa"
        if (persian && !isPersianTargetSatisfied(text, sourceCues?.getOrNull(index))) {
            issues += "دیالوگ ${index + 1}: خروجی ترجمه به فارسی نیست."
        }
        val english = targetLanguageTag.substringBefore('-').lowercase(Locale.ROOT) == "en"
        if (english && !isEnglishTargetSatisfied(text, sourceCues?.getOrNull(index))) {
            issues += "دیالوگ ${index + 1}: خروجی ترجمه به انگلیسی نیست."
        }
        val previous = cues.getOrNull(index - 1)
        val previousSource = sourceCues?.getOrNull(index - 1)
        val source = sourceCues?.getOrNull(index)
        if (previous != null && source != null && previousSource != null &&
            text.length >= MIN_DUPLICATE_TRANSLATION_CHARACTERS &&
            previous.text.trim() == text && previousSource.text.trim() != source.text.trim()
        ) {
            issues += "دیالوگ ${index + 1}: ترجمه تکراری برای متن متفاوت است."
        }
        return issues
    }

    /** Readability warnings; never abort a translation on their own. */
    fun advisoryIssues(
        cues: List<TranslatedCue>,
        sourceCues: List<SubtitleCue>? = null
    ): List<String> {
        val issues = ArrayList<String>()
        cues.forEachIndexed { index, cue ->
            val text = cue.text.trim()
            if (text.isEmpty()) return@forEachIndexed
            val durationMs = (cue.endMs - cue.startMs).coerceAtLeast(1L)
            val cps = text.length * 1_000.0 / durationMs
            if (cps > MAX_CHARACTERS_PER_SECOND) {
                issues += "دیالوگ ${index + 1}: سرعت خواندن ترجمه بیش از حد مجاز است."
            }
            val lines = text.lines()
            if (text.length > MAX_CUE_CHARACTERS) {
                // Readability, not correctness: a long but valid translation must not be
                // replaced by the source line. The layout check below still flags it.
                issues += "دیالوگ ${index + 1}: ترجمه بیش از حد بلند است."
            }
            if (lines.size > MAX_LINES || lines.any { it.length > MAX_LINE_CHARACTERS }) {
                issues += "دیالوگ ${index + 1}: چیدمان ترجمه برای نمایش خوانا نیست."
            }
            val source = sourceCues?.getOrNull(index)
            if (source != null && text.any { it.isLetter() }) {
                val sourceNumbers = digitRuns(source.text)
                if (sourceNumbers.isNotEmpty() && digitRuns(text).isEmpty()) {
                    // Advisory, not blocking: a number written as a word is a legitimate
                    // translation, and replacing the line with English would be worse.
                    issues += "دیالوگ ${index + 1}: عدد متن اصلی در ترجمه دیده نمی‌شود."
                }
            }
        }
        return issues
    }

    private fun digitRuns(text: String): List<String> =
        DIGIT_RUN.findAll(text).map { match ->
            match.value.map { character ->
                when (character) {
                    in '\u06F0'..'\u06F9' -> ('0' + (character - '\u06F0'))
                    in '\u0660'..'\u0669' -> ('0' + (character - '\u0660'))
                    else -> character
                }
            }.joinToString("")
        }.toList()


    /**
     * True when [text] is acceptable output for a Persian target. Cues with nothing to
     * translate (digits, punctuation, emoji) and short Latin tokens pass, so a name, a number
     * or an acronym never fails the whole job.
     */
    private fun isPersianTargetSatisfied(text: String, source: SubtitleCue?): Boolean {
        val persianLetters = PERSIAN_LETTER.findAll(text).count()
        if (persianLetters > 0) {
            val latinLetters = LATIN_LETTER.findAll(text).count()
            return latinLetters <= persianLetters * LATIN_DOMINANCE_FACTOR
        }
        val latinLetters = LATIN_LETTER.findAll(text).count()
        if (latinLetters == 0) return true
        // Single tokens (acronyms, URLs, identifiers) are legitimately left untouched.
        if (text.none { it.isWhitespace() }) return true
        if (isAcronymPhrase(text)) return true
        // A title-case name ("New York", "Star Wars") may legitimately stay in Latin script.
        // Only apply this when the source is not Persian, so a Persian sentence echoed in
        // English title case is still rejected.
        if (isProperNounPhrase(text) &&
            (source == null || !PERSIAN_LETTER.containsMatchIn(source.text))
        ) {
            return true
        }
        // A long Latin-only phrase is only suspicious when the source contained letters
        // that should have been translated. Without a source there is nothing to compare.
        return source?.text?.let { !ANY_LETTER.containsMatchIn(it) } ?: false
    }

    private fun isProperNounPhrase(text: String): Boolean {
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size < 2 || tokens.size > MAX_PROPER_NOUN_WORDS) return false
        return tokens.all { token ->
            val firstLetter = token.firstOrNull { it.isLetter() } ?: return@all false
            firstLetter.isUpperCase()
        }
    }

    /**
     * True when [text] is acceptable output for an English target. Text with any Latin letter
     * passes; text with no letters (digits, punctuation) passes. Text that has letters but no
     * Latin letter is an echo in another script, so it fails unless the source had no letters.
     */
    private fun isEnglishTargetSatisfied(text: String, source: SubtitleCue?): Boolean {
        if (LATIN_LETTER.containsMatchIn(text)) return true
        if (text.none { it.isLetter() }) return true
        return source?.text?.let { !ANY_LETTER.containsMatchIn(it) } ?: false
    }

    private fun isAcronymPhrase(text: String): Boolean =
        text.split(Regex("\\s+")).filter { it.isNotEmpty() }.all { token ->
            val letters = token.filter { it.isLetter() }
            letters.isNotEmpty() &&
                letters.length <= MAX_ACRONYM_LETTERS &&
                letters.all { it.isUpperCase() }
        }

    fun requireValid(
        cues: List<TranslatedCue>,
        targetLanguageTag: String,
        sourceCues: List<SubtitleCue>? = null
    ) {
        val issues = blockingIssues(cues, targetLanguageTag, sourceCues)
        if (issues.isNotEmpty()) throw IOException(issues.first())
    }
}
