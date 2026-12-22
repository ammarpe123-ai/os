package com.path.player.ui

import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.MediaKind
import com.path.player.library.normalizeLibrarySearchText

internal enum class LibraryFilter(val label: String) {
    ALL("همه"),
    MOVIES("فیلم‌ها"),
    SERIES("سریال‌ها"),
    FAVORITES("علاقه‌مندی‌ها"),
    DUPLICATES("تکراری‌ها")
}

internal enum class LibrarySort(val label: String) {
    NEWEST("جدیدترین"),
    NAME("نام"),
    SIZE("حجم")
}

internal enum class SortDirection(val label: String) {
    ASCENDING("صعودی"),
    DESCENDING("نزولی")
}

/**
 * Pure browse pipeline behind the library screen. Kept out of Compose so search, filtering,
 * sorting and selection semantics can be unit-tested.
 */
internal object LibraryBrowseModel {
    fun apply(
        entries: List<ClassifiedLibraryVideo>,
        query: String,
        filter: LibraryFilter,
        sort: LibrarySort,
        direction: SortDirection,
        favorites: Set<String>,
        duplicateUris: Set<String> = emptySet()
    ): List<ClassifiedLibraryVideo> {
        val normalizedQuery = normalizeLibrarySearchText(query)
        val matching = entries.filter { entry ->
            val text = normalizeLibrarySearchText("${entry.video.displayName} ${entry.parsed.title}")
            (normalizedQuery.isBlank() || text.contains(normalizedQuery)) &&
                matchesFilter(entry, filter, favorites, duplicateUris)
        }
        val sorted = when (sort) {
            LibrarySort.NAME -> matching.sortedWith(
                compareBy<ClassifiedLibraryVideo> {
                    it.parsed.title.lowercase(java.util.Locale.ROOT)
                }.thenBy { it.video.uri }
            )
            LibrarySort.SIZE -> matching.sortedWith(
                compareBy<ClassifiedLibraryVideo> { it.video.sizeBytes }.thenBy { it.video.uri }
            )
            LibrarySort.NEWEST -> matching.sortedWith(
                compareBy<ClassifiedLibraryVideo> { it.video.lastModified }.thenBy { it.video.uri }
            )
        }
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    fun matchesFilter(
        entry: ClassifiedLibraryVideo,
        filter: LibraryFilter,
        favorites: Set<String>,
        duplicateUris: Set<String> = emptySet()
    ): Boolean = when (filter) {
        LibraryFilter.ALL -> true
        LibraryFilter.MOVIES -> entry.parsed.kind == MediaKind.MOVIE
        LibraryFilter.SERIES -> entry.parsed.kind == MediaKind.SERIES_EPISODE
        LibraryFilter.FAVORITES -> entry.video.uri in favorites
        LibraryFilter.DUPLICATES -> entry.video.uri in duplicateUris
    }

    fun toggleSelection(selected: Set<String>, uri: String): Set<String> =
        if (uri in selected) selected - uri else selected + uri

    /**
     * Drops URIs that are no longer in the library. A rescan or a deleted file must never let a
     * bulk favourite/playlist action carry a stale URI out of the screen.
     */
    fun pruneSelection(selected: Set<String>, available: Set<String>): Set<String> =
        if (selected.isEmpty()) selected else selected.intersect(available)
}
