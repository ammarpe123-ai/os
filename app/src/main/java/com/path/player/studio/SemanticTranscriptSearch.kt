package com.path.player.studio

import com.path.player.library.normalizeLibrarySearchText
import kotlin.math.ln
import kotlin.math.sqrt

data class SemanticSearchHit(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val score: Double
)

/**
 * Lexical semantic ranking over transcript cues using TF-IDF cosine similarity.
 *
 * This is deliberately **not** an embedding model. No vector model ships with the app, so
 * the UI labels this "semantic ranking (lexical)". It still outperforms substring search
 * for multi-word topical queries because shared rare terms weigh more than shared common
 * ones.
 */
class SemanticTranscriptIndex(val transcript: VideoTranscript) {
    private val documents: List<List<String>> = transcript.cues.map { tokenize(it.text) }
    private val idf: Map<String, Double> = buildIdf(documents)
    private val vectors: List<Map<String, Double>> = documents.map { tfIdfVector(it) }

    fun search(query: String, limit: Int = 50): List<SemanticSearchHit> {
        require(limit in 1..1_000) { "Search limit is outside the supported range." }
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return emptyList()
        val queryVector = tfIdfVector(queryTokens)
        if (queryVector.isEmpty()) return emptyList()
        return transcript.cues.indices.mapNotNull { index ->
            val score = cosine(queryVector, vectors[index])
            if (score <= MIN_SCORE) return@mapNotNull null
            val cue = transcript.cues[index]
            SemanticSearchHit(index, cue.startMs, cue.endMs, cue.text, score)
        }.sortedWith(
            compareByDescending<SemanticSearchHit> { it.score }.thenBy { it.startMs }
        ).take(limit)
    }

    private fun tfIdfVector(tokens: List<String>): Map<String, Double> {
        if (tokens.isEmpty()) return emptyMap()
        val counts = tokens.groupingBy { it }.eachCount()
        val length = tokens.size.toDouble()
        val raw = counts.mapValues { (token, count) ->
            (count / length) * (idf[token] ?: defaultIdf())
        }
        val norm = sqrt(raw.values.sumOf { it * it })
        if (norm == 0.0) return emptyMap()
        return raw.mapValues { it.value / norm }
    }

    private fun cosine(left: Map<String, Double>, right: Map<String, Double>): Double {
        if (left.isEmpty() || right.isEmpty()) return 0.0
        var dot = 0.0
        left.forEach { (token, weight) ->
            right[token]?.let { dot += weight * it }
        }
        return dot
    }

    private fun defaultIdf(): Double = ln((documents.size + 1.0) / 1.0) + 1.0

    private fun buildIdf(documents: List<List<String>>): Map<String, Double> {
        if (documents.isEmpty()) return emptyMap()
        val documentFrequency = mutableMapOf<String, Int>()
        documents.forEach { tokens ->
            tokens.toSet().forEach { token ->
                documentFrequency[token] = (documentFrequency[token] ?: 0) + 1
            }
        }
        val total = documents.size.toDouble()
        return documentFrequency.mapValues { (_, frequency) ->
            ln((total + 1.0) / (frequency + 1.0)) + 1.0
        }
    }

    private fun tokenize(text: String): List<String> =
        normalizeLibrarySearchText(text)
            .split(' ')
            .map { it.trim() }
            .filter { it.length >= MIN_TOKEN_LENGTH }

    companion object {
        const val MIN_TOKEN_LENGTH = 2
        const val MIN_SCORE = 0.05
    }
}

object SemanticTranscriptSearch {
    fun search(transcript: VideoTranscript, query: String, limit: Int = 50): List<SemanticSearchHit> =
        SemanticTranscriptIndex(transcript).search(query, limit)
}
