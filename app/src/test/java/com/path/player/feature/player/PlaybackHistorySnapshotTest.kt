package com.path.player.feature.player

import com.path.player.core.model.ActiveMedia
import com.path.player.core.model.MediaLibraryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackHistorySnapshotTest {

    @Test
    fun createsHistoryWhenPlayerAndSelectedMediaMatch() {
        val media = ActiveMedia("content://media/video/42", "Sample.mp4")

        assertEquals(
            MediaLibraryEntry(
                uri = media.uri,
                displayName = media.displayName,
                lastPositionMs = 12_000L,
                durationMs = 60_000L
            ),
            PlaybackHistorySnapshot.create(media, media.uri, 12_000L, 60_000L)
        )
    }

    @Test
    fun rejectsOldPlayerItemAfterAnotherMediaWasSelected() {
        val selected = ActiveMedia("content://media/video/new", "New.mp4")

        assertNull(
            PlaybackHistorySnapshot.create(
                selected,
                "content://media/video/old",
                45_000L,
                90_000L
            )
        )
    }

    @Test
    fun rejectsMissingActiveMedia() {
        assertNull(PlaybackHistorySnapshot.create(null, "content://media/video/1", 1L, 2L))
    }

    @Test
    fun rejectsMissingPlayerMediaIdentity() {
        val media = ActiveMedia("content://media/video/1", "One.mp4")

        assertNull(PlaybackHistorySnapshot.create(media, null, 1L, 2L))
    }

    @Test
    fun normalizesNegativeProgressValues() {
        val media = ActiveMedia("content://media/video/1", "One.mp4")

        assertEquals(
            MediaLibraryEntry(media.uri, media.displayName, 0L, 0L),
            PlaybackHistorySnapshot.create(media, media.uri, -1L, -2L)
        )
    }
}
