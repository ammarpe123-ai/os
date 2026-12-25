package com.path.player.ui.os6

import com.path.player.feature.player.DialogueSearch
import com.path.player.library.LibraryVideo
import com.path.player.studio.TranscriptCue
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The full-text cue index must preserve the legacy lexical semantics exactly, add Persian/Arabic
 * folding recall, and report real cue positions. This is a JVM test; Phase 4 was authored under the
 * user's decision to defer test execution until the whole OS 6.0 build is assembled.
 */
class CueFullTextIndexTest {

    private fun document(
        text: String,
        cueIndex: Int = 0,
        uri: String = "content://movie",
        startMs: Long = 1_000L,
        playable: Boolean = true
    ) = CueDocument(
        mediaUri = uri,
        mediaTitle = "فیلم",
        cueIndex = cueIndex,
        startMs = startMs,
        endMs = startMs + 1_500L,
        text = text,
        playable = playable
    )

    private fun video(uri: String, name: String = "فیلم") = LibraryVideo(
        uri = uri,
        displayName = name,
        sizeBytes = 2L * 1024 * 1024,
        lastModified = 1_000L,
        relativePath = null
    )

    private fun transcript(uri: String, vararg lines: Pair<Long, String>) = VideoTranscript(
        mediaUri = uri,
        languageTag = "fa",
        cues = lines.map { (start, text) ->
            TranscriptCue(startMs = start, endMs = start + 1_500, text = text)
        },
        source = TranscriptSource.LOCAL_ASR,
        updatedAtMs = 5_000L
    )

    /** Reference implementation of the pre-Phase-4 linear scan. */
    private fun legacyScan(documents: List<CueDocument>, query: String, limit: Int): List<CueMatch> {
        val foldedQuery = DialogueSearch.fold(query)
        val tokens = foldedQuery.split(' ', '\t', '\n', '\u200c')
            .filter { it.isNotBlank() }
            .distinct()
        if (tokens.isEmpty()) return emptyList()
        return documents.mapIndexedNotNull { index, doc ->
            val folded = DialogueSearch.fold(doc.text)
            if (!tokens.all { folded.contains(it) }) return@mapIndexedNotNull null
            val matched = tokens.count { folded.contains(it) }
            val phraseBonus = if (folded.contains(foldedQuery)) 30 else 0
            CueMatch(doc, matched * 10 + phraseBonus + if (doc.playable) 5 else 0)
        }
            .sortedWith(
                compareByDescending<CueMatch> { it.score }
                    .thenBy { it.document.startMs }
                    .thenBy { it.document.mediaUri }
            )
            .take(limit)
    }

    private val corpus = listOf(
        document("سلام دنیا", 0, startMs = 500L),
        document("کتاب‌های قدیمی روی میز است", 1, startMs = 3_000L),
        document("HELLO world", 2, startMs = 4_000L),
        document("قیمت ۱۲۳ تومان", 3, startMs = 5_000L),
        document("موسیقی آرام", 4, uri = "content://second", startMs = 500L)
    )

    @Test
    fun `arabic yeh and kaf fold to persian letters`() {
        val index = CueFullTextIndex.build(listOf(document("كتاب علي")))
        // Arabic kaf/yeh query must find the Persian-form cue and the reverse.
        assertEquals(1, index.search("کتاب علی").size)
        assertEquals(1, index.search("كتاب علي").size)
    }

    @Test
    fun `persian and arabic-indic digits fold to ascii`() {
        val index = CueFullTextIndex.build(listOf(document("قیمت ۱۲۳ تومان")))
        assertEquals(1, index.search("123").size)
        assertEquals(1, index.search("١٢٣").size)
        assertEquals("قیمت ۱۲۳ تومان", index.search("123").single().document.text)
    }

    @Test
    fun `zwnj and latin case are ignored`() {
        val index = CueFullTextIndex.build(listOf(document("کتاب‌های قدیمی"), document("HELLO world")))
        assertEquals(1, index.search("کتابهای").size)
        assertEquals(1, index.search("hello").size)
        assertEquals(1, index.search("HeLLo WoRlD").size)
    }

