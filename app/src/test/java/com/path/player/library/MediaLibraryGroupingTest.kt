package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLibraryGroupingTest {
    private fun entry(name: String, modified: Long = 0L): ClassifiedLibraryVideo {
        val video = LibraryVideo("content://media/$name", name, 100L, modified)
        return ClassifiedLibraryVideo(video, MediaTitleParser.parse(name))
    }

    @Test fun groupsEpisodesBySeriesAndSeason() {
        val groups = MediaLibraryGrouping.groupSeries(
            listOf(
                entry("Dark.S02E02.mkv"),
                entry("Dark.S01E03.mkv"),
                entry("Dark.S01E01.mkv"),
                entry("The.Office.S01E01.mkv")
            )
        )
        assertEquals(3, groups.size)
        assertEquals("Dark", groups[0].title)
        assertEquals(1, groups[0].season)
        assertEquals(listOf(1, 3), groups[0].episodes.map { it.parsed.episode })
        assertEquals(2, groups[1].season)
        assertEquals("The Office", groups[2].title)
    }

    @Test fun keepsDuplicateEpisodeFilesInsteadOfDroppingOne() {
        val groups = MediaLibraryGrouping.groupSeries(
            listOf(entry("Show.S01E01.720p.mkv"), entry("Show.S01E01.1080p.mkv"))
        )
        assertEquals(1, groups.size)
        assertEquals(2, groups.single().episodes.size)
    }

    @Test fun ignoresMoviesAndIncompleteEpisodeMetadata() {
        val entries = listOf(
            entry("Movie.2024.mkv"),
            ClassifiedLibraryVideo(
                LibraryVideo("content://media/unknown", "unknown", 1L, 0L),
                ParsedMediaTitle("Show", MediaKind.SERIES_EPISODE, season = null, episode = 2)
            )
        )
        assertTrue(MediaLibraryGrouping.groupSeries(entries).isEmpty())
    }

    @Test fun groupKeyIsCaseInsensitive() {
        val groups = MediaLibraryGrouping.groupSeries(
            listOf(entry("MY.SHOW.S01E01.mkv"), entry("my.show.S01E02.mkv"))
        )
        assertEquals(1, groups.size)
        assertEquals(2, groups.single().episodes.size)
    }
}
