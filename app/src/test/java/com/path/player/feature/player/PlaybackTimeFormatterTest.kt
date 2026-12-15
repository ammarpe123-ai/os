package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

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

    @Test
    fun keepsAsciiDigitsUnderPersianLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("fa"))
            assertEquals("02:05", formatPlaybackTime(125_000L))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
