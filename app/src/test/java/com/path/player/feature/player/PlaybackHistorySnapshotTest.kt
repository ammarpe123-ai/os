package com.path.player.feature.player

import com.path.player.core.model.ActiveMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackHistorySnapshotTest {

    @Test
    fun createsHistoryWhenPlayerAndSelectedMediaMatch() {
        val media = ActiveMedia("content://media/video/42", "Sample.mp4")

        val snapshot = PlaybackHistorySnapshot.create(media, media.uri, 12_000L, 60_000L)

        assertNotNull(snapshot)
        assertEquals(media.uri, snapshot!!.uri)
        assertEquals(media.displayName, snapshot.displayName)
        assertEquals(12_000L, snapshot.lastPositionMs)
        assertEquals(60_000L, snapshot.durationMs)
        assertTrue(snapshot.lastPlayedAt > 0L)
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
    fun matchesPlayerUriWithDifferentFragmentAndSchemeCase() {
        val media = ActiveMedia("content://media/video/42", "Sample.mp4")

        val snapshot = PlaybackHistorySnapshot.create(
            media,
            "CONTENT://media/video/42#t=12",
            12_000L,
            60_000L
        )

        assertNotNull(snapshot)
        assertEquals(media.uri, snapshot!!.uri)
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

        val snapshot = PlaybackHistorySnapshot.create(media, media.uri, -1L, -2L)

        assertNotNull(snapshot)
        assertEquals(0L, snapshot!!.lastPositionMs)
        assertEquals(0L, snapshot.durationMs)
    }
}
