package com.path.player.studio.embedding

import com.path.player.studio.SemanticTranscriptIndex

enum class MatchKind(val label: String) {
    LEXICAL("واژگانی"),
    SEMANTIC("برداری"),
    BOTH("واژگانی + برداری")
}

data class HybridHit(
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val lexicalScore: Double,
    val semanticScore: Double,
    val combinedScore: Double,
    val matchedBy: MatchKind
)

/**
 * Combines the BM25 lexical index with the vector index when a model is installed.
 *
 * When [semantic] is null the result is purely lexical and every hit is labelled [MatchKind.LEXICAL]
 * — the UI must not claim semantic understanding in that case. When both are present the combined
 * score is a 0.5/0.5 blend of the per-cue normalized scores, so a paraphrase that shares no terms
 * can still surface while exact-term matches stay strong.
 */
class HybridTranscriptSearch(
    private val lexical: SemanticTranscriptIndex?,
    private val semantic: EmbeddingIndex?
) {
    val isSemantic: Boolean get() = semantic != null

    fun search(query: String, queryVector: FloatArray?, limit: Int = 30): List<HybridHit> {
        require(limit in 1..1_000) { "Search limit is outside the supported range." }
        val lexicalHits = lexical?.search(query, limit = 200).orEmpty()
            .associateBy { it.cueIndex }
        val semanticHits = if (semantic != null && queryVector != null) {
            semantic.search(queryVector, limit = 200).associateBy { it.cueIndex }
        } else {
            emptyMap()
        }

        val cueIndices = (lexicalHits.keys + semanticHits.keys).toSet()
        val combined = cueIndices.mapNotNull { cueIndex ->
            val lexicalHit = lexicalHits[cueIndex]
            val semanticHit = semanticHits[cueIndex]
            val lexicalScore = lexicalHit?.score ?: 0.0
            val semanticScore = semanticHit?.score ?: 0.0
            val combinedScore = when {
                lexicalHit != null && semanticHit != null -> 0.5 * lexicalScore + 0.5 * semanticScore
                semanticHit != null -> semanticScore
                else -> lexicalScore
            }
            val startMs = semanticHit?.startMs ?: lexicalHit?.startMs ?: return@mapNotNull null
            val endMs = semanticHit?.endMs ?: lexicalHit?.endMs ?: return@mapNotNull null
            val text = semanticHit?.text ?: lexicalHit?.text ?: return@mapNotNull null
            HybridHit(
                cueIndex = cueIndex,
                startMs = startMs,
                endMs = endMs,
                text = text,
                lexicalScore = lexicalScore,
                semanticScore = semanticScore,
                combinedScore = combinedScore,
                matchedBy = when {
                    lexicalHit != null && semanticHit != null -> MatchKind.BOTH
                    semanticHit != null -> MatchKind.SEMANTIC
                    else -> MatchKind.LEXICAL
                }
            )
        }
        return combined
            .filter { it.combinedScore > 0.0 }
            .sortedWith(compareByDescending<HybridHit> { it.combinedScore }.thenBy { it.startMs })
            .take(limit)
    }
}
