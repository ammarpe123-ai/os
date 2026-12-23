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

/**
 * Immutable, index-backed variant of [LibraryBrowseModel.apply].
 *
 * The normalized search text is computed once per library snapshot; a query folds only itself and
 * narrows candidates with character 3-gram postings before running the same contains/filter/sort
 * pipeline. Results are identical to [LibraryBrowseModel.apply] (parity-tested); the index only
 * avoids re-normalizing every item on each keystroke.
 */
internal class LibraryBrowseIndex private constructor(
    private val entries: List<ClassifiedLibraryVideo>,
    private val haystacks: List<String>,
    private val grams: GramIndex
) {
    val size: Int get() = entries.size

    fun apply(
        query: String,
        filter: LibraryFilter,
        sort: LibrarySort,
        direction: SortDirection,
        favorites: Set<String>,
        duplicateUris: Set<String> = emptySet()
    ): List<ClassifiedLibraryVideo> {
        val normalizedQuery = normalizeLibrarySearchText(query)
        val candidates =
            if (normalizedQuery.isBlank()) entries.indices.toList()
            else grams.candidates(normalizedQuery)
        val matching = candidates.mapNotNull { index ->
            if (!haystacks[index].contains(normalizedQuery)) return@mapNotNull null
            val entry = entries[index]
            if (!LibraryBrowseModel.matchesFilter(entry, filter, favorites, duplicateUris)) return@mapNotNull null
            entry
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

    companion object {
        fun build(entries: List<ClassifiedLibraryVideo>): LibraryBrowseIndex {
            val snapshot = entries.toList()
            val haystacks = snapshot.map {
                normalizeLibrarySearchText("${it.video.displayName} ${it.parsed.title}")
            }
            return LibraryBrowseIndex(snapshot, haystacks, GramIndex(haystacks))
        }
    }

    private class GramIndex(haystacks: List<String>) {
        private val allIndices = IntArray(haystacks.size) { it }
        private val postings: Map<String, IntArray> = buildMap {
            val lists = HashMap<String, MutableList<Int>>()
            haystacks.forEachIndexed { index, text ->
                for (i in 0..text.length - 3) {
                    lists.getOrPut(text.substring(i, i + 3)) { ArrayList() }.add(index)
                }
            }
            lists.forEach { (gram, list) -> put(gram, list.distinct().toIntArray()) }
        }

        fun candidates(normalizedQuery: String): List<Int> {
            if (normalizedQuery.length < 3) return allIndices.toList()
            var result: IntArray? = null
            for (i in 0..normalizedQuery.length - 3) {
                val posting = postings[normalizedQuery.substring(i, i + 3)] ?: return emptyList()
                result = if (result == null) posting else intersect(result, posting)
                if (result.isEmpty()) return emptyList()
            }
            return result?.toList() ?: emptyList()
        }

        private fun intersect(a: IntArray, b: IntArray): IntArray {
            val out = ArrayList<Int>(minOf(a.size, b.size))
            var i = 0
            var j = 0
            while (i < a.size && j < b.size) {
                when {
                    a[i] < b[j] -> i++
                    a[i] > b[j] -> j++
                    else -> {
                        out.add(a[i]); i++; j++
                    }
                }
            }
            return out.toIntArray()
        }
    }
}

internal fun LibraryBrowseModel.index(entries: List<ClassifiedLibraryVideo>): LibraryBrowseIndex =
    LibraryBrowseIndex.build(entries)
