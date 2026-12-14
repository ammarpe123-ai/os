package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackResumePolicyTest {
    @Test
    fun completedPlaybackRestartsFromZero() {
        assertEquals(0L, PlaybackResumePolicy.positionForHistory(98_000L, playbackEnded = true))
    }

    @Test
    fun activePlaybackKeepsLastPosition() {
        assertEquals(42_500L, PlaybackResumePolicy.positionForHistory(42_500L, playbackEnded = false))
    }

    @Test
    fun negativePositionIsClampedToZero() {
        assertEquals(0L, PlaybackResumePolicy.positionForHistory(-1L, playbackEnded = false))
    }

    @Test
    fun zeroPositionRemainsZeroForActivePlayback() {
        assertEquals(0L, PlaybackResumePolicy.positionForHistory(0L, playbackEnded = false))
    }

    @Test
    fun largePositionIsNotSilentlyTruncated() {
        assertEquals(Long.MAX_VALUE, PlaybackResumePolicy.positionForHistory(Long.MAX_VALUE, playbackEnded = false))
    }

    @Test
    fun explicitResumePositionTakesPriority() {
        assertEquals(75_000L, PlaybackResumePolicy.initialPosition(75_000L, 12_000L, isSameMedia = true))
    }

    @Test
    fun negativeExplicitResumePositionIsClamped() {
        assertEquals(0L, PlaybackResumePolicy.initialPosition(-5L, 12_000L, isSameMedia = false))
    }

    @Test
    fun sameMediaKeepsCurrentPositionWhenNoExplicitResumeExists() {
        assertEquals(12_000L, PlaybackResumePolicy.initialPosition(null, 12_000L, isSameMedia = true))
    }

    @Test
    fun differentMediaStartsAtZeroWhenNoResumeExists() {
        assertEquals(0L, PlaybackResumePolicy.initialPosition(null, 12_000L, isSameMedia = false))
    }

    @Test
    fun negativeCurrentPositionIsClamped() {
        assertEquals(0L, PlaybackResumePolicy.initialPosition(null, -5L, isSameMedia = true))
    }

    @Test
    fun smartResumeRestartsWhenSavedPositionIsInTheTail() {
        // 9:50 of a 10:00 video: resuming here would drop the viewer on the credits.
        assertEquals(0L, PlaybackResumePolicy.smartResumePosition(590_000L, 600_000L))
    }

    @Test
    fun smartResumeRestartsWithinTheLastFivePercent() {
        // 4:48 of a 5:00 video is past 95%, even though it is more than 15 s from the end.
        assertEquals(0L, PlaybackResumePolicy.smartResumePosition(288_000L, 300_000L))
    }

    @Test
    fun smartResumeKeepsAnOrdinaryMidVideoPosition() {
        assertEquals(120_000L, PlaybackResumePolicy.smartResumePosition(120_000L, 600_000L))
    }

    @Test
    fun smartResumeKeepsPositionWhenDurationIsUnknown() {
        assertEquals(42_000L, PlaybackResumePolicy.smartResumePosition(42_000L, 0L))
    }

    @Test
    fun smartResumeClampsNegativePosition() {
        assertEquals(0L, PlaybackResumePolicy.smartResumePosition(-1L, 600_000L))
    }
}
