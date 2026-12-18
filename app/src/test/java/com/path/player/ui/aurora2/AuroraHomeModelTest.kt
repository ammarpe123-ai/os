package com.path.player.ui.aurora2

import com.path.player.library.LibraryVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraHomeModelTest {

    private fun video(uri: String, name: String = uri, size: Long = 1_000L, modified: Long = 0L) =
        LibraryVideo(uri = uri, displayName = name, sizeBytes = size, lastModified = modified)

    private fun snapshot(
        videos: Int = 0,
        folders: Int = 0,
        favorites: Int = 0,
        playlists: Int = 0,
        history: Int = 0,
        scanning: Boolean = false,
        active: Boolean = false
    ) = AuroraHomeSnapshot(
        videoCount = videos,
        folderCount = folders,
        favoriteCount = favorites,
        playlistCount = playlists,
        historyCount = history,
        isScanning = scanning,
        hasActiveMedia = active,
        activeTitle = "فیلم",
        activeSubtitle = "پخش محلی",
        activeProgress = 0.4f,
        resumeTitle = "قسمت اول",
        resumeSubtitle = "ادامه از ۱۰:۰۰",
        resumeProgress = 0.25f
    )

    @Test
    fun `empty library shows the empty state and no content sections`() {
        val plan = AuroraHomeModel.plan(snapshot())

        assertTrue(plan.showEmptyLibrary)
        assertTrue(plan.sections.isEmpty())
        assertEquals(AuroraHeroMode.EMPTY, plan.hero.mode)
        assertEquals("انتخاب ویدیو", plan.hero.primaryLabel)
    }

    @Test
    fun `sections appear only when their real data exists`() {
        val plan = AuroraHomeModel.plan(
            snapshot(videos = 4, folders = 2, favorites = 1, playlists = 3, history = 2)
        )

        assertEquals(
            listOf(
                AuroraHomeSectionId.CONTINUE,
                AuroraHomeSectionId.RECENT,
                AuroraHomeSectionId.FOLDERS,
                AuroraHomeSectionId.FAVORITES,
                AuroraHomeSectionId.PLAYLISTS
            ),
            plan.sections.map { it.id }
        )
        assertFalse(plan.showEmptyLibrary)
    }

    @Test
    fun `stats use persian digits and real counts`() {
        val plan = AuroraHomeModel.plan(snapshot(videos = 12, folders = 3, favorites = 5, playlists = 2))

        assertEquals(listOf("۱۲", "۳", "۵", "۲"), plan.stats.map { it.value })
        assertEquals(
            listOf("ویدیو", "پوشه", "علاقه‌مندی", "فهرست"),
            plan.stats.map { it.label }
        )
    }

    @Test
    fun `active playback wins over resume`() {
        val hero = AuroraHomeModel.hero(snapshot(history = 3, active = true))

        assertEquals(AuroraHeroMode.NOW_PLAYING, hero.mode)
        assertEquals("فیلم", hero.title)
        assertEquals(0.4f, hero.progress, 0.001f)
    }

    @Test
    fun `resume is chosen when history exists without active playback`() {
        val hero = AuroraHomeModel.hero(snapshot(history = 3))

        assertEquals(AuroraHeroMode.RESUME, hero.mode)
        assertEquals("قسمت اول", hero.title)
        assertEquals(0.25f, hero.progress, 0.001f)
    }

    @Test
    fun `completed history is offered as a rewatch, not a resume`() {
        val hero = AuroraHomeModel.hero(snapshot(history = 1).copy(resumeIsComplete = true))

        assertEquals(AuroraHeroMode.RESUME, hero.mode)
        assertEquals("تماشای دوباره", hero.primaryLabel)
    }

    @Test
    fun `resume collection excludes completed history`() {
        val videos = listOf(video("done"), video("paused"))
        val collections = AuroraHomeModel.collections(
            videos = videos,
            historyUris = setOf("done", "paused"),
            favoriteUris = emptySet(),
            nowMillis = 0L,
            resumeUris = setOf("paused")
        )

        val resume = collections.first { it.id == "resume" }
        assertEquals(listOf("paused"), resume.videoUris)
    }

    @Test
    fun `collections are derived from real media and never invent uris`() {
        val now = 1_700_000_000_000L
        val videos = listOf(
            video("a", "Show S01E01.mkv", modified = now - 1_000L),
            video("b", "Show S01E02.mkv", modified = now - 2_000L),
            video("c", "Movie.mp4", modified = now - 20L * 24L * 60L * 60L * 1000L)
        )
        val collections = AuroraHomeModel.collections(
            videos = videos,
            historyUris = setOf("c"),
            favoriteUris = emptySet(),
            nowMillis = now
        )

        val known = videos.map { it.uri }.toSet()
        assertTrue(collections.isNotEmpty())
        assertTrue(collections.all { it.videoUris.all { uri -> uri in known } })
        assertTrue(collections.any { it.id == "resume" })
        assertTrue(collections.any { it.id == "recent" })
        assertTrue(collections.any { it.id == "series" })
    }

    @Test
    fun `collections respect the limit`() {
        val now = 1_700_000_000_000L
        val videos = (1..5).map { index -> video("v$index", "Show S01E0$index.mkv", modified = now - index) }

        val collections = AuroraHomeModel.collections(
            videos = videos,
            historyUris = setOf("v1"),
            favoriteUris = emptySet(),
            nowMillis = now,
            limit = 2
        )

        assertEquals(2, collections.size)
    }

    @Test
    fun `empty collection input returns no collections`() {
        assertTrue(AuroraHomeModel.collections(emptyList(), emptySet(), emptySet(), 0L).isEmpty())
    }
}
