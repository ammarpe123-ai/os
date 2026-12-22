package com.path.player.ui

import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaKind
import com.path.player.library.MediaTitleParser
import com.path.player.library.ParsedMediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun video(
    uri: String,
    name: String,
    size: Long = 1_000L,
    modified: Long = 0L,
    path: String? = null
) = LibraryVideo(uri = uri, displayName = name, sizeBytes = size, lastModified = modified, relativePath = path)

private fun classified(
    uri: String,
    name: String,
    kind: MediaKind = MediaKind.MOVIE,
    size: Long = 1_000L,
    modified: Long = 0L
): ClassifiedLibraryVideo {
    val parsed = if (kind == MediaKind.SERIES_EPISODE) {
        ParsedMediaTitle(title = name.substringBefore(" S"), kind = kind, season = 1, episode = 2)
    } else {
        ParsedMediaTitle(title = name, kind = kind)
    }
    return ClassifiedLibraryVideo(video(uri, name, size, modified), parsed)
}

class LibraryBrowseModelTest {
    private val movie = classified("uri-movie", "Zebra Movie", size = 500, modified = 10)
    private val series = classified("uri-series", "Alpha S01E02", kind = MediaKind.SERIES_EPISODE, size = 900, modified = 30)
    private val other = classified("uri-other", "Middle Film", size = 700, modified = 20)

    @Test
    fun `all filter keeps every entry`() {
        val result = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()
        )
        assertEquals(3, result.size)
    }

    @Test
    fun `movie and series filters use parsed media kind`() {
        val movies = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.MOVIES, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()
        )
        val seriesOnly = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.SERIES, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()
        )

        assertEquals(listOf("uri-other", "uri-movie"), movies.map { it.video.uri })
        assertEquals(listOf("uri-series"), seriesOnly.map { it.video.uri })
    }

    @Test
    fun `favorites filter only keeps favorited uris`() {
        val result = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.FAVORITES, LibrarySort.NAME, SortDirection.ASCENDING, setOf("uri-series")
        )
        assertEquals(listOf("uri-series"), result.map { it.video.uri })
    }

    @Test
    fun `duplicates filter only keeps uris flagged by duplicate detection`() {
        val result = LibraryBrowseModel.apply(
            listOf(movie, series, other),
            "",
            LibraryFilter.DUPLICATES,
            LibrarySort.NAME,
            SortDirection.ASCENDING,
            emptySet(),
            duplicateUris = setOf("uri-movie", "uri-other")
        )
        assertEquals(listOf("uri-other", "uri-movie"), result.map { it.video.uri })
    }

    @Test
    fun `search matches title or display name and ignores case`() {
        val byTitle = LibraryBrowseModel.apply(
            listOf(movie, series, other), "zebra", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()
        )
        val byDisplay = LibraryBrowseModel.apply(
            listOf(movie, series, other), "ALPHA", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()
        )
        assertEquals(listOf("uri-movie"), byTitle.map { it.video.uri })
        assertEquals(listOf("uri-series"), byDisplay.map { it.video.uri })
    }

    @Test
    fun `name sort respects direction`() {
        val ascending = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()
        )
        val descending = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.DESCENDING, emptySet()
        )

        assertEquals(listOf("uri-series", "uri-other", "uri-movie"), ascending.map { it.video.uri })
        assertEquals(ascending.reversed().map { it.video.uri }, descending.map { it.video.uri })
    }

    @Test
    fun `size sort uses file size and newest sort uses last modified`() {
        val bySize = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.ALL, LibrarySort.SIZE, SortDirection.DESCENDING, emptySet()
        )
        val byNewest = LibraryBrowseModel.apply(
            listOf(movie, series, other), "", LibraryFilter.ALL, LibrarySort.NEWEST, SortDirection.DESCENDING, emptySet()
        )

        assertEquals(listOf("uri-series", "uri-other", "uri-movie"), bySize.map { it.video.uri })
        assertEquals(listOf("uri-series", "uri-other", "uri-movie"), byNewest.map { it.video.uri })
    }

    @Test
    fun `selection toggles on and off without losing other entries`() {
        val selected = LibraryBrowseModel.toggleSelection(emptySet(), "a")
        val more = LibraryBrowseModel.toggleSelection(selected, "b")
        val removed = LibraryBrowseModel.toggleSelection(more, "a")

        assertEquals(setOf("a", "b"), more)
        assertEquals(setOf("b"), removed)
    }

    @Test
    fun `pruning a selection drops only uris that left the library`() {
        val selection = setOf("a", "b", "gone")

        assertEquals(setOf("a", "b"), LibraryBrowseModel.pruneSelection(selection, setOf("a", "b", "c")))
        assertEquals(emptySet<String>(), LibraryBrowseModel.pruneSelection(selection, emptySet()))
        assertEquals(emptySet<String>(), LibraryBrowseModel.pruneSelection(emptySet(), setOf("a")))
    }

    @Test
    fun `parsed titles come from the real parser`() {
        val parsed = MediaTitleParser.parse("My Show S02E05.mkv")
        assertEquals(MediaKind.SERIES_EPISODE, parsed.kind)
        assertTrue(parsed.episodeLabel()!!.contains("S02"))
        assertFalse(parsed.title.isBlank())
    }
}
