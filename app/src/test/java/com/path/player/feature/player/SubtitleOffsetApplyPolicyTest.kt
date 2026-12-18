package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleOffsetApplyPolicyTest {

    private fun current(
        requestId: Long = 7L,
        currentRequestId: Long = 7L,
        media: String? = "content://video/A",
        subtitle: String? = "content://sub/A.srt"
    ) = SubtitleOffsetApplyPolicy.isStillCurrent(
        requestId = requestId,
        currentRequestId = currentRequestId,
        requestedMediaUri = "content://video/A",
        currentMediaUri = media,
        requestedSubtitleUri = "content://sub/A.srt",
        currentSubtitleUri = subtitle
    )

    @Test
    fun `the same request and identities may apply`() {
        assertTrue(current())
    }

    @Test
    fun `switching media while the write runs rejects the stale result`() {
        assertFalse(current(media = "content://video/B"))
        assertFalse(current(media = null))
    }

    @Test
    fun `switching subtitle while the write runs rejects the stale result`() {
        assertFalse(current(subtitle = "content://sub/other.srt"))
        assertFalse(current(subtitle = null))
    }

    @Test
    fun `a newer request id rejects the older completion`() {
        assertFalse(current(requestId = 6L, currentRequestId = 7L))
    }
}
