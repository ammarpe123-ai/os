package com.path.player.feature.player

import com.path.player.core.model.MediaLibraryEntry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackTransitionHistoryPolicyTest {

    @Test
    fun `queue transition keeps an existing resume point`() {
        val existing = MediaLibraryEntry(
            uri = "content://media/video/1",
            displayName = "One.mp4",
            lastPositionMs = 42_000L,
            durationMs = 90_000L
        )

        assertFalse(PlaybackTransitionHistoryPolicy.shouldRecordBaseline(existing))
    }

    @Test
    fun `queue transition records a baseline for an unseen item`() {
        assertTrue(PlaybackTransitionHistoryPolicy.shouldRecordBaseline(null))
    }
}
