package com.path.player.studio.embedding

/**
 * WordPiece tokenizer compatible with BERT-family sentence encoders.
 *
 * It performs basic punctuation-aware tokenization, greedy longest-match sub-word splitting with
 * the `##` continuation prefix, and emits `[CLS] ... [SEP]` with padding and an attention mask.
 * Pure Kotlin, so the exact ids are unit tested without an inference runtime.
 */
class WordPieceTokenizer(
    private val vocabulary: Map<String, Int>,
    val maxLength: Int = DEFAULT_MAX_LENGTH
) {
    init {
        require(maxLength in 8..512) { "maxLength must be between 8 and 512." }
        require(vocabulary.isNotEmpty()) { "Vocabulary must not be empty." }
    }

    data class Encoded(
        val inputIds: LongArray,
        val attentionMask: LongArray,
        val tokenTypeIds: LongArray,
        val tokenCount: Int
    )

    fun encode(text: String): Encoded {
        val ids = ArrayList<Int>(maxLength)
        ids += idOf(CLS, CLS_ID)
        val limit = maxLength - 1
        for (token in basicTokenize(text)) {
            for (piece in wordPiece(token)) {
                if (ids.size >= limit) break
                ids += piece
            }
            if (ids.size >= limit) break
        }
        ids += idOf(SEP, SEP_ID)

        val input = LongArray(maxLength) { PAD_ID.toLong() }
        val mask = LongArray(maxLength)
        ids.forEachIndexed { index, id ->
            if (index < maxLength) {
                input[index] = id.toLong()
                mask[index] = 1L
            }
        }
        return Encoded(input, mask, LongArray(maxLength), ids.size.coerceAtMost(maxLength))
    }

    fun wordPiece(word: String): List<Int> {
        if (word.isEmpty()) return emptyList()
        vocabulary[word]?.let { return listOf(it) }
        val pieces = ArrayList<Int>()
        var start = 0
        while (start < word.length) {
            var end = word.length
            var found = -1
            while (start < end) {
                val candidate = (if (start > 0) "##" else "") + word.substring(start, end)
                val id = vocabulary[candidate]
                if (id != null) {
                    found = id
                    break
                }
                end--
            }
            if (found == -1) return listOf(idOf(UNK, UNK_ID))
            pieces += found
            start = end
        }
        return pieces
    }

    private fun idOf(token: String, fallback: Int): Int = vocabulary[token] ?: fallback

    companion object {
        const val DEFAULT_MAX_LENGTH = 128
        const val CLS = "[CLS]"
        const val SEP = "[SEP]"
        const val UNK = "[UNK]"
        const val PAD = "[PAD]"
        const val CLS_ID = 101
        const val SEP_ID = 102
        const val UNK_ID = 100
        const val PAD_ID = 0

        private val PUNCTUATION: Set<Char> = buildSet {
            for (char in '!'..'/') add(char)
            for (char in ':'..'@') add(char)
            for (char in '['..'`') add(char)
            for (char in '{'..'~') add(char)
            for (char in "،؛؟«»…\u200C") add(char)
        }

        fun basicTokenize(text: String): List<String> {
            val lowered = text.lowercase()
            val builder = StringBuilder(lowered.length + 8)
            lowered.forEach { char ->
                when {
                    char.isWhitespace() -> builder.append(' ')
                    char in PUNCTUATION -> builder.append(' ').append(char).append(' ')
                    else -> builder.append(char)
                }
            }
            return builder.toString().split(' ').filter { it.isNotBlank() }
        }

        /** Builds a vocabulary map where the line number is the token id (BERT vocab.txt layout). */
        fun vocabularyFromLines(lines: List<String>): Map<String, Int> {
            val map = HashMap<String, Int>(lines.size * 2)
            lines.forEachIndexed { index, token ->
                val trimmed = token.trim('\n', '\r', ' ')
                if (trimmed.isNotEmpty() && trimmed !in map) map[trimmed] = index
            }
            return map
        }
    }
}
