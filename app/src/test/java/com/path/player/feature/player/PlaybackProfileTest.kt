package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackProfileTest {
    @Test
    fun `learning profile uses a short seek step`() {
        assertEquals(5_000L, PlaybackProfilePolicy.seekStepMs(PlaybackProfile.LEARNING))
        assertEquals(10_000L, PlaybackProfilePolicy.seekStepMs(PlaybackProfile.MOVIE))
    }

    @Test
    fun `selecting a profile applies its recommended speed`() {
        assertEquals(0.75f, PlaybackProfilePolicy.speedOnSelect(PlaybackProfile.LEARNING, 1.5f))
        assertEquals(1f, PlaybackProfilePolicy.speedOnSelect(PlaybackProfile.MOVIE, 1.5f))
    }

    @Test
    fun `custom profile never overrides the current speed`() {
        assertEquals(1.25f, PlaybackProfilePolicy.speedOnSelect(PlaybackProfile.CUSTOM, 1.25f))
        assertEquals(1.25f, PlaybackProfilePolicy.speedOnOpen(PlaybackProfile.CUSTOM, 1.25f))
    }

    @Test
    fun `opening media applies the profile speed`() {
        assertEquals(0.75f, PlaybackProfilePolicy.speedOnOpen(PlaybackProfile.LEARNING, 1f))
        assertEquals(1f, PlaybackProfilePolicy.speedOnOpen(PlaybackProfile.SERIES, 2f))
    }

    @Test
    fun `storage values round-trip and unknown values fall back to movie`() {
        PlaybackProfile.entries.forEach { profile ->
            assertEquals(profile, PlaybackProfile.fromStorage(profile.storageValue))
        }
        assertEquals(PlaybackProfile.MOVIE, PlaybackProfile.fromStorage("documentary"))
        assertEquals(PlaybackProfile.MOVIE, PlaybackProfile.fromStorage(null))
    }
}
