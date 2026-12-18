package com.path.player.feature.player

import com.path.player.core.model.ActiveMedia
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.domain.library.MediaLibraryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackHistoryCoordinatorTest {

    private class FakeRepository : MediaLibraryRepository {
        private val entries = linkedMapOf<String, MediaLibraryEntry>()

        override fun all(): List<MediaLibraryEntry> = entries.values.toList()

        override fun upsert(entry: MediaLibraryEntry) {
            entries[entry.uri] = entry
        }

        override fun remove(uri: String) {
            entries.remove(uri)
        }

        override fun clear() {
            entries.clear()
        }
    }

    @Test
    fun savesOnlyWhenPlayerIdentityMatchesSelectedMedia() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val media = ActiveMedia("content://media/video/1", "One.mp4")

        assertTrue(coordinator.save(media, media.uri, 5_000L, 20_000L))
        assertEquals(media.uri, coordinator.load().single().uri)
        assertFalse(
            coordinator.save(
                ActiveMedia("content://media/video/2", "Two.mp4"),
                media.uri,
                8_000L,
                30_000L
            )
        )
        assertEquals(1, coordinator.load().size)
    }

    @Test
    fun vaultMediaIsNotWrittenToUnencryptedHistory() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val vault = ActiveMedia("osvault://private-item", "Private.mp4")

        assertFalse(coordinator.save(vault, vault.uri, 1_000L, 20_000L))
        assertTrue(repository.all().isEmpty())
    }

    @Test
    fun doesNotSaveWhenThereIsNoActiveMedia() {
        val coordinator = PlaybackHistoryCoordinator(FakeRepository())

        assertFalse(coordinator.save(null, "content://media/video/1", 1L, 2L))
        assertTrue(coordinator.load().isEmpty())
    }

    @Test
    fun removeDeletesOnlyRequestedEntryAndReturnsFreshList() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val first = ActiveMedia("content://media/video/1", "One.mp4")
        val second = ActiveMedia("content://media/video/2", "Two.mp4")
        coordinator.save(first, first.uri, 1L, 2L)
        coordinator.save(second, second.uri, 1L, 2L)

        val remaining = coordinator.remove(first.uri)

        assertEquals(listOf(second.uri), remaining.map { it.uri })
    }

    @Test
    fun clearEmptiesRepositoryAndReturnsEmptyList() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val media = ActiveMedia("content://media/video/1", "One.mp4")
        coordinator.save(media, media.uri, 1L, 2L)

        assertTrue(coordinator.clear().isEmpty())
        assertTrue(coordinator.load().isEmpty())
    }

    @Test
    fun loadReturnsRepositoryEntries() {
        val repository = FakeRepository()
        val expected = MediaLibraryEntry("content://media/video/1", "One.mp4", 10L, 20L)
        repository.upsert(expected)

        assertEquals(expected.uri, PlaybackHistoryCoordinator(repository).load().single().uri)
    }
    @Test
    fun entriesAreInitializedFromRepositoryAndUpdatedAfterSave() {
        val repository = FakeRepository()
        val media = ActiveMedia("content://media/video/1", "One.mp4")
        repository.upsert(MediaLibraryEntry(media.uri, media.displayName, 10L, 20L))

        val coordinator = PlaybackHistoryCoordinator(repository)
        assertEquals(listOf(media.uri), coordinator.entries.map { it.uri })

        val second = ActiveMedia("content://media/video/2", "Two.mp4")
        coordinator.save(second, second.uri, 30L, 40L)

        assertEquals(setOf(media.uri, second.uri), coordinator.entries.map { it.uri }.toSet())
    }

    @Test
    fun autosaveCanPersistWithoutPublishingUiState() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val media = ActiveMedia("content://media/video/1", "One.mp4")

        assertTrue(coordinator.save(media, media.uri, 5_000L, 20_000L, publishState = false))

        assertTrue(coordinator.entries.isEmpty())
        assertEquals(5_000L, repository.all().single().lastPositionMs)

        coordinator.load()
        assertEquals(listOf(media.uri), coordinator.entries.map { it.uri })
    }

    @Test
    fun removeAndClearUpdateOwnedState() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val first = ActiveMedia("content://media/video/1", "One.mp4")
        val second = ActiveMedia("content://media/video/2", "Two.mp4")
        coordinator.save(first, first.uri, 1L, 2L)
        coordinator.save(second, second.uri, 1L, 2L)

        coordinator.remove(first.uri)
        assertEquals(listOf(second.uri), coordinator.entries.map { it.uri })

        coordinator.clear()
        assertTrue(coordinator.entries.isEmpty())
    }

    @Test
    fun stalePlayerIdentityDoesNotMutatePublishedEntries() {
        val repository = FakeRepository()
        val coordinator = PlaybackHistoryCoordinator(repository)
        val current = ActiveMedia("content://media/video/current", "Current.mp4")
        coordinator.save(current, current.uri, 1_000L, 10_000L)
        val before = coordinator.entries

        val accepted = coordinator.save(
            activeMedia = ActiveMedia("content://media/video/next", "Next.mp4"),
            playerMediaUri = current.uri,
            positionMs = 8_000L,
            durationMs = 20_000L
        )

        assertFalse(accepted)
        assertEquals(before, coordinator.entries)
        assertEquals(listOf(current.uri), repository.all().map { it.uri })
    }

}
