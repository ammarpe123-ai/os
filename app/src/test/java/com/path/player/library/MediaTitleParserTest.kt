package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaTitleParserTest {
    @Test fun parsesSxxEyy() {
        val p = MediaTitleParser.parse("The.Office.US.S02E04.720p.WEB-DL.mkv")
        assertEquals("The Office US", p.title)
        assertEquals(MediaKind.SERIES_EPISODE, p.kind)
        assertEquals(2, p.season); assertEquals(4, p.episode)
        assertEquals("S02 • E04", p.episodeLabel())
    }
    @Test fun parsesOneXTwo() {
        val p = MediaTitleParser.parse("Dark_1x03_1080p.mp4")
        assertEquals("Dark", p.title)
        assertEquals(1, p.season); assertEquals(3, p.episode)
    }
    @Test fun parsesSeasonEpisodeWords() {
        val p = MediaTitleParser.parse("Show Name Season 3 Episode 12.mkv")
        assertEquals("Show Name", p.title)
        assertEquals(3, p.season); assertEquals(12, p.episode)
    }
    @Test fun extractsMovieYear() {
        val p = MediaTitleParser.parse("Dune.Part.Two.2024.2160p.mkv")
        assertEquals("Dune Part Two 2160p", p.title)
        assertEquals(MediaKind.MOVIE, p.kind)
        assertEquals(2024, p.year)
        assertNull(p.season)
    }
    @Test fun cleansOrdinaryVideoName() {
        assertEquals("My Video File", MediaTitleParser.parse("My Video File.mp4").title)
    }

    @Test fun parsesSeasonWithEpMarker() {
        // "S01 EP02" and "S01EP02" are common scene/release spellings of the same episode.
        listOf("Friends.S01.EP02.mkv", "Friends.S01EP02.mkv", "Friends S01 EP02.mkv").forEach { name ->
            val p = MediaTitleParser.parse(name)
            assertEquals(name, "Friends", p.title)
            assertEquals(name, MediaKind.SERIES_EPISODE, p.kind)
            assertEquals(name, 1, p.season)
            assertEquals(name, 2, p.episode)
        }
    }

    @Test fun extraTextAfterTheEpMarkerIsIgnored() {
        val p = MediaTitleParser.parse("Show.S01.EP02E03.1080p.mkv")
        assertEquals("Show", p.title)
        assertEquals(1, p.season)
        assertEquals(2, p.episode)
    }
}
