package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesModelTest {

    private fun video(uri: String, name: String, modified: Long = 0L) =
        LibraryVideo(uri = uri, displayName = name, sizeBytes = 100L, lastModified = modified)

    private fun entry(name: String, modified: Long = 0L): ClassifiedLibraryVideo {
        val video = video("content://media/$name", name, modified)
        return ClassifiedLibraryVideo(video, MediaTitleParser.parse(name))
    }

    private fun refined(name: String, modified: Long = 0L): ClassifiedLibraryVideo {
        val video = video("content://media/$name", name, modified)
        return ClassifiedLibraryVideo(video, SeriesModel.refine(MediaTitleParser.parse(name), name))
    }

    // --- detect ---

    @Test
    fun `detects common ASCII episode spellings`() {
        assertEquals(SeriesDetection("Dark", 1, 3), SeriesModel.detect("Dark.S01E03.mkv"))
        assertEquals(SeriesDetection("Dark", 1, 3), SeriesModel.detect("Dark_1x03_1080p.mp4"))
        assertEquals(SeriesDetection("Show Name", 3, 12), SeriesModel.detect("Show Name Season 3 Episode 12.mkv"))
        assertEquals(SeriesDetection("Friends", 1, 2), SeriesModel.detect("Friends.S01.EP02.mkv"))
    }

    @Test
    fun `detects Persian and Arabic-Indic digits`() {
        assertEquals(SeriesDetection("سریال", 2, 5), SeriesModel.detect("سریال.S۰۲E۰۵.mkv"))
        assertEquals(SeriesDetection("برنامه", 1, 12), SeriesModel.detect("برنامه ۱x۱۲.mkv"))
        // Arabic-Indic digits (U+0660..U+0669)
        assertEquals(SeriesDetection("مسلسل", 3, 4), SeriesModel.detect("مسلسل.S٠٣E٠٤.mkv"))
    }

    @Test
    fun `returns null when there is no episode marker`() {
        assertNull(SeriesModel.detect("Movie.2024.1080p.mkv"))
        assertNull(SeriesModel.detect(""))
        assertNull(SeriesModel.detect("   "))
    }

    @Test
    fun `returns null when two markers disagree`() {
        // S01E02 says season 1 episode 2; 1x05 says season 1 episode 5. Refuse to guess.
        assertNull(SeriesModel.detect("Show.S01E02.1x05.mkv"))
    }

    @Test
    fun `accepts the same pair repeated by two markers`() {
        // S01E02 and 1x02 agree, so this is not ambiguous.
        assertEquals(SeriesDetection("Show", 1, 2), SeriesModel.detect("Show.S01E02.1x02.mkv"))
    }

    @Test
    fun `rejects out-of-range markers`() {
        // Season 0 is not a real season; the parser must not invent one.
        assertNull(SeriesModel.detect("Show.S00E05.mkv"))
    }

    @Test
    fun `does not treat a resolution as an episode`() {
        assertNull(SeriesModel.detect("Movie 1920x1080.mkv"))
    }

    // --- refine ---

    @Test
    fun `refine upgrades a Persian-digit movie to an episode`() {
        val parsed = MediaTitleParser.parse("سریال.S۰۲E۰۵.mkv")
        assertEquals(MediaKind.MOVIE, parsed.kind)

        val refined = SeriesModel.refine(parsed, "سریال.S۰۲E۰۵.mkv")

        assertEquals(MediaKind.SERIES_EPISODE, refined.kind)
        assertEquals("سریال", refined.title)
        assertEquals(2, refined.season)
        assertEquals(5, refined.episode)
        assertEquals("S02 • E05", refined.episodeLabel())
    }

    @Test
    fun `refine leaves an already-classified episode unchanged`() {
        val parsed = MediaTitleParser.parse("Dark.S01E03.mkv")

        assertEquals(parsed, SeriesModel.refine(parsed, "Dark.S01E03.mkv"))
    }

    @Test
    fun `refine leaves a plain movie unchanged`() {
        val parsed = MediaTitleParser.parse("Movie.2024.mkv")

        assertEquals(parsed, SeriesModel.refine(parsed, "Movie.2024.mkv"))
    }

    // --- groupSeries ---

    @Test
    fun `groups episodes by series and season with deterministic ordering`() {
        val groups = SeriesModel.groupSeries(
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

    @Test
    fun `group order is stable regardless of input order`() {
        val items = listOf(
            entry("Show.S02E01.mkv"),
            entry("Show.S01E02.mkv"),
            entry("Alpha.S01E01.mkv"),
            entry("Show.S01E01.mkv")
        )

        val forward = SeriesModel.groupSeries(items).map { it.key }
        val reversed = SeriesModel.groupSeries(items.reversed()).map { it.key }

        assertEquals(forward, reversed)
    }

    @Test
    fun `groups Persian-digit episodes that the title parser sees as movies`() {
        val groups = SeriesModel.groupSeries(
            listOf(
                ClassifiedLibraryVideo(
                    video("content://a", "سریال.S۰۱E۰۲.mkv"),
                    MediaTitleParser.parse("سریال.S۰۱E۰۲.mkv")
                ),
                ClassifiedLibraryVideo(
                    video("content://b", "سریال.S۰۱E۰۱.mkv"),
                    MediaTitleParser.parse("سریال.S۰۱E۰۱.mkv")
                )
            )
        )

        assertEquals(1, groups.size)
        assertEquals("سریال", groups.single().title)
        assertEquals(listOf(1, 2), groups.single().episodes.map { it.parsed.episode })
    }

    @Test
    fun `grouping preserves the original video identity`() {
        val first = entry("Show.S01E01.mkv")
        val second = entry("Show.S01E02.mkv")

        val grouped = SeriesModel.groupSeries(listOf(first, second))
            .single().episodes.map { it.video.uri }.toSet()

        assertEquals(setOf(first.video.uri, second.video.uri), grouped)
    }

    @Test
    fun `keeps duplicate episode files instead of dropping one`() {
        val groups = SeriesModel.groupSeries(
            listOf(entry("Show.S01E01.720p.mkv"), entry("Show.S01E01.1080p.mkv"))
        )

        assertEquals(1, groups.size)
        assertEquals(2, groups.single().episodes.size)
    }

    @Test
    fun `grouping is case insensitive`() {
        val groups = SeriesModel.groupSeries(
            listOf(entry("MY.SHOW.S01E01.mkv"), entry("my.show.S01E02.mkv"))
        )

        assertEquals(1, groups.size)
        assertEquals(2, groups.single().episodes.size)
    }

    @Test
    fun `ignores movies and incomplete episode metadata`() {
        val entries = listOf(
            entry("Movie.2024.mkv"),
            ClassifiedLibraryVideo(
                video("content://unknown", "unknown"),
                ParsedMediaTitle("Show", MediaKind.SERIES_EPISODE, season = null, episode = 2)
            )
        )

        assertTrue(SeriesModel.groupSeries(entries).isEmpty())
    }

    @Test
    fun `empty library produces no groups`() {
        assertTrue(SeriesModel.groupSeries(emptyList()).isEmpty())
    }

    @Test
    fun `refined entries group with correct episode labels`() {
        val groups = SeriesModel.groupSeries(
            listOf(refined("سریال.S۰۱E۰۲.mkv"), refined("سریال.S۰۱E۰۱.mkv"))
        )

        val labels = groups.single().episodes.map { it.parsed.episodeLabel() }
        assertEquals(listOf("S01 • E01", "S01 • E02"), labels)
    }
}
