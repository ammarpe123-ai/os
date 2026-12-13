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

    @Test
    fun fullSnapshotIsDurableAndReplacesPreviousRows() {
        index.persistSnapshot(listOf(video("a"), video("b")), MediaAccessScope.FULL)
        index.persistSnapshot(listOf(video("b", "updated", 2L)), MediaAccessScope.FULL)

        val restored = MediaLibraryIndex(context).use { it.loadSnapshot() }
        assertEquals(listOf("b"), restored.map { it.uri })
        assertEquals("updated", restored.single().displayName)
    }

    @Test
    fun partialSnapshotUpsertsWithoutDeletingUnseenRows() {
        index.persistSnapshot(listOf(video("hidden"), video("visible", "old")), MediaAccessScope.FULL)
        index.persistSnapshot(listOf(video("visible", "new", 3L), video("added")), MediaAccessScope.PARTIAL)

        val restored = index.loadSnapshot()
        assertEquals(setOf("hidden", "visible", "added"), restored.map { it.uri }.toSet())
        assertEquals("new", restored.first { it.uri == "visible" }.displayName)
    }

    @Test
    fun unavailableSnapshotDoesNotMutateDatabase() {
        index.persistSnapshot(listOf(video("initial")), MediaAccessScope.FULL)
        index.persistSnapshot(emptyList(), MediaAccessScope.UNAVAILABLE)

        assertEquals(listOf("initial"), index.loadSnapshot().map { it.uri })
    }
    @Test
    fun successfulEmptyFullScanIsRememberedAcrossRestarts() {
        assertFalse(index.hasSuccessfulFullSnapshot())

        index.persistSnapshot(emptyList(), MediaAccessScope.FULL)
        index.persistFullSyncTokens(emptyList())

        assertTrue(index.hasSuccessfulFullSnapshot())
        MediaLibraryIndex(context).use { restored ->
            assertTrue(restored.hasSuccessfulFullSnapshot())
            assertEquals(emptyList<LibraryVideo>(), restored.loadSnapshot())
        }
    }

    @Test
    fun partialSnapshotDoesNotBecomeAnAuthoritativeFullScan() {
        index.persistSnapshot(listOf(video("visible")), MediaAccessScope.PARTIAL)
        index.persistFullSyncTokens(emptyList(), fullSnapshotAuthoritative = false)

        assertFalse(index.hasSuccessfulFullSnapshot())
    }

}
