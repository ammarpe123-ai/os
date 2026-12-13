package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackTimeFormatterTest {

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("02:05", formatPlaybackTime(125_000L))
    }

    @Test
    fun formatsHoursWhenDurationExceedsOneHour() {
        assertEquals("1:01:09", formatPlaybackTime(3_669_000L))
    }

    @Test
    fun clampsNegativeTimeToZero() {
        assertEquals("00:00", formatPlaybackTime(-1L))
    }
}
