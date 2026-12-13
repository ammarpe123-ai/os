package com.path.player.feature.player

import androidx.media3.common.PlaybackException

/**
 * Allows one explicit user-triggered retry for failures that may be transient.
 * Permanent input/permission/format failures are deliberately excluded.
 */
object PlaybackRecoveryPolicy {
    const val MAX_ATTEMPTS_PER_MEDIA = 1

    fun createPlan(
        errorCode: Int,
        attemptsForCurrentMedia: Int,
        positionMs: Long,
        durationMs: Long,
        resumePlayback: Boolean
    ): PlaybackRecoveryPlan? {
        if (!canRetry(errorCode, attemptsForCurrentMedia)) return null
        val duration = durationMs.coerceAtLeast(0L)
        val position = positionMs.coerceAtLeast(0L)
            .let { if (duration > 0L) it.coerceAtMost(duration) else it }
        return PlaybackRecoveryPlan(
            nextAttempt = attemptsForCurrentMedia + 1,
            resumePositionMs = position,
            resumePlayback = resumePlayback
        )
    }

    fun canRetry(errorCode: Int, attemptsForCurrentMedia: Int): Boolean {
        if (attemptsForCurrentMedia < 0 || attemptsForCurrentMedia >= MAX_ATTEMPTS_PER_MEDIA) return false
        return errorCode in retryableErrorCodes
    }

    private val retryableErrorCodes = setOf(
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_TIMEOUT,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED
    )
}
