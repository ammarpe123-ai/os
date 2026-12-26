package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Folder-assisted series detection and ambiguity reporting. Filename-only behaviour is covered by
 * [SeriesModelTest]; these cases must never invent a series when the path is ambiguous.
 */
class SeriesModelFolderTest {

    private fun video(name: String, path: String? = null) = LibraryVideo(
        uri = "content://media/$name",
        displayName = name,
        sizeBytes = 1_000L,
        lastModified = 0L,
        relativePath = path
    )

    private fun classified(video: LibraryVideo) = ClassifiedLibraryVideo(
        video,
        SeriesModel.refine(MediaTitleParser.parse(video.displayName), video.displayName, video.relativePath)
    )

    @Test
    fun `folder season plus episode marker resolves a series`() {
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/Season 2")
        )
        assertEquals(
            SeriesDetection("Anime", 2, 6),
            SeriesModel.detect("E06.mkv", "Anime/Season 2")
        )
    }

    @Test
    fun `persian season folder is understood`() {
        assertEquals(
            SeriesDetection("سریال", 2, 3),
            SeriesModel.detect("Ep 3.mkv", "سریال/فصل ۲")
        )
    }

    @Test
    fun `arabic indic digits in a season folder are folded like file names`() {
        // `فصل ٢` uses Arabic-Indic digits; folder segments are folded exactly like file names.
        assertEquals(
            SeriesDetection("سریال", 2, 3),
            SeriesModel.detect("Ep 3.mkv", "سریال/فصل ٢")
        )
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/Season ٢")
        )
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/S٢")
        )
    }

    @Test
    fun `season folder captured group parses for Season 2 and S02`() {
        // Regression: the folder season used to call MatchResult.toIntOrNull(), which does not
        // exist, so :app did not compile. The captured group must be parsed, and zero-padded
        // seasons must resolve to the same number.
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/S02")
        )
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/Season 02")
        )
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/S.02")
        )
        assertEquals(
            SeriesDetection("Anime", 2, 5),
            SeriesModel.detect("E05.mkv", "Anime/S۰۲")
        )
    }

    @Test
    fun `zero padded persian and arabic indic season folders resolve as well`() {
        assertEquals(
            SeriesDetection("سریال", 2, 3),
            SeriesModel.detect("Ep 3.mkv", "سریال/فصل ۰۲")
        )
        assertEquals(
            SeriesDetection("سریال", 2, 3),
            SeriesModel.detect("Ep 3.mkv", "سریال/فصل ٠٢")
        )
    }

    @Test
    fun `near miss season folders stay unresolved instead of parsing a stray number`() {
        // Three digits never match the two-digit season pattern, and a bare "Season" carries no
        // number at all. Both must fall through to null rather than to an exception or a guess.
        listOf(
            "Anime/Season 123",
            "Anime/S2x",
            "Anime/Season",
            "Anime/S02 E05",
            "Anime/فصل"
        ).forEach { path ->
            assertNull("must not resolve $path", SeriesModel.detect("E05.mkv", path))
        }
    }

    @Test
    fun `season zero is rejected exactly like the file name parser does`() {
        // Seasons are 1-based: the file-name parser rejects `S00E05`, so the folder path must
        // not turn `Season 0` / `S00` / `فصل ۰` into season 0 and group specials as a season.
        listOf(
            "Anime/Season 0",
            "Anime/Season 00",
            "Anime/S0",
            "Anime/S00",
            "Anime/S.0",
            "Anime/فصل ۰",
            "Anime/فصل ٠",
            "Anime/فصل ۰۰"
        ).forEach { path ->
            assertNull("must not resolve $path", SeriesModel.detect("E05.mkv", path))
        }
        // The same folder must stay reported as episodic-but-ambiguous, not silently dropped.
        val specials = video("E05.mkv", "Anime/Season 0")
        assertTrue(SeriesModel.looksEpisodic(specials))
        assertTrue(SeriesModel.ambiguousEntries(listOf(classified(specials))).isNotEmpty())
        // A whole season range still resolves on both edges.
        assertEquals(SeriesDetection("Anime", 1, 5), SeriesModel.detect("E05.mkv", "Anime/Season 1"))
        assertEquals(SeriesDetection("Anime", 99, 5), SeriesModel.detect("E05.mkv", "Anime/Season 99"))
        assertNull(SeriesModel.detect("E05.mkv", "Anime/Season 100"))
    }

    @Test
    fun `filename detection wins over the folder`() {
        assertEquals(
            SeriesDetection("Dark", 1, 1),
            SeriesModel.detect("Dark.S01E01.mkv", "Elsewhere/Season 5")
        )
    }

    @Test
    fun `folder groups appear in groupSeries`() {
        val entries = listOf(
            classified(video("E05.mkv", "Anime/Season 2")),
            classified(video("E06.mkv", "Anime/Season 2"))
        )
        val groups = SeriesModel.groupSeries(entries)
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals("Anime", group.title)
        assertEquals(2, group.season)
        assertEquals(listOf(5, 6), group.episodes.map { it.parsed.episode })
    }

    @Test
    fun `ambiguous folder paths are not grouped`() {
        val cases = listOf(
            video("E09.mkv", "Show/Season 1/Season 2"), // two season segments
            video("E01.mkv", "Season 1"),               // no parent title
            video("Show - E05.mkv", "Random"),           // episode marker, no season
            video("Show - E05 - E06.mkv", "Show/Season 1"), // conflicting markers
            video("S01E02.mkv"),                         // complete marker, no title
            video("Show.S01.mkv")                        // season only
        )
        cases.forEach { video ->
            assertNull("detect must not guess for ${video.displayName}", SeriesModel.detect(video.displayName, video.relativePath))
            assertTrue("${video.displayName} should look episodic", SeriesModel.looksEpisodic(video))
        }
        val ambiguous = SeriesModel.ambiguousEntries(cases.map(::classified)).map { it.video.displayName }.toSet()
        assertEquals(cases.map { it.displayName }.toSet(), ambiguous)
        assertTrue(SeriesModel.groupSeries(cases.map(::classified)).isEmpty())
    }

    @Test
    fun `plain movies are not ambiguous`() {
        val movies = listOf(
            video("Movie.2024.mkv", "Movies"),
            video("Holiday.Clip.mkv")
        )
        movies.forEach { assertFalse(SeriesModel.looksEpisodic(it)) }
        assertTrue(SeriesModel.ambiguousEntries(movies.map(::classified)).isEmpty())
    }

    @Test
    fun `grouped episodes are not reported as ambiguous`() {
        val entries = listOf(
            classified(video("Dark.S01E01.mkv", "Dark/Season 1")),
            classified(video("E05.mkv", "Anime/Season 2"))
        )
        assertTrue(SeriesModel.ambiguousEntries(entries).isEmpty())
    }
}
