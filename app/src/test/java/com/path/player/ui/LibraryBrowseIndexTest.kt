package com.path.player.ui

import com.path.player.library.ClassifiedLibraryVideo
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaTitleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryBrowseIndexTest {
    private fun entry(uri: String, name: String, size: Long = 1_000L, modified: Long = 0L): ClassifiedLibraryVideo =
        ClassifiedLibraryVideo(
            LibraryVideo(uri = uri, displayName = name, sizeBytes = size, lastModified = modified),
            MediaTitleParser.parse(name)
        )

    private val entries = listOf(
        entry("u1", "Zebra Movie", size = 500, modified = 10),
        entry("u2", "Alpha S01E02", size = 900, modified = 30),
        entry("u3", "Middle Film", size = 700, modified = 20),
        entry("u4", "سریال كوچك", size = 600, modified = 40),
        entry("u5", "Alpha S01E03", size = 800, modified = 50)
    )

    @Test
    fun `indexed browse matches the reference for every query filter and sort`() {
        val index = LibraryBrowseModel.index(entries)
        val queries = listOf("", "   ", "alpha", "ALPHA", "zebra", "سریال کوچک", "سريال كوچك", "film", "zzz", "a", "S01")
        val favorites = setOf("u2", "u4")
        val duplicates = setOf("u1", "u3")
        for (query in queries) {
            for (filter in LibraryFilter.entries) {
                for (sort in LibrarySort.entries) {
                    for (direction in SortDirection.entries) {
                        val expected = LibraryBrowseModel.apply(
                            entries, query, filter, sort, direction, favorites, duplicates
                        )
                        val actual = index.apply(query, filter, sort, direction, favorites, duplicates)
                        assertEquals(
                            "q='$query' filter=$filter sort=$sort dir=$direction",
                            expected.map { it.video.uri },
                            actual.map { it.video.uri }
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `index is immutable against later list mutation`() {
        val mutable = entries.toMutableList()
        val index = LibraryBrowseModel.index(mutable)
        mutable.add(entry("u6", "Late Arrival"))

        assertEquals(entries.size, index.size)
        assertTrue(
            index.apply("late", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()).isEmpty()
        )
        assertEquals(
            1,
            index.apply("zebra", LibraryFilter.ALL, LibrarySort.NAME, SortDirection.ASCENDING, emptySet()).size
        )
    }

    @Test
    fun `short query falls back to full verification`() {
        val index = LibraryBrowseModel.index(entries)
        assertEquals(
            listOf("u2", "u5"),
            index.apply("al", LibraryFilter.SERIES, LibrarySort.NAME, SortDirection.ASCENDING, emptySet())
                .map { it.video.uri }
        )
    }
}
