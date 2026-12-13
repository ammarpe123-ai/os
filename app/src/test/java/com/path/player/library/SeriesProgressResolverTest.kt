package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesProgressResolverTest {
    private fun episode(name: String, uri: String): ClassifiedLibraryVideo {
        return ClassifiedLibraryVideo(
            LibraryVideo(uri, name, 100L, 0L),
            MediaTitleParser.parse(name)
        )
    }

    @Test fun suggestsNextEpisodeInSameSeason() {
        val one = episode("Show.S01E01.mkv", "u1")
        val two = episode("Show.S01E02.mkv", "u2")
        val three = episode("Show.S01E03.mkv", "u3")
        val result = SeriesProgressResolver.suggestions(
            listOf(one, two, three),
            listOf(MediaEntry("u2", two.video.displayName, 30_000L, 1_000_000L, 50L))
        )
        assertEquals(1, result.size)
        assertEquals(three.video.uri, result.single().nextEpisode.video.uri)
    }

    @Test fun movesToFirstAvailableEpisodeOfNextSeason() {
        val watched = episode("Show.S01E10.mkv", "u10")
        val next = episode("Show.S02E02.mkv", "u22")
        val result = SeriesProgressResolver.suggestions(
            listOf(watched, next),
            listOf(MediaEntry("u10", watched.video.displayName, 0L, 0L, 90L))
        )
        assertEquals("u22", result.single().nextEpisode.video.uri)
    }

    @Test fun doesNotSuggestWhenNoLaterEpisodeExists() {
        val watched = episode("Show.S01E02.mkv", "u2")
        val result = SeriesProgressResolver.suggestions(
            listOf(watched),
            listOf(MediaEntry("u2", watched.video.displayName, 0L, 0L, 90L))
        )
        assertTrue(result.isEmpty())
    }

    @Test fun usesMostRecentlyPlayedEpisodeForEachSeries() {
        val first = episode("Show.S01E01.mkv", "u1")
        val second = episode("Show.S01E02.mkv", "u2")
        val third = episode("Show.S01E03.mkv", "u3")
        val result = SeriesProgressResolver.suggestions(
            listOf(first, second, third),
            listOf(
                MediaEntry("u1", first.video.displayName, 10L, 100L, 100L),
                MediaEntry("u2", second.video.displayName, 20L, 100L, 200L)
            )
        )
        assertEquals("u3", result.single().nextEpisode.video.uri)
    }
}
