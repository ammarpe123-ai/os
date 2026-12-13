package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryResultPagingTest {
    @Test
    fun firstPageIsBoundedToFiftyItems() {
        assertEquals(50, LibraryResultPaging.visibleCount(137, LibraryResultPaging.PAGE_SIZE))
    }

    @Test
    fun smallLibraryShowsEveryResult() {
        assertEquals(12, LibraryResultPaging.visibleCount(12, LibraryResultPaging.PAGE_SIZE))
    }

    @Test
    fun nextPageAddsAtMostFiftyItems() {
        assertEquals(100, LibraryResultPaging.nextVisibleCount(50, 137))
    }

    @Test
    fun finalPageStopsAtTotalCount() {
        assertEquals(137, LibraryResultPaging.nextVisibleCount(100, 137))
    }

    @Test
    fun emptyLibraryHasZeroVisibleItems() {
        assertEquals(0, LibraryResultPaging.visibleCount(0, LibraryResultPaging.PAGE_SIZE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeTotalIsRejected() {
        LibraryResultPaging.visibleCount(-1, 50)
    }
}
