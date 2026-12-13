package com.path.player.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLibraryEntryTest {
    @Test
    fun createsEntryWithSafePlaybackDefaults() {
        val entry = MediaLibraryEntry(uri = "content://media/42", displayName = "Sample video")
        assertEquals(0L, entry.lastPositionMs)
        assertEquals(0L, entry.durationMs)
        assertTrue(entry.lastPlayedAt > 0L)
    }

    @Test
    fun preservesValidPlaybackMetadata() {
        val entry = MediaLibraryEntry(
            uri = "content://media/42",
            displayName = "Sample video",
            lastPositionMs = 12_500L,
            durationMs = 90_000L,
            lastPlayedAt = 123L
        )
        assertEquals(12_500L, entry.lastPositionMs)
        assertEquals(90_000L, entry.durationMs)
        assertEquals(123L, entry.lastPlayedAt)
    }

    @Test
    fun acceptsZeroTimestampForLegacyEntries() {
        val entry = MediaLibraryEntry(
            uri = "content://media/42",
            displayName = "Legacy video",
            lastPlayedAt = 0L
        )
        assertEquals(0L, entry.lastPlayedAt)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankMediaIdentity() {
        MediaLibraryEntry(uri = "  ", displayName = "Invalid")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativePlaybackPosition() {
        MediaLibraryEntry(uri = "content://media/42", displayName = "Invalid", lastPositionMs = -1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeDuration() {
        MediaLibraryEntry(uri = "content://media/42", displayName = "Invalid", durationMs = -1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeLastPlayedTimestamp() {
        MediaLibraryEntry(uri = "content://media/42", displayName = "Invalid", lastPlayedAt = -1L)
    }
}
