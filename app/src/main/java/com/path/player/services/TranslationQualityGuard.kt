package com.path.player.services

import java.io.IOException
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
 * Hard failures that must reach the user instead of a silently substituted source line.
 * Soft readability warnings remain the job of [com.path.player.subtitles.SubtitleQuality].
 */
object TranslationQualityGuard {
    const val MAX_CHARACTERS_PER_SECOND = 80.0
    const val MAX_LINE_CHARACTERS = 120
    const val MAX_LINES = 4
    private val PERSIAN_LETTER = Regex("[\\u0600-\\u06FF]")

    fun issues(cues: List<TranslatedCue>, targetLanguageTag: String): List<String> {
        val issues = ArrayList<String>()
        val persian = targetLanguageTag.substringBefore('-').lowercase() == "fa"
        cues.forEachIndexed { index, cue ->
            val text = cue.text.trim()
            if (text.isEmpty()) {
                issues += "دیالوگ ${index + 1}: ترجمه خالی است."
                return@forEachIndexed
            }
            if (persian && !PERSIAN_LETTER.containsMatchIn(text)) {
                issues += "دیالوگ ${index + 1}: خروجی ترجمه حروف فارسی ندارد."
            }
            val durationMs = (cue.endMs - cue.startMs).coerceAtLeast(1L)
            val cps = text.length * 1_000.0 / durationMs
            if (cps > MAX_CHARACTERS_PER_SECOND) {
                issues += "دیالوگ ${index + 1}: سرعت خواندن ترجمه بیش از حد مجاز است."
            }
            val lines = text.lines()
            if (lines.size > MAX_LINES || lines.any { it.length > MAX_LINE_CHARACTERS }) {
                issues += "دیالوگ ${index + 1}: چیدمان ترجمه برای نمایش خوانا نیست."
            }
        }
        return issues
    }

    fun requireValid(cues: List<TranslatedCue>, targetLanguageTag: String) {
        val issues = issues(cues, targetLanguageTag)
        if (issues.isNotEmpty()) throw IOException(issues.first())
    }
}
