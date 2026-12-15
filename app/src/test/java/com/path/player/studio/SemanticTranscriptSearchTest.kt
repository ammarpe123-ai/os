package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticTranscriptSearchTest {

    private fun transcript(vararg texts: String): VideoTranscript {
        val cues = texts.mapIndexed { index, text ->
            TranscriptCue(
                startMs = index * 2_000L,
                endMs = index * 2_000L + 1_800L,
                text = text
            )
        }
        return VideoTranscript(
            mediaUri = "content://test/video",
            languageTag = "fa",
            cues = cues,
            source = TranscriptSource.IMPORTED,
            updatedAtMs = 1_700_000_000_000L
        )
    }

    @Test
    fun `ranks the cue that contains the query terms`() {
        val index = SemanticTranscriptIndex(
            transcript(
                "امروز هوا بسیار خوب است",
                "ستاره‌های آسمان شب می‌درخشند",
                "این فیلم دربارهٔ کهکشان و ستاره است"
            )
        )
        val hits = index.search("ستاره کهکشان")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.first().text.contains("کهکشان"))
    }

    @Test
    fun `rare terms outweigh common ones`() {
        val index = SemanticTranscriptIndex(
            transcript(
                "موسیقی متن فیلم",
                "موسیقی و صدا",
                "موسیقی الکترونیک"
            )
        )
        val hits = index.search("الکترونیک")
        assertEquals(1, hits.size)
        assertEquals(2, hits.first().cueIndex)
    }

    @Test
    fun `blank or short queries return nothing`() {
        val index = SemanticTranscriptIndex(transcript("یک دیالوگ کوتاه"))
        assertTrue(index.search("").isEmpty())
        assertTrue(index.search("   ").isEmpty())
        assertTrue(index.search("ا").isEmpty())
    }

    @Test
    fun `no shared terms means no hits`() {
        val index = SemanticTranscriptIndex(transcript("سلام دنیا"))
        assertTrue(index.search("کامپیوتر").isEmpty())
    }

    @Test
    fun `limit is respected and ordering is stable`() {
        val index = SemanticTranscriptIndex(
            transcript("ستاره یک", "ستاره دو", "ستاره سه", "ستاره چهار")
        )
        val hits = index.search("ستاره", limit = 2)
        assertEquals(2, hits.size)
        assertEquals(hits, index.search("ستاره", limit = 2))
    }

    @Test
    fun `arabic letter forms match persian text`() {
        val index = SemanticTranscriptIndex(transcript("كتاب بزرگي روي ميز است"))
        val hits = index.search("کتاب")
        assertEquals(1, hits.size)
    }

    @Test
    fun `one character typo still matches a cue`() {
        val index = SemanticTranscriptIndex(transcript("موسیقی الکترونیک و صدا"))
        val hits = index.search("موسیغی")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.first().text.contains("موسیقی"))
    }

    @Test
    fun `shared prefix matches a longer word`() {
        val index = SemanticTranscriptIndex(transcript("کهکشان‌های دور دست"))
        assertTrue(index.search("کهکشان").isNotEmpty())
    }

    @Test
    fun `unrelated query does not fuzzy match`() {
        val index = SemanticTranscriptIndex(transcript("سلام دنیا"))
        assertTrue(index.search("کامپیوتر").isEmpty())
    }
}
