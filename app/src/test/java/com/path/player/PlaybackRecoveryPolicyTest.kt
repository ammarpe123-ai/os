package com.path.player

import com.path.player.feature.player.PlaybackRecoveryPolicy

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRecoveryPolicyTest {
    @Test
    fun transientNetworkFailureAllowsOneRetry() {
        assertTrue(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                0
            )
        )
    }

    @Test
    fun decoderResourceFailureAllowsOneRetry() {
        assertTrue(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
                0
            )
        )
    }

    @Test
    fun retryLimitPreventsRepeatedAttempts() {
        assertFalse(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackRecoveryPolicy.MAX_ATTEMPTS_PER_MEDIA
            )
        )
    }

    @Test
    fun negativeAttemptCountIsRejected() {
        assertFalse(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_TIMEOUT,
                -1
            )
        )
    }

    @Test
    fun permanentFileAndFormatFailuresAreNotRetried() {
        assertFalse(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                0
            )
        )
        assertFalse(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                0
            )
        )
        assertFalse(
            PlaybackRecoveryPolicy.canRetry(
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                0
            )
        )
    }
    @Test
    fun recoveryPlanClampsPositionToMediaDuration() {
        val plan = PlaybackRecoveryPolicy.createPlan(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            attemptsForCurrentMedia = 0,
            positionMs = 900L,
            durationMs = 600L,
            resumePlayback = true
        )
        val validPlan = requireNotNull(plan)
        assertTrue(validPlan.resumePositionMs == 600L)
        assertTrue(validPlan.nextAttempt == 1)
        assertTrue(validPlan.resumePlayback)
    }

    @Test
    fun recoveryPlanNormalizesNegativePositionAndUnknownDuration() {
        val plan = PlaybackRecoveryPolicy.createPlan(
            errorCode = PlaybackException.ERROR_CODE_TIMEOUT,
            attemptsForCurrentMedia = 0,
            positionMs = -5L,
            durationMs = 0L,
            resumePlayback = false
        )
        val validPlan = requireNotNull(plan)
        assertTrue(validPlan.resumePositionMs == 0L)
        assertFalse(validPlan.resumePlayback)
    }

    @Test
    fun recoveryPlanIsUnavailableForPermanentErrorsOrExhaustedAttempts() {
        assertTrue(
            PlaybackRecoveryPolicy.createPlan(
                errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                attemptsForCurrentMedia = 0,
                positionMs = 0L,
                durationMs = 100L,
                resumePlayback = true
            ) == null
        )
        assertTrue(
            PlaybackRecoveryPolicy.createPlan(
                errorCode = PlaybackException.ERROR_CODE_TIMEOUT,
                attemptsForCurrentMedia = PlaybackRecoveryPolicy.MAX_ATTEMPTS_PER_MEDIA,
                positionMs = 0L,
                durationMs = 100L,
                resumePlayback = true
            ) == null
        )
    }

}
