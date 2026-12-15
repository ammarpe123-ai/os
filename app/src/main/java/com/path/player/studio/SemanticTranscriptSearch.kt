package com.path.player.studio

import com.path.player.library.normalizeLibrarySearchText
import kotlin.math.ln

data class SemanticSearchHit(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val score: Double
)

/**
 * Lexical transcript ranking: Okapi BM25 over cue terms plus a bounded character-level
 * tolerance for Persian spelling variants. It is deliberately **not** an embedding model; no
 * vector model ships with the app, so the UI labels this "lexical ranking". BM25 rewards rare
 * query terms and normalizes for cue length, and the fuzzy pass only accepts a one-edit or
 * shared-prefix variant of a query term of at least four characters.
 */
class SemanticTranscriptIndex(val transcript: VideoTranscript) {
    private val documents: List<List<String>> = transcript.cues.map { tokenize(it.text) }
    private val documentTokens: List<Set<String>> = documents.map { it.toSet() }
    private val documentFrequency: Map<String, Int> = buildDocumentFrequency(documents)
    private val averageLength: Double =
        if (documents.isEmpty()) 0.0 else documents.sumOf { it.size }.toDouble() / documents.size

    fun search(query: String, limit: Int = 50): List<SemanticSearchHit> {
        require(limit in 1..1_000) { "Search limit is outside the supported range." }
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return emptyList()
        val raw = transcript.cues.indices.mapNotNull { index ->
            val score = score(queryTokens, index)
            if (score <= 0.0) return@mapNotNull null
            val cue = transcript.cues[index]
            SemanticSearchHit(index, cue.startMs, cue.endMs, cue.text, score)
        }
        if (raw.isEmpty()) return emptyList()
        val maximum = raw.maxOf { it.score }.coerceAtLeast(1e-9)
        return raw
            .map { it.copy(score = (it.score / maximum).coerceIn(0.0, 1.0)) }
            .filter { it.score >= MIN_SCORE }
            .sortedWith(compareByDescending<SemanticSearchHit> { it.score }.thenBy { it.startMs })
            .take(limit)
    }

    private fun score(queryTokens: List<String>, documentIndex: Int): Double {
        val tokens = documents[documentIndex]
        if (tokens.isEmpty()) return 0.0
        val length = tokens.size.toDouble()
        val counts = tokens.groupingBy { it }.eachCount()
        var total = 0.0
        queryTokens.forEach { queryToken ->
            val frequency = counts[queryToken] ?: 0
            if (frequency > 0) {
                total += bm25(idf(queryToken), frequency, length)
            } else {
                val variant = documentTokens[documentIndex].firstOrNull { candidate ->
                    isToleratedVariant(queryToken, candidate)
                }
                if (variant != null) {
                    total += FUZZY_WEIGHT * bm25(idf(variant), counts[variant] ?: 1, length)
                }
            }
        }
        return total
    }

    private fun bm25(idf: Double, frequency: Int, documentLength: Double): Double {
        val tf = frequency.toDouble()
        val denominator = tf + K1 * (1.0 - B + B * documentLength / averageLength.coerceAtLeast(1.0))
        return idf * (tf * (K1 + 1.0)) / denominator.coerceAtLeast(1e-9)
    }

    private fun idf(token: String): Double {
        val frequency = documentFrequency[token] ?: 0
        val total = documents.size.toDouble()
        return ln(1.0 + (total - frequency + 0.5) / (frequency + 0.5))
    }

    private fun buildDocumentFrequency(documents: List<List<String>>): Map<String, Int> {
        val frequency = HashMap<String, Int>()
        documents.forEach { tokens ->
            tokens.toSet().forEach { token -> frequency[token] = (frequency[token] ?: 0) + 1 }
        }
        return frequency
    }

    private fun isToleratedVariant(query: String, candidate: String): Boolean {
        if (query.length < MIN_FUZZY_LENGTH || candidate.length < MIN_FUZZY_LENGTH) return false
        if (query == candidate) return true
        if (query.startsWith(candidate) || candidate.startsWith(query)) return true
        if (kotlin.math.abs(query.length - candidate.length) > 1) return false
        return editDistanceAtMostOne(query, candidate)
    }

    private fun editDistanceAtMostOne(left: String, right: String): Boolean {
        var i = 0
        var j = 0
        var edits = 0
        while (i < left.length && j < right.length) {
            if (left[i] == right[j]) {
                i++
                j++
                continue
            }
            edits++
            if (edits > 1) return false
            when {
                left.length > right.length -> i++
                right.length > left.length -> j++
                else -> {
                    i++
                    j++
                }
            }
        }
        return edits + (left.length - i) + (right.length - j) <= 1
    }

    private fun tokenize(text: String): List<String> =
        normalizeLibrarySearchText(text)
            .split(' ')
            .map { it.trim() }
            .filter { it.length >= MIN_TOKEN_LENGTH }

    companion object {
        const val MIN_TOKEN_LENGTH = 2
        const val MIN_SCORE = 0.05
        private const val MIN_FUZZY_LENGTH = 4
        private const val FUZZY_WEIGHT = 0.6
        private const val K1 = 1.2
        private const val B = 0.75
    }
}

object SemanticTranscriptSearch {
    fun search(transcript: VideoTranscript, query: String, limit: Int = 50): List<SemanticSearchHit> =
        SemanticTranscriptIndex(transcript).search(query, limit)
}
