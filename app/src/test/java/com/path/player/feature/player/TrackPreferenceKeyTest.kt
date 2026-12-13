package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackPreferenceKeyTest {

    @Test
    fun preferenceKeyIsStableForSameMediaAndTrackType() {
        val first = trackPreferenceKey("content://media/example/video.mp4", 2)
        val second = trackPreferenceKey("content://media/example/video.mp4", 2)

        assertEquals(first, second)
    }

    @Test
    fun preferenceKeySeparatesTrackTypes() {
        val audio = trackPreferenceKey("content://media/example/video.mp4", 1)
        val text = trackPreferenceKey("content://media/example/video.mp4", 3)

        assertNotEquals(audio, text)
    }

    @Test
    fun preferenceKeyDoesNotExposeRawMediaUri() {
        val uri = "content://media/private/example-video.mp4"
        val key = trackPreferenceKey(uri, 2)

        assertFalse(key.contains(uri))
        assertFalse(key.contains("private"))
    }

    @Test
    fun subtitleDisabledKeyUsesDedicatedNamespaceAndStableDigest() {
        val uri = "content://media/example/video.mp4"
        val key = trackPreferenceDisabledKey(uri)

        assertEquals(key, trackPreferenceDisabledKey(uri))
        assertTrue(key.startsWith("track.subtitles.disabled."))
        assertFalse(key.contains(uri))
    }
}
