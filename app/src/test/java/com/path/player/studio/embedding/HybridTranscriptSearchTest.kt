package com.path.player.studio.embedding

import com.path.player.studio.SemanticTranscriptIndex
import com.path.player.studio.TranscriptCue
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridTranscriptSearchTest {

    private val transcript = VideoTranscript(
        mediaUri = "content://test/video",
        languageTag = "en",
        cues = listOf(
            TranscriptCue(0L, 2_000L, "sunlight energy"),
            TranscriptCue(3_000L, 5_000L, "chlorophyll green"),
            TranscriptCue(6_000L, 8_000L, "oxygen product")
        ),
        source = TranscriptSource.IMPORTED,
        updatedAtMs = 1_700_000_000_000L
    )

    private val semanticIndex = EmbeddingIndex.build(
        modelId = "test-model",
        dimensions = 2,
        raw = listOf(
            EmbeddingEntry(0, 0L, 2_000L, "sunlight energy", floatArrayOf(1f, 0f)),
            EmbeddingEntry(1, 3_000L, 5_000L, "chlorophyll green", floatArrayOf(0f, 1f)),
            EmbeddingEntry(2, 6_000L, 8_000L, "oxygen product", floatArrayOf(0.7f, 0.7f))
        )
    )

    @Test
    fun `without a semantic index every hit is lexical`() {
        val search = HybridTranscriptSearch(SemanticTranscriptIndex(transcript), semantic = null)
        assertFalse(search.isSemantic)
        val hits = search.search("sunlight", queryVector = null)
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.all { it.matchedBy == MatchKind.LEXICAL })
    }

    @Test
    fun `vector index surfaces a paraphrase with no shared terms`() {
        val search = HybridTranscriptSearch(SemanticTranscriptIndex(transcript), semanticIndex)
        assertTrue(search.isSemantic)
        val hits = search.search("zzz no terms", queryVector = floatArrayOf(0f, 1f))
        assertTrue(hits.isNotEmpty())
        assertEquals(1, hits.first().cueIndex)
        assertEquals(MatchKind.SEMANTIC, hits.first().matchedBy)
    }

    @Test
    fun `overlapping lexical and semantic matches are labelled both`() {
        val search = HybridTranscriptSearch(SemanticTranscriptIndex(transcript), semanticIndex)
        val hits = search.search("sunlight", queryVector = floatArrayOf(1f, 0f))
        val top = hits.first()
        assertEquals(0, top.cueIndex)
        assertEquals(MatchKind.BOTH, top.matchedBy)
        assertTrue(top.lexicalScore > 0.0)
        assertTrue(top.semanticScore > 0.0)
    }
}
