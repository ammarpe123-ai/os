package com.path.player.ui.os6

import com.path.player.core.model.MediaIdentity
import com.path.player.feature.player.DialogueSearch
import java.util.Arrays

/**
 * One cue inside a transcript snapshot. [cueIndex] is the cue's position in the exact
 * [com.path.player.studio.VideoTranscript] it came from, so a hit can always be traced back to a
 * real cue instead of a reconstructed label.
 */
data class CueDocument(
    val mediaUri: String,
    val mediaTitle: String?,
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val playable: Boolean
) {
    init {
        require(mediaUri.isNotBlank()) { "Cue document needs a media URI." }
        require(cueIndex >= 0) { "Cue index must not be negative." }
        require(startMs >= 0L) { "Cue start must not be negative." }
        require(endMs > startMs) { "Cue end must follow its start." }
    }

    /** Stable reference to this cue: normalized media identity plus transcript position. */
    val cueId: String get() = cueIdOf(mediaUri, cueIndex)

    companion object {
        fun cueIdOf(mediaUri: String, cueIndex: Int): String =
            "${MediaIdentity.normalize(mediaUri)}#$cueIndex"
    }
}

/** One full-text cue hit with its legacy lexical score. */
data class CueMatch(val document: CueDocument, val score: Int)

/**
 * Immutable full-text index over folded cue text.
 *
 * The folding is [DialogueSearch.fold] (Persian/Arabic letter and digit folding, ZWNJ removal,
 * Latin lower-casing, whitespace removed), the same normalizer the player's dialogue search and the
 * library index already use. Matching semantics are unchanged from the previous linear scan: every
 * distinct query token must appear as a substring of the folded cue, the score is
 * `matched tokens × 10 + phrase bonus + playable bonus`, and ties break on cue start then media URI.
 *
 * The only addition is a candidate filter: character 3-gram postings prune the scan, and every
 * candidate is then verified with the exact legacy predicate, so results and ranking are identical
 * to the linear scan (covered by a parity test). A query made only of shorter tokens falls back to
 * scanning the snapshot. This is still lexical; it is not an embedding index and makes no semantic
 * claim.
 *
 * Lifecycle: an instance is a snapshot of the cue list it was built from. Rebuild it when the
 * transcript map changes and reuse it for every keystroke.
 */
class CueFullTextIndex private constructor(
    private val documents: List<CueDocument>,
    private val foldedTexts: List<String>,
    private val postings: Map<String, IntArray>
) {

    val size: Int get() = documents.size

    /** Answers one query. [limit] bounds the ranked result, never the verification work. */
    fun search(query: String, limit: Int = Int.MAX_VALUE): List<CueMatch> {
        if (limit <= 0 || documents.isEmpty()) return emptyList()
        val foldedQuery = DialogueSearch.fold(query)
        val queryTokens = tokenize(foldedQuery)
        if (queryTokens.isEmpty()) return emptyList()

        val candidates = candidatesFor(queryTokens)
        if (candidates.isEmpty()) return emptyList()

        val ranked = ArrayList<CueMatch>(candidates.size)
        candidates.forEach { index ->
            val folded = foldedTexts[index]
            if (!matchesAllTokens(queryTokens, folded)) return@forEach
            val matched = queryTokens.count { folded.contains(it) }
            val phraseBonus = if (folded.contains(foldedQuery)) 30 else 0
            val document = documents[index]
            val score = matched * 10 + phraseBonus + if (document.playable) 5 else 0
            ranked.add(CueMatch(document, score))
        }
        if (ranked.isEmpty()) return emptyList()

        // Stable sort keeps snapshot order for equal keys, exactly like the legacy scan.
        return ranked.asSequence()
            .sortedWith(
                compareByDescending<CueMatch> { it.score }
                    .thenBy { it.document.startMs }
                    .thenBy { it.document.mediaUri }
            )
            .take(limit)
            .toList()
    }

    /** Ascending snapshot indices that could match, narrowed by 3-gram postings. */
    private fun candidatesFor(tokens: List<String>): IntArray {
        val filters = ArrayList<IntArray>(tokens.size * GRAM_SIZE)
        tokens.forEach { token ->
            if (token.length < GRAM_SIZE) return@forEach
            token.windowed(GRAM_SIZE).take(MAX_FILTER_GRAMS).forEach { gram ->
                val posting = postings[gram]
                // A missing gram means no document can contain this token: the result is empty.
                if (posting == null) return IntArray(0)
                filters.add(posting)
            }
        }
        if (filters.isEmpty()) return IntArray(documents.size) { it }
        filters.sortBy { it.size }
        val smallest = filters.first()
        val candidates = ArrayList<Int>(smallest.size)
        smallest.forEach { index ->
            if (filters.all { posting -> Arrays.binarySearch(posting, index) >= 0 }) {
                candidates.add(index)
            }
        }
        return candidates.toIntArray()
    }

    companion object {
        const val GRAM_SIZE = 3
        private const val MAX_FILTER_GRAMS = 8

        fun build(documents: List<CueDocument>): CueFullTextIndex {
            val folded = ArrayList<String>(documents.size)
            val mutablePostings = HashMap<String, MutableList<Int>>()
            documents.forEachIndexed { index, document ->
                val text = DialogueSearch.fold(document.text)
                folded.add(text)
                if (text.length < GRAM_SIZE) return@forEachIndexed
                val seen = HashSet<String>()
                var cursor = 0
                while (cursor + GRAM_SIZE <= text.length) {
                    val gram = text.substring(cursor, cursor + GRAM_SIZE)
                    if (seen.add(gram)) mutablePostings.getOrPut(gram) { ArrayList() }.add(index)
                    cursor++
                }
            }
            val postings = HashMap<String, IntArray>(mutablePostings.size)
            mutablePostings.forEach { (gram, indices) -> postings[gram] = indices.toIntArray() }
            return CueFullTextIndex(documents, folded, postings)
        }

        internal fun tokenize(value: String): List<String> =
            value.split(' ', '\t', '\n', '\u200c').filter { it.isNotBlank() }.distinct()

        internal fun matchesAllTokens(tokens: List<String>, haystack: String): Boolean =
            tokens.isNotEmpty() && tokens.all { haystack.contains(it) }
    }
}
