package com.path.player

import com.path.player.feature.player.PlaybackErrorClassifier

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackErrorClassifierTest {
    @Test
    fun networkFailureSuggestsCheckingConnectionAndUrl() {
        val result = PlaybackErrorClassifier.describe(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        )
        assertTrue(result.title.contains("اتصال"))
        assertTrue(result.action.contains("لینک"))
        assertTrue(result.toUserMessage().contains("کد فنی"))
    }

    @Test
    fun unsupportedDecoderSuggestsCompatibleMedia() {
        val result = PlaybackErrorClassifier.describe(
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
        )
        assertTrue(result.title.contains("رمزگشایی"))
        assertTrue(result.action.contains("کدک"))
    }

    @Test
    fun missingFileSuggestsReselectingIt() {
        val result = PlaybackErrorClassifier.describe(
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
        )
        assertTrue(result.title.contains("پیدا نشد"))
        assertTrue(result.action.contains("دوباره انتخاب"))
    }

    @Test
    fun unknownErrorKeepsTechnicalCodeAndSafeFallback() {
        val result = PlaybackErrorClassifier.describe(987654)
        assertEquals(987654, result.errorCode)
        assertTrue(result.title.contains("پیش‌بینی‌نشده"))
        assertTrue(result.toUserMessage().contains("987654"))
    }
}
