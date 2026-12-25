package com.path.player.ui.aurora2

import com.path.player.designsystem.OsDensity
import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaTitleParser
import com.path.player.ui.LibraryFilter
import com.path.player.ui.LibrarySort
import com.path.player.ui.SortDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraLibraryModelTest {

    private fun entry(uri: String, name: String) = ClassifiedLibraryVideo(
        video = LibraryVideo(uri = uri, displayName = name, sizeBytes = 1_000L, lastModified = 0L),
        parsed = MediaTitleParser.parse(name)
    )

    private val entries = listOf(
        entry("1", "Movie.mp4"),
        entry("2", "Show S01E01.mkv"),
        entry("3", "Show S01E02.mkv")
    )

    @Test
    fun `list layout is always one column`() {
        assertEquals(
            1,
            AuroraLibraryModel.columns(1000, OsDensity.COMFORTABLE, AuroraLibraryLayout.LIST)
        )
    }

    @Test
    fun `grid layout grows with width`() {
        val phone = AuroraLibraryModel.columns(400, OsDensity.COMFORTABLE, AuroraLibraryLayout.GRID)
        val tablet = AuroraLibraryModel.columns(1000, OsDensity.COMFORTABLE, AuroraLibraryLayout.GRID)
        assertTrue(phone >= 1)
        assertTrue(tablet > phone)
    }

    @Test
    fun `chips count each filter from real entries`() {
        val chips = AuroraLibraryModel.chips(
            entries = entries,
            favorites = setOf("1"),
            duplicateUris = setOf("1", "2")
        )

        assertEquals(entries.size, chips.first { it.filter == LibraryFilter.ALL }.count)
        assertEquals(1, chips.first { it.filter == LibraryFilter.MOVIES }.count)
        assertEquals(2, chips.first { it.filter == LibraryFilter.SERIES }.count)
        assertEquals(1, chips.first { it.filter == LibraryFilter.FAVORITES }.count)
        assertEquals(2, chips.first { it.filter == LibraryFilter.DUPLICATES }.count)
    }

    @Test
    fun `kind counts separate movies from episodes`() {
        val counts = AuroraLibraryModel.kindCounts(entries)
        assertEquals(1, counts.movies)
        assertEquals(2, counts.episodes)
    }

    @Test
    fun `presentation reports real result summary`() {
        val presentation = AuroraLibraryModel.presentation(
            totalCount = 3,
            resultCount = 1,
            entries = entries,
            query = "movie",
            sort = LibrarySort.NAME,
            direction = SortDirection.ASCENDING,
            layout = AuroraLibraryLayout.GRID,
            columns = 2,
            favorites = emptySet(),
            duplicateUris = emptySet(),
            selectedCount = 0,
            isScanning = false,
            isIndexLoading = false,
            selectionMode = false,
            deviceAccessGranted = true,
            hasFolderSelected = false
        )

        assertEquals("۱ نتیجه برای «movie»", presentation.resultSummary)
        assertEquals("نام", presentation.sortLabel)
        assertEquals("صعودی", presentation.directionLabel)
        assertNull(presentation.selectionSummary)
        assertTrue(presentation.showSearch)
    }

    @Test
    fun `selection summary appears only with a real selection`() {
        val presentation = AuroraLibraryModel.presentation(
            totalCount = 3,
            resultCount = 3,
            entries = entries,
            query = "",
            sort = LibrarySort.NEWEST,
            direction = SortDirection.DESCENDING,
            layout = AuroraLibraryLayout.LIST,
            columns = 1,
            favorites = emptySet(),
            duplicateUris = emptySet(),
            selectedCount = 2,
            isScanning = false,
            isIndexLoading = false,
            selectionMode = false,
            deviceAccessGranted = true,
            hasFolderSelected = false
        )

        assertEquals("۲ ویدیو انتخاب شده", presentation.selectionSummary)
        assertEquals("۳ ویدیو", presentation.resultSummary)
    }

    @Test
    fun `missing permission produces an actionable empty state`() {
        val presentation = AuroraLibraryModel.presentation(
            totalCount = 0,
            resultCount = 0,
            entries = emptyList(),
            query = "",
            sort = LibrarySort.NEWEST,
            direction = SortDirection.DESCENDING,
            layout = AuroraLibraryLayout.GRID,
            columns = 2,
            favorites = emptySet(),
            duplicateUris = emptySet(),
            selectedCount = 0,
            isScanning = false,
            isIndexLoading = false,
            selectionMode = false,
            deviceAccessGranted = false,
            hasFolderSelected = false
        )

        assertEquals("دسترسی به رسانه داده نشده", presentation.emptyTitle)
        assertNotNull(presentation.emptyAction)
        assertFalse(presentation.showSearch)
    }

    @Test
    fun `scanning state explains progress and offers no action`() {
        val presentation = AuroraLibraryModel.presentation(
            totalCount = 0,
            resultCount = 0,
            entries = emptyList(),
            query = "",
            sort = LibrarySort.NEWEST,
            direction = SortDirection.DESCENDING,
            layout = AuroraLibraryLayout.GRID,
            columns = 2,
            favorites = emptySet(),
            duplicateUris = emptySet(),
            selectedCount = 0,
            isScanning = true,
            isIndexLoading = false,
            selectionMode = false,
            deviceAccessGranted = true,
            hasFolderSelected = false
        )

        assertEquals("در حال آماده‌سازی کتابخانه", presentation.emptyTitle)
        assertNull(presentation.emptyAction)
    }

    @Test
    fun `no results copy mentions the query when present`() {
        assertTrue(AuroraLibraryModel.noResultsCopy("dune").contains("dune"))
        assertTrue(AuroraLibraryModel.noResultsCopy("").contains("فیلتر"))
    }

    private fun presentationOf(
        totalCount: Int,
        resultCount: Int,
        isScanning: Boolean = false,
        isIndexLoading: Boolean = false,
        selectionMode: Boolean = false,
        deviceAccessGranted: Boolean = true,
        hasFolderSelected: Boolean = false
    ) = AuroraLibraryModel.presentation(
        totalCount = totalCount,
        resultCount = resultCount,
        entries = entries,
        query = "",
        sort = LibrarySort.NEWEST,
        direction = SortDirection.DESCENDING,
        layout = AuroraLibraryLayout.GRID,
        columns = 2,
        favorites = emptySet(),
        duplicateUris = emptySet(),
        selectedCount = 0,
        isScanning = isScanning,
        isIndexLoading = isIndexLoading,
        selectionMode = selectionMode,
        deviceAccessGranted = deviceAccessGranted,
        hasFolderSelected = hasFolderSelected
    )

    @Test
    fun `duplicate chip counts the library before any filter is applied`() {
        val videos = listOf(
            LibraryVideo("content://a", "Movie.mkv", 1_000_000L, 0L),
            LibraryVideo("content://b", "Movie.mkv", 1_000_000L, 0L),
            LibraryVideo("content://c", "Other.mkv", 1_000_000L, 0L)
        )
        // The model derives duplicates from the library itself; it cannot be gated on the
        // active filter, which is what made the chip read zero until the filter was chosen.
        val duplicateUris = AuroraLibraryModel.duplicateUris(videos)
        val classified = videos.map { ClassifiedLibraryVideo(it, MediaTitleParser.parse(it.displayName)) }

        val chips = AuroraLibraryModel.chips(classified, favorites = emptySet(), duplicateUris = duplicateUris)

        assertEquals(setOf("content://a", "content://b"), duplicateUris)
        assertEquals(2, chips.first { it.filter == LibraryFilter.DUPLICATES }.count)
    }

    @Test
    fun `an empty library shows only the library empty state`() {
        val presentation = presentationOf(totalCount = 0, resultCount = 0)

        assertTrue(presentation.emptyStateVisible)
        assertFalse(presentation.noResultsVisible)
    }

    @Test
    fun `a filtered-out result does not stack a second empty state`() {
        val presentation = presentationOf(totalCount = 3, resultCount = 0)

        assertFalse(presentation.emptyStateVisible)
        assertTrue(presentation.noResultsVisible)
    }

    @Test
    fun `restoring the saved index suppresses the empty state`() {
        val presentation = presentationOf(totalCount = 0, resultCount = 0, isIndexLoading = true)

        assertFalse(presentation.emptyStateVisible)
        assertFalse(presentation.noResultsVisible)
    }

    @Test
    fun `bulk selection is reachable and its bar follows the mode`() {
        val idle = presentationOf(totalCount = 3, resultCount = 3)
        val active = presentationOf(totalCount = 3, resultCount = 3, selectionMode = true)
        val empty = presentationOf(totalCount = 0, resultCount = 0, selectionMode = true)

        assertTrue(idle.selectionToggleVisible)
        assertFalse(idle.selectionBarVisible)
        assertTrue(active.selectionBarVisible)
        assertFalse(empty.selectionToggleVisible)
        assertFalse(empty.selectionBarVisible)
    }

    @Test
    fun `empty state names its action with a typed kind instead of its label`() {
        val scanning = presentationOf(totalCount = 0, resultCount = 0, isScanning = true)
        assertEquals(AuroraLibraryEmptyAction.NONE, scanning.emptyActionKind)
        assertNull(scanning.emptyAction)

        val emptyLibrary = presentationOf(totalCount = 0, resultCount = 0)
        assertEquals(AuroraLibraryEmptyAction.SCAN_DEVICE, emptyLibrary.emptyActionKind)
        assertNotNull(emptyLibrary.emptyAction)

        val noPermission = presentationOf(
            totalCount = 0,
            resultCount = 0,
            deviceAccessGranted = false
        )
        assertEquals(AuroraLibraryEmptyAction.SCAN_DEVICE, noPermission.emptyActionKind)

        val emptyFolder = presentationOf(totalCount = 0, resultCount = 0, hasFolderSelected = true)
        assertEquals(AuroraLibraryEmptyAction.CHOOSE_FOLDER, emptyFolder.emptyActionKind)
    }
}
