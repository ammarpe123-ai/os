package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleDelayPreferenceKeyTest {
    @Test fun sameMediaAndSubtitleProduceStableKey() {
        assertEquals(
            SubtitleDelayPreferenceKey.forPair("content://media/1", "content://subs/1"),
            SubtitleDelayPreferenceKey.forPair("content://media/1", "content://subs/1")
        )
    }

    @Test fun differentMediaOrSubtitleProduceDifferentKeys() {
        val original = SubtitleDelayPreferenceKey.forPair("content://media/1", "content://subs/1")
        assertNotEquals(original, SubtitleDelayPreferenceKey.forPair("content://media/2", "content://subs/1"))
        assertNotEquals(original, SubtitleDelayPreferenceKey.forPair("content://media/1", "content://subs/2"))
    }

    @Test fun preferenceKeyDoesNotExposeRawUris() {
        val media = "content://private/media"
        val subtitle = "content://private/subtitle"
        val key = SubtitleDelayPreferenceKey.forPair(media, subtitle)
        assertFalse(key.contains(media))
        assertFalse(key.contains(subtitle))
        assertTrue(key.startsWith("subtitle.delay."))
    }

    @Test fun nudgingAtTheEdgeNeverLeavesTheRange() {
        assertEquals(SubtitleDelayPolicy.MIN_OFFSET_MS, SubtitleDelayPolicy.step(SubtitleDelayPolicy.MIN_OFFSET_MS, -250))
        assertEquals(SubtitleDelayPolicy.MAX_OFFSET_MS, SubtitleDelayPolicy.step(SubtitleDelayPolicy.MAX_OFFSET_MS, 250))
        // The buttons stay enabled one step inside the edge, so this is the reachable case.
        assertEquals(SubtitleDelayPolicy.MIN_OFFSET_MS, SubtitleDelayPolicy.step(SubtitleDelayPolicy.MIN_OFFSET_MS + 100, -250))
        assertEquals(SubtitleDelayPolicy.MAX_OFFSET_MS, SubtitleDelayPolicy.step(SubtitleDelayPolicy.MAX_OFFSET_MS - 100, 250))
        assertEquals(-250, SubtitleDelayPolicy.step(0, -250))
    }

    @Test fun delayIsClampedToSupportedRange() {
        assertEquals(SubtitleDelayPolicy.MIN_OFFSET_MS, SubtitleDelayPolicy.normalize(Int.MIN_VALUE))
        assertEquals(SubtitleDelayPolicy.MAX_OFFSET_MS, SubtitleDelayPolicy.normalize(Int.MAX_VALUE))
        assertEquals(-250, SubtitleDelayPolicy.normalize(-250))
        assertEquals(0, SubtitleDelayPolicy.normalize(0))
    }
}
