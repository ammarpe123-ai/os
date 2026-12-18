package com.path.player.library

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaLibraryIndexTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var index: MediaLibraryIndex

    @Before
    fun setUp() {
        context.deleteDatabase("os_media_library_index.db")
        index = MediaLibraryIndex(context)
    }

    @After
    fun tearDown() {
        index.close()
        context.deleteDatabase("os_media_library_index.db")
    }

    private fun video(uri: String, name: String = uri, modified: Long = 1L) =
        LibraryVideo(uri, name, 512L, modified)

    private fun persistFull(videos: List<LibraryVideo>) {
        val generation = index.beginScanGeneration()
        assertTrue(
            index.persistScanResult(
                videos = videos,
                accessScope = MediaAccessScope.FULL,
                generation = generation,
                tokens = emptyList(),
                fullSnapshotAuthoritative = true
            )
        )
    }

    @Test
    fun fullSnapshotIsDurableAndReplacesPreviousRows() {
        persistFull(listOf(video("a"), video("b")))
        persistFull(listOf(video("b", "updated", 2L)))

        val restored = MediaLibraryIndex(context).use { it.loadSnapshot() }
        assertEquals(listOf("b"), restored.map { it.uri })
        assertEquals("updated", restored.single().displayName)
    }

    @Test
    fun partialSnapshotUpsertsWithoutDeletingUnseenRows() {
        persistFull(listOf(video("hidden"), video("visible", "old")))
        val generation = index.beginScanGeneration()
        assertTrue(
            index.persistScanResult(
                videos = listOf(video("visible", "new", 3L), video("added")),
                accessScope = MediaAccessScope.PARTIAL,
                generation = generation,
                tokens = null,
                fullSnapshotAuthoritative = false
            )
        )

        val restored = index.loadSnapshot()
        assertEquals(setOf("hidden", "visible", "added"), restored.map { it.uri }.toSet())
        assertEquals("new", restored.first { it.uri == "visible" }.displayName)
    }

    @Test
    fun unavailableSnapshotDoesNotMutateDatabase() {
        persistFull(listOf(video("initial")))
        val generation = index.beginScanGeneration()
        assertFalse(
            index.persistScanResult(
                videos = emptyList(),
                accessScope = MediaAccessScope.UNAVAILABLE,
                generation = generation,
                tokens = null,
                fullSnapshotAuthoritative = false
            )
        )

        assertEquals(listOf("initial"), index.loadSnapshot().map { it.uri })
    }

    @Test
    fun successfulEmptyFullScanIsRememberedAcrossRestarts() {
        assertFalse(index.hasSuccessfulFullSnapshot())

        persistFull(emptyList())

        assertTrue(index.hasSuccessfulFullSnapshot())
        MediaLibraryIndex(context).use { restored ->
            assertTrue(restored.hasSuccessfulFullSnapshot())
            assertEquals(emptyList<LibraryVideo>(), restored.loadSnapshot())
        }
    }

    @Test
    fun partialSnapshotDoesNotBecomeAnAuthoritativeFullScan() {
        val generation = index.beginScanGeneration()
        assertTrue(
            index.persistScanResult(
                videos = listOf(video("visible")),
                accessScope = MediaAccessScope.PARTIAL,
                generation = generation,
                tokens = emptyList(),
                fullSnapshotAuthoritative = false
            )
        )

        assertFalse(index.hasSuccessfulFullSnapshot())
    }

    @Test
    fun anOlderGenerationCannotOverwriteANewerSnapshot() {
        val older = index.beginScanGeneration()
        val newer = index.beginScanGeneration()
        assertTrue(
            index.persistScanResult(
                videos = listOf(video("newer")),
                accessScope = MediaAccessScope.FULL,
                generation = newer,
                tokens = emptyList(),
                fullSnapshotAuthoritative = true
            )
        )
        assertFalse(
            index.persistScanResult(
                videos = listOf(video("older")),
                accessScope = MediaAccessScope.FULL,
                generation = older,
                tokens = emptyList(),
                fullSnapshotAuthoritative = true
            )
        )

        assertEquals(listOf("newer"), index.loadSnapshot().map { it.uri })
    }

}
