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
}
