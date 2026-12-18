package com.path.player.services

/**
 * Splits an over-long subtitle line on sentence and word boundaries while preserving order.
 *
 * ML Kit rejects an input that is too long. Dropping the whole request because one cue is long
 * loses every valid cue around it, so the provider translates the chunks and joins them back.
 */
object TranslationChunker {

    fun chunks(text: String, maxCharacters: Int): List<String> {
        require(maxCharacters > 0) { "maxCharacters must be positive." }
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= maxCharacters) return listOf(trimmed)

        val sentences = SENTENCE_BOUNDARY.split(trimmed).filter { it.isNotBlank() }
        val result = ArrayList<String>()
        val current = StringBuilder()
        fun flush() {
            if (current.isNotEmpty()) {
                result += current.toString()
                current.setLength(0)
            }
        }
        sentences.forEach { sentence ->
            if (sentence.length <= maxCharacters) {
                if (current.isEmpty()) {
                    current.append(sentence)
                } else if (current.length + 1 + sentence.length <= maxCharacters) {
                    current.append(' ').append(sentence)
                } else {
                    flush()
                    current.append(sentence)
                }
                return@forEach
            }
            flush()
            val words = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
            words.forEach { word ->
                if (word.length > maxCharacters) {
                    flush()
                    var offset = 0
                    while (offset < word.length) {
                        val end = (offset + maxCharacters).coerceAtMost(word.length)
                        result += word.substring(offset, end)
                        offset = end
                    }
                } else if (current.isEmpty()) {
                    current.append(word)
                } else if (current.length + 1 + word.length <= maxCharacters) {
                    current.append(' ').append(word)
                } else {
                    flush()
                    current.append(word)
                }
            }
        }
        flush()
        return result
    }

    private val SENTENCE_BOUNDARY = Regex("(?<=[.!?؟。…;؛:])\\s+")
}
