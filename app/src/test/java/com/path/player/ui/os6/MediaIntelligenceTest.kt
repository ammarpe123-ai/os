package com.path.player.ui.os6

import com.path.player.library.LibraryVideo
import com.path.player.studio.TranscriptCue
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIntelligenceTest {

    private fun video(
        uri: String,
        name: String,
        size: Long = 2L * 1024 * 1024,
        modified: Long = 1_000L,
        path: String? = null
    ) = LibraryVideo(
        uri = uri,
        displayName = name,
        sizeBytes = size,
        lastModified = modified,
        relativePath = path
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

    @Test
    fun `title search folds Arabic letter forms`() {
        val videos = listOf(video("content://a", "سریال كوچك"))
        val result = MediaIntelligenceSearch.search(
            query = "سريال کوچک",
            videos = videos,
            transcripts = emptyMap()
        )

        assertEquals(1, result.titleHits.size)
        assertEquals("content://a", result.titleHits.single().uri)
    }

    @Test
    fun `dialogue search returns real cue timing and media title`() {
        val videos = listOf(video("content://a", "مستند دریا"))
        val transcripts = mapOf(
            "content://a" to transcript(
                "content://a",
                0L to "مقدمهٔ برنامه",
                10_000L to "امواج دريا آرام بودند"
            )
        )

        val result = MediaIntelligenceSearch.search("دریا", videos, transcripts)

        assertEquals(1, result.dialogueHits.size)
        val hit = result.dialogueHits.single()
        assertEquals("مستند دریا", hit.mediaTitle)
        assertEquals(10_000L, hit.startMs)
        assertTrue(hit.playable)
        assertTrue(result.canSearchDialogue)
    }

    @Test
    fun `dialogue search requires every token`() {
        val videos = listOf(video("content://a", "فیلم"))
        val transcripts = mapOf("content://a" to transcript("content://a", 0L to "دریا آرام است"))

        assertTrue(MediaIntelligenceSearch.search("دریا طوفان", videos, transcripts).dialogueHits.isEmpty())
        assertEquals(1, MediaIntelligenceSearch.search("دریا آرام", videos, transcripts).dialogueHits.size)
    }

    @Test
    fun `transcript outside the library stays visible but not playable`() {
        val transcripts = mapOf("content://gone" to transcript("content://gone", 0L to "سلام دنیا"))

        val result = MediaIntelligenceSearch.search("سلام", videos = emptyList(), transcripts = transcripts)

        assertEquals(1, result.dialogueHits.size)
        val hit = result.dialogueHits.single()
        assertNull(hit.mediaTitle)
        assertFalse(hit.playable)
    }

    @Test
    fun `blank query lists transcripts sorted by cue count`() {
        val videos = listOf(video("content://a", "الف"), video("content://b", "ب"))
        val transcripts = mapOf(
            "content://a" to transcript("content://a", 0L to "یک"),
            "content://b" to transcript("content://b", 0L to "یک", 2_000L to "دو")
        )

        val result = MediaIntelligenceSearch.search("   ", videos, transcripts)

        assertFalse(result.hasQuery)
        assertTrue(result.titleHits.isEmpty())
        assertTrue(result.dialogueHits.isEmpty())
        assertEquals(listOf("content://b", "content://a"), result.transcriptSummaries.map { it.mediaUri })
        assertEquals(2, result.searchableTranscriptCount)
    }

    @Test
    fun `dialogue results are capped`() {
        val videos = listOf(video("content://a", "فیلم"))
        val many = (0 until 100).map { index -> (index * 1_000L) to "دریا $index" }.toTypedArray()
        val transcripts = mapOf("content://a" to transcript("content://a", *many))

        val result = MediaIntelligenceSearch.search("دریا", videos, transcripts, dialogueLimit = 5)

        assertEquals(5, result.dialogueHits.size)
    }

    @Test
    fun `vault items never appear in intelligence results`() {
        val videos = listOf(video("osvault://secret", "فیلم خصوصی"))
        val transcripts = mapOf(
            "osvault://secret" to transcript("osvault://secret", 0L to "راز"),
            "content://ok" to transcript("content://ok", 0L to "راز عمومی")
        )

        val result = MediaIntelligenceSearch.search("راز", videos, transcripts)

        assertTrue(result.titleHits.isEmpty())
        assertEquals(listOf("content://ok"), result.dialogueHits.map { it.mediaUri })
    }

    @Test
    fun `title hits prefer exact and recently modified matches`() {
        val videos = listOf(
            video("content://old", "دریا", modified = 10L),
            video("content://new", "دریا", modified = 99L),
            video("content://other", "دریای طوفانی", modified = 100L)
        )

        val result = MediaIntelligenceSearch.search("دریا", videos, emptyMap())

        assertEquals("content://new", result.titleHits.first().uri)
        assertEquals(3, result.titleHits.size)
    }

    @Test
    fun `title hit context isolates the size label for RTL`() {
        val videos = listOf(
            video(
                uri = "content://a",
                name = "دریا",
                size = 2L * 1024 * 1024 * 1024,
                path = "فیلم/دریا.mkv"
            )
        )

        val subtitle = MediaIntelligenceSearch.search("دریا", videos, emptyMap())
            .titleHits.single().subtitle

        assertTrue(subtitle.contains("2.0 GB"))
        assertTrue(subtitle.contains("\u2066"))
    }

    @Test
    fun `watched flag is reported for title hits`() {
        val videos = listOf(video("content://a", "دریا"))

        val result = MediaIntelligenceSearch.search(
            query = "دریا",
            videos = videos,
            transcripts = emptyMap(),
            watchedUris = setOf("content://a")
        )

        assertTrue(result.titleHits.single().watched)
    }

    @Test
    fun `watched flag ignores uri scheme casing`() {
        val videos = listOf(video("content://a", "دریا"))

        val result = MediaIntelligenceSearch.search(
            query = "دریا",
            videos = videos,
            transcripts = emptyMap(),
            watchedUris = setOf("CONTENT://a")
        )

        assertTrue(result.titleHits.single().watched)
    }

    @Test
    fun `transcript with a uri fragment still maps to its library item`() {
        val videos = listOf(video("content://a", "مستند دریا"))
        val transcripts = mapOf(
            "content://a#cue-42" to transcript("content://a#cue-42", 10_000L to "امواج دريا")
        )

        val result = MediaIntelligenceSearch.search("دریا", videos, transcripts)

        val hit = result.dialogueHits.single()
        assertEquals("مستند دریا", hit.mediaTitle)
        assertTrue(hit.playable)
        assertTrue(result.transcriptSummaries.isEmpty())
    }
}
