package com.path.player.ui.os6

import com.path.player.library.LibraryVideo
import com.path.player.studio.TranscriptCue
import com.path.player.studio.TranscriptSource
import com.path.player.studio.VideoTranscript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIntelligenceIndexTest {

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

    private fun index(
        videos: List<LibraryVideo>,
        transcripts: Map<String, VideoTranscript>
    ) = MediaIntelligenceIndex.build(videos, transcripts)

    @Test
    fun `empty library and empty transcripts produce an empty index`() {
        val built = index(emptyList(), emptyMap())

        assertEquals(0, built.titleCount)
        assertEquals(0, built.cueCount)
        assertEquals(0, built.transcriptCount)

        val result = built.query("دریا")
        assertTrue(result.isEmpty)
        assertFalse(result.canSearchDialogue)
        assertEquals(0, result.searchableTranscriptCount)
    }

    @Test
    fun `blank query lists transcript summaries sorted by cue count`() {
        val videos = listOf(video("content://a", "الف"), video("content://b", "ب"))
        val built = index(
            videos,
            mapOf(
                "content://a" to transcript("content://a", 0L to "یک"),
                "content://b" to transcript("content://b", 0L to "یک", 2_000L to "دو")
            )
        )

        val result = built.query("   ")

        assertFalse(result.hasQuery)
        assertEquals(listOf("content://b", "content://a"), result.transcriptSummaries.map { it.mediaUri })
        assertEquals(2, result.searchableTranscriptCount)
    }

    @Test
    fun `duplicate titles are all returned newest first`() {
        val videos = listOf(
            video("content://old", "دریا", modified = 10L),
            video("content://new", "دریا", modified = 99L)
        )

        val result = index(videos, emptyMap()).query("دریا")

        assertEquals(listOf("content://new", "content://old"), result.titleHits.map { it.uri })
    }

    @Test
    fun `title search folds Arabic letter forms`() {
        val videos = listOf(video("content://a", "سریال كوچك"))

        val result = index(videos, emptyMap()).query("سريال کوچک")

        assertEquals("content://a", result.titleHits.single().uri)
    }

    @Test
    fun `dialogue search folds Persian and Arabic digits`() {
        val videos = listOf(video("content://a", "مستند"))
        val transcripts = mapOf("content://a" to transcript("content://a", 0L to "سال 2024 بود"))

        // Query uses Persian digits; the cue uses ASCII digits. Folding makes them meet.
        val result = index(videos, transcripts).query("۲۰۲۴")

        assertEquals(1, result.dialogueHits.size)
        assertEquals(0L, result.dialogueHits.single().startMs)
    }

    @Test
    fun `dialogue hits keep real cue timing and identity`() {
        val videos = listOf(video("content://a", "مستند دریا"))
        val transcripts = mapOf(
            "content://a" to transcript(
                "content://a",
                0L to "مقدمه",
                10_000L to "امواج دريا آرام بودند"
            )
        )

        val hit = index(videos, transcripts).query("دریا").dialogueHits.single()

        assertEquals("content://a", hit.mediaUri)
        assertEquals("مستند دریا", hit.mediaTitle)
        assertEquals(10_000L, hit.startMs)
        assertEquals(11_500L, hit.endMs)
        assertTrue(hit.playable)
    }

    @Test
    fun `cues that share a start time but differ in end are both returned`() {
        val videos = listOf(video("content://a", "فیلم"))
        val shared = VideoTranscript(
            mediaUri = "content://a",
            languageTag = "fa",
            cues = listOf(
                TranscriptCue(1_000L, 2_000L, "دریا یک"),
                TranscriptCue(1_000L, 2_500L, "دریا دو")
            ),
            source = TranscriptSource.IMPORTED,
            updatedAtMs = 1L
        )

        val hits = index(videos, mapOf("content://a" to shared)).query("دریا").dialogueHits

        assertEquals(2, hits.size)
        assertEquals(setOf(2_000L, 2_500L), hits.map { it.endMs }.toSet())
    }

    @Test
    fun `query requires every token`() {
        val videos = listOf(video("content://a", "فیلم"))
        val transcripts = mapOf("content://a" to transcript("content://a", 0L to "دریا آرام است"))
        val built = index(videos, transcripts)

        assertTrue(built.query("دریا طوفان").dialogueHits.isEmpty())
        assertEquals(1, built.query("دریا آرام").dialogueHits.size)
    }

    @Test
    fun `transcript with a uri fragment maps to its library item`() {
        val videos = listOf(video("content://a", "مستند دریا"))
        val transcripts = mapOf(
            "content://a#cue-42" to transcript("content://a#cue-42", 10_000L to "امواج دريا")
        )

        val hit = index(videos, transcripts).query("دریا").dialogueHits.single()

        assertEquals("مستند دریا", hit.mediaTitle)
        assertTrue(hit.playable)
    }

    @Test
    fun `transcript outside the library stays visible but not playable`() {
        val transcripts = mapOf("content://gone" to transcript("content://gone", 0L to "سلام دنیا"))

        val hit = index(emptyList(), transcripts).query("سلام").dialogueHits.single()

        assertNull(hit.mediaTitle)
        assertFalse(hit.playable)
    }

    @Test
    fun `vault items never appear in the index`() {
        val videos = listOf(video("osvault://secret", "فیلم خصوصی"))
        val transcripts = mapOf(
            "osvault://secret" to transcript("osvault://secret", 0L to "راز"),
            "content://ok" to transcript("content://ok", 0L to "راز عمومی")
        )

        val built = index(videos, transcripts)
        val result = built.query("راز")

        assertTrue(result.titleHits.isEmpty())
        assertEquals(listOf("content://ok"), result.dialogueHits.map { it.mediaUri })
        assertEquals(1, built.transcriptCount)
    }

    @Test
    fun `a vault transcript is dropped even when its map key is not vault scoped`() {
        val videos = listOf(video("content://ok", "فیلم"))
        val transcripts = mapOf(
            // A malformed/legacy key must not surface vault dialogue in the plain search index.
            "content://key-only" to transcript("osvault://secret", 0L to "راز خصوصی"),
            "content://ok" to transcript("content://ok", 0L to "راز عمومی")
        )

        val built = index(videos, transcripts)
        val result = built.query("راز")

        assertEquals(listOf("content://ok"), result.dialogueHits.map { it.mediaUri })
        assertEquals(1, built.transcriptCount)
    }

    @Test
    fun `watched flag ignores uri scheme casing`() {
        val videos = listOf(video("content://a", "دریا"))

        val result = index(videos, emptyMap()).query("دریا", watchedUris = setOf("CONTENT://a"))

        assertTrue(result.titleHits.single().watched)
    }

    @Test
    fun `dialogue results are capped`() {
        val videos = listOf(video("content://a", "فیلم"))
        val many = (0 until 100).map { index -> (index * 1_000L) to "دریا $index" }.toTypedArray()
        val transcripts = mapOf("content://a" to transcript("content://a", *many))

        val result = index(videos, transcripts).query("دریا", dialogueLimit = 5)

        assertEquals(5, result.dialogueHits.size)
    }

    @Test
    fun `snapshot key changes when a transcript cue changes`() {
        val videos = listOf(video("content://a", "فیلم"))
        val first = mapOf("content://a" to transcript("content://a", 0L to "دریا"))
        val keyBefore = MediaIntelligenceIndex.snapshotKey(videos, first)

        val second = mapOf("content://a" to transcript("content://a", 0L to "دریا آرام"))
        val keyAfter = MediaIntelligenceIndex.snapshotKey(videos, second)

        assertNotEquals(keyBefore, keyAfter)
    }

    @Test
    fun `snapshot key changes when the library changes`() {
        val transcripts = emptyMap<String, VideoTranscript>()
        val before = MediaIntelligenceIndex.snapshotKey(listOf(video("content://a", "دریا")), transcripts)
        val after = MediaIntelligenceIndex.snapshotKey(
            listOf(video("content://a", "دریا", modified = 2_000L)),
            transcripts
        )

        assertNotEquals(before, after)
    }

    @Test
    fun `rebuilding reflects changed cue text instead of a stale snapshot`() {
        val videos = listOf(video("content://a", "فیلم"))
        val before = index(videos, mapOf("content://a" to transcript("content://a", 0L to "دریا")))
        val after = index(videos, mapOf("content://a" to transcript("content://a", 0L to "کوه")))

        assertEquals(1, before.query("دریا").dialogueHits.size)
        assertTrue(after.query("دریا").dialogueHits.isEmpty())
        assertEquals(1, after.query("کوه").dialogueHits.size)
    }

    @Test
    fun `index query matches the one-shot search`() {
        val videos = listOf(video("content://a", "دریا"), video("content://b", "کوه"))
        val transcripts = mapOf(
            "content://a" to transcript("content://a", 0L to "امواج دريا", 5_000L to "ساحل"),
            "content://b" to transcript("content://b", 0L to "قلهٔ کوه")
        )

        val viaIndex = index(videos, transcripts).query("دریا")
        val viaSearch = MediaIntelligenceSearch.search("دریا", videos, transcripts)

        assertEquals(viaSearch.titleHits.map { it.uri }, viaIndex.titleHits.map { it.uri })
        assertEquals(viaSearch.dialogueHits.map { it.startMs }, viaIndex.dialogueHits.map { it.startMs })
        assertEquals(viaSearch.searchableTranscriptCount, viaIndex.searchableTranscriptCount)
    }

    @Test
    fun `large library returns the matching cue with correct timing`() {
        // 50 transcripts x 100 cues = 5,000 cues.
        val videos = (0 until 50).map { video("content://v$it", "سریال $it") }
        val transcripts = (0 until 50).associate { series ->
            val uri = "content://v$series"
            val cues = (0 until 100).map { cue ->
                val start = cue * 2_000L
                val text = if (series == 42 && cue == 77) "عبارت ویژهٔ هدف" else "سطر معمولی $series $cue"
                start to text
            }.toTypedArray()
            uri to transcript(uri, *cues)
        }

        val built = index(videos, transcripts)

        assertEquals(5_000, built.cueCount)
        val hit = built.query("ویژهٔ هدف").dialogueHits.single()
        assertEquals("content://v42", hit.mediaUri)
        assertEquals(77 * 2_000L, hit.startMs)
    }
}
