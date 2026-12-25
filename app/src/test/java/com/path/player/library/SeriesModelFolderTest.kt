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
