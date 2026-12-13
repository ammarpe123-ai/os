package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaLibraryReconcilerTest {
    private fun video(uri: String, name: String = uri, modified: Long = 1L) =
        LibraryVideo(uri, name, 100L, modified)

    @Test
    fun fullAccessRemovesItemsMissingFromAuthoritativeSnapshot() {
        val result = MediaLibraryReconciler.reconcile(
            previous = listOf(video("a"), video("b")),
            discovered = listOf(video("b", "updated", 2L), video("c")),
            accessScope = MediaAccessScope.FULL
        )

        assertEquals(listOf("b", "c"), result.map { it.uri })
        assertEquals("updated", result.first().displayName)
    }

    @Test
    fun partialAccessRetainsUnselectedItemsAndUpdatesVisibleOnes() {
        val result = MediaLibraryReconciler.reconcile(
            previous = listOf(video("hidden"), video("visible", "old")),
            discovered = listOf(video("visible", "new", 3L), video("new")),
            accessScope = MediaAccessScope.PARTIAL
        )

        assertEquals(setOf("hidden", "visible", "new"), result.map { it.uri }.toSet())
        assertEquals("new", result.first { it.uri == "visible" }.displayName)
    }

    @Test
    fun unavailableAccessNeverMutatesTheSnapshot() {
        val previous = listOf(video("a"), video("b"))
        val result = MediaLibraryReconciler.reconcile(
            previous = previous,
            discovered = emptyList(),
            accessScope = MediaAccessScope.UNAVAILABLE
        )

        assertEquals(previous, result)
    }

    @Test
    fun duplicateDiscoveredUrisAreCollapsed() {
        val result = MediaLibraryReconciler.reconcile(
            previous = emptyList(),
            discovered = listOf(video("a", "old", 1L), video("a", "new", 2L)),
            accessScope = MediaAccessScope.FULL
        )

        assertEquals(1, result.size)
        assertEquals("new", result.single().displayName)
    }
    @Test
    fun accessBecomingFullDuringPartialScanDoesNotPromotePartialResults() {
        assertEquals(
            MediaAccessScope.PARTIAL,
            MediaLibraryReconciler.resolveAccessScope(
                initialScope = MediaAccessScope.PARTIAL,
                currentScope = MediaAccessScope.FULL,
                volumeTopologyChanged = false
            )
        )
    }

    @Test
    fun accessBecomingPartialDuringFullScanIsNonAuthoritative() {
        assertEquals(
            MediaAccessScope.PARTIAL,
            MediaLibraryReconciler.resolveAccessScope(
                initialScope = MediaAccessScope.FULL,
                currentScope = MediaAccessScope.PARTIAL,
                volumeTopologyChanged = false
            )
        )
    }

    @Test
    fun changedVolumeTopologyIsNonAuthoritativeEvenWithFullAccess() {
        assertEquals(
            MediaAccessScope.PARTIAL,
            MediaLibraryReconciler.resolveAccessScope(
                initialScope = MediaAccessScope.FULL,
                currentScope = MediaAccessScope.FULL,
                volumeTopologyChanged = true
            )
        )
    }

    @Test
    fun unchangedFullAccessRemainsAuthoritative() {
        assertEquals(
            MediaAccessScope.FULL,
            MediaLibraryReconciler.resolveAccessScope(
                initialScope = MediaAccessScope.FULL,
                currentScope = MediaAccessScope.FULL,
                volumeTopologyChanged = false
            )
        )
    }

}
