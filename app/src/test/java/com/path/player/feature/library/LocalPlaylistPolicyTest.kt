package com.path.player.feature.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPlaylistPolicyTest {
    private fun playlist(name: String = "Watch later", uris: List<String> = emptyList()) =
        LocalPlaylist("p1", name, uris, 10L, 10L)

    @Test fun normalizesWhitespaceAndRejectsEmptyNames() {
        assertEquals("Films", LocalPlaylistPolicy.normalizeName("  Films  "))
        assertThrows(IllegalArgumentException::class.java) { LocalPlaylistPolicy.normalizeName("  ") }
    }

    @Test fun rejectsOverlongAndControlCharacterNames() {
        assertThrows(IllegalArgumentException::class.java) { LocalPlaylistPolicy.normalizeName("x".repeat(49)) }
        assertThrows(IllegalArgumentException::class.java) { LocalPlaylistPolicy.normalizeName("Bad\nName") }
    }

    @Test fun createsPlaylistWithStableEmptyState() {
        val result = LocalPlaylistPolicy.create(emptyList(), "new-id", "  Movies ", 20L)
        assertEquals("Movies", result.name)
        assertTrue(result.videoUris.isEmpty())
        assertEquals(20L, result.createdAtMs)
    }

    @Test fun rejectsDuplicateNamesIgnoringCase() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.create(listOf(playlist("Films")), "p2", "films", 20L)
        }
    }

    @Test fun rejectsDuplicateOrBlankPlaylistIds() {
        val existing = listOf(playlist("Films"))
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.create(existing, "p1", "Other", 20L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.create(existing, " ", "Other", 20L)
        }
    }

    @Test fun renamePreservesIdentityAndContents() {
        val original = playlist(uris = listOf("content://one"))
        val renamed = LocalPlaylistPolicy.rename(listOf(original), "p1", "Favorites", 30L).single()
        assertEquals("p1", renamed.id)
        assertEquals(listOf("content://one"), renamed.videoUris)
        assertEquals("Favorites", renamed.name)
    }

    @Test fun addIsIdempotentAndPreservesOrder() {
        val original = playlist(uris = listOf("a", "b"))
        val unchanged = LocalPlaylistPolicy.addVideo(original, "a", 30L)
        val updated = LocalPlaylistPolicy.addVideo(original, "c", 30L)
        assertEquals(original, unchanged)
        assertEquals(listOf("a", "b", "c"), updated.videoUris)
    }

    @Test fun removeOnlyChangesMatchingEntry() {
        val original = playlist(uris = listOf("a", "b", "c"))
        assertEquals(listOf("a", "c"), LocalPlaylistPolicy.removeVideo(original, "b", 30L).videoUris)
        assertEquals(original, LocalPlaylistPolicy.removeVideo(original, "missing", 30L))
    }

    @Test fun moveReordersWithoutLosingEntries() {
        val result = LocalPlaylistPolicy.moveVideo(playlist(uris = listOf("a", "b", "c")), 0, 2, 30L)
        assertEquals(listOf("b", "c", "a"), result.videoUris)
    }

    @Test fun rejectsInvalidMoveAndBlankMediaIdentity() {
        val original = playlist(uris = listOf("a"))
        assertThrows(IllegalArgumentException::class.java) { LocalPlaylistPolicy.moveVideo(original, 0, 2, 30L) }
        assertThrows(IllegalArgumentException::class.java) { LocalPlaylistPolicy.addVideo(original, " ", 30L) }
    }

    @Test fun rejectsOversizedMediaIdentifiers() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.addVideo(playlist(), "x".repeat(LocalPlaylistPolicy.MAX_URI_LENGTH + 1), 30L)
        }
    }

    @Test fun playlistHasBoundedMaximumAndRejectsDuplicateItems() {
        val many = (0 until LocalPlaylistPolicy.MAX_PLAYLISTS).map { playlist("p$it") }
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.create(many, "extra", "Extra", 20L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylist("p2", "Duplicate", listOf("content://media/1", "content://media/1"), 10L, 10L)
        }
    }

    @Test fun playlistItemCountIsBounded() {
        val uris = (0 until LocalPlaylistPolicy.MAX_ITEMS_PER_PLAYLIST).map { "content://media/$it" }
        val full = playlist(uris = uris)
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.addVideo(full, "content://media/extra", 30L)
        }
    }

    @Test fun timestampsCannotMoveBeforeCreation() {
        val original = playlist()
        assertThrows(IllegalArgumentException::class.java) {
            LocalPlaylistPolicy.addVideo(original, "content://media/1", 9L)
        }
    }

    @Test fun wallClockRollbackNeverRegressesModificationTimestamp() {
        val previouslyEdited = playlist(uris = listOf("a", "b", "c")).copy(updatedAtMs = 50L)

        val renamed = LocalPlaylistPolicy.rename(listOf(previouslyEdited), "p1", "Renamed", 30L).single()
        val added = LocalPlaylistPolicy.addVideo(previouslyEdited, "d", 30L)
        val removed = LocalPlaylistPolicy.removeVideo(previouslyEdited, "b", 30L)
        val moved = LocalPlaylistPolicy.moveVideo(previouslyEdited, 0, 2, 30L)

        assertEquals(50L, renamed.updatedAtMs)
        assertEquals(50L, added.updatedAtMs)
        assertEquals(50L, removed.updatedAtMs)
        assertEquals(50L, moved.updatedAtMs)
    }

    @Test fun modificationTimestampAdvancesWhenClockIsAhead() {
        val updated = LocalPlaylistPolicy.addVideo(playlist(), "content://media/1", 40L)
        assertEquals(40L, updated.updatedAtMs)
    }
}
