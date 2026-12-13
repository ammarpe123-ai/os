package com.path.player.library

/** Small, deterministic paging policy for large in-memory library result sets. */
internal object LibraryResultPaging {
    const val PAGE_SIZE = 50

    fun visibleCount(totalCount: Int, requestedCount: Int): Int {
        require(totalCount >= 0) { "Total result count cannot be negative." }
        require(requestedCount >= 0) { "Requested result count cannot be negative." }
        return minOf(totalCount, requestedCount)
    }

    fun nextVisibleCount(currentCount: Int, totalCount: Int): Int {
        require(currentCount >= 0) { "Current result count cannot be negative." }
        require(totalCount >= 0) { "Total result count cannot be negative." }
        return minOf(totalCount, currentCount + PAGE_SIZE)
    }
}