    @Test
    fun `hits carry real cue index and timing`() {
        val index = CueFullTextIndex.build(corpus)
        val hit = index.search("دنیا").single()
        assertEquals(0, hit.document.cueIndex)
        assertEquals(500L, hit.document.startMs)
        assertEquals(2_000L, hit.document.endMs)
        assertEquals(CueDocument.cueIdOf("content://movie", 0), hit.document.cueId)
    }

    @Test
    fun `results and ranking match the legacy linear scan`() {
        val index = CueFullTextIndex.build(corpus)
        listOf("سلام", "دنیا", "کتاب", "hello wor", "قیمت 123", "میز است", "zzz").forEach { query ->
            assertEquals("mismatch for $query", legacyScan(corpus, query, 40), index.search(query, 40))
        }
    }

    @Test
    fun `short queries fall back to the full snapshot and still match`() {
        val index = CueFullTextIndex.build(corpus)
        // Two-character tokens cannot use 3-gram postings, so they must still scan and match.
        // «قی» occurs in «قیمت ۱۲۳ تومان» (cue 3) and «موسیقی آرام» (cue 4); it is not a substring
        // of «قدیمی» because the yeh does not follow the qaf there.
        assertEquals(listOf(3, 4), index.search("قی").map { it.document.cueIndex }.sorted())
        assertTrue(index.search("سل").isNotEmpty())
        assertTrue(index.search("q").isEmpty())
    }

    @Test
    fun `whitespace folds away so separated words must appear together`() {
        val index = CueFullTextIndex.build(corpus)
        // DialogueSearch.fold removes whitespace, so a multi-word query is one contiguous fragment,
        // exactly like the previous implementation.
        assertTrue(index.search("سلام کتاب").isEmpty())
        assertEquals(1, index.search("سلام دنیا").size)
        assertEquals(1, index.search("سلام").size)
    }

    @Test
    fun `limit bounds ranked results and zero limit returns nothing`() {
        val index = CueFullTextIndex.build(corpus)
        assertEquals(1, index.search("سلام", limit = 1).size)
        assertTrue(index.search("سلام", limit = 0).isEmpty())
    }

    @Test
    fun `snapshot is reusable across queries`() {
        val index = CueFullTextIndex.build(corpus)
        assertEquals(5, index.size)
        assertEquals(1, index.search("موسیقی").size)
        assertEquals(1, index.search("hello").size)
        assertEquals(5, index.size)
    }

    @Test
    fun `library index returns cue ids and never indexes vault transcripts`() {
        val videos = listOf(video("content://movie"))
        val transcripts = mapOf(
            "content://movie" to transcript("content://movie", 0L to "سلام دنیا"),
            "osvault://private" to transcript("osvault://private", 0L to "سلام راز")
        )
        val index = MediaIntelligenceIndex.build(videos, transcripts)

        val hit = index.query("دنیا").dialogueHits.single()
        assertEquals(0, hit.cueIndex)
        assertEquals(CueDocument.cueIdOf("content://movie", 0), hit.cueId)
        assertEquals(0L, hit.startMs)

        assertTrue(index.query("راز").dialogueHits.isEmpty())
        assertEquals(1, index.transcriptCount)
        assertEquals(1, index.cueCount)
    }

    @Test
    fun `transcript with a differently cased scheme still resolves a cue id`() {
        val videos = listOf(video("content://movie"))
        val transcripts = mapOf(
            "content://movie" to transcript("CONTENT://movie", 0L to "یک", 2_000L to "دو")
        )
        val index = MediaIntelligenceIndex.build(videos, transcripts)

        val hit = index.query("دو").dialogueHits.single()
        assertEquals(1, hit.cueIndex)
        assertEquals(CueDocument.cueIdOf("CONTENT://movie", 1), hit.cueId)
        assertTrue(hit.playable)
    }

    @Test
    fun `cue id is null when a hit has no cue position`() {
        val hit = IntelligenceDialogueHit(
            mediaUri = "content://movie",
            mediaTitle = "فیلم",
            startMs = 0L,
            endMs = 1_000L,
            text = "متن",
            score = 10,
            playable = true
        )
        assertNull(hit.cueId)
    }

    @Test
    fun `empty snapshot has size zero and no hits`() {
        val index = CueFullTextIndex.build(emptyList())
        assertEquals(0, index.size)
        assertTrue(index.search("anything").isEmpty())
        assertFalse(index.search("").isNotEmpty())
    }
}
