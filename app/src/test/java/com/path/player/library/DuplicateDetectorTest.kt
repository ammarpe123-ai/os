package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDetectorTest {
    private fun video(
        name: String,
        size: Long,
        uri: String = "content://media/$name"
    ) = LibraryVideo(uri = uri, displayName = name, sizeBytes = size, lastModified = 0L)

    @Test
    fun `identical name and size form a duplicate group`() {
        val videos = listOf(
            video("Movie.2020.1080p.mkv", 1_000_000L, "content://a"),
            video("Movie.2020.1080p.mkv", 1_000_000L, "content://b"),
            video("Other.mkv", 1_000_000L, "content://c")
        )

        val groups = DuplicateDetector.findGroups(videos)

        assertEquals(1, groups.size)
        assertEquals(setOf("content://a", "content://b"), groups.single().videos.map { it.uri }.toSet())
        assertEquals(1_000_000L, groups.single().reclaimableBytes)
    }

    @Test
    fun `same name with different size is not a duplicate`() {
        val videos = listOf(
            video("Movie.mkv", 1_000_000L, "content://a"),
            video("Movie.mkv", 2_000_000L, "content://b")
        )

        assertTrue(DuplicateDetector.findGroups(videos).isEmpty())
    }

    @Test
    fun `different titles with identical size are not a duplicate`() {
        val videos = listOf(
            video("Movie.mkv", 1_000_000L, "content://a"),
            video("Documentary.mkv", 1_000_000L, "content://b")
        )

        assertTrue(DuplicateDetector.findGroups(videos).isEmpty())
    }

    @Test
    fun `tiny placeholder files are ignored`() {
        val videos = listOf(
            video("placeholder.mp4", 10L, "content://a"),
            video("placeholder.mp4", 10L, "content://b")
        )

        assertTrue(DuplicateDetector.findGroups(videos).isEmpty())
    }

    @Test
    fun `duplicate uris includes every member of a group`() {
        val videos = listOf(
            video("Show.S01E01.mkv", 500_000L, "content://a"),
            video("Show.S01E01.mkv", 500_000L, "content://b"),
            video("Show.S01E02.mkv", 500_000L, "content://c")
        )

        assertEquals(setOf("content://a", "content://b"), DuplicateDetector.duplicateUris(videos))
    }

    @Test
    fun `name matching ignores case and extension`() {
        assertEquals(
            DuplicateDetector.normalizedName("Movie.MKV"),
            DuplicateDetector.normalizedName("movie.mkv")
        )
    }
}
