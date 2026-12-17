package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleDeliveryPolicyTest {

    @Test
    fun `delivered only when cues and a real file exist`() {
        val result = SubtitleDeliveryPolicy.evaluate(
            cueCount = 12,
            attachmentPath = "/data/subtitles/1.srt",
            attachmentExists = true
        )
        assertEquals(SubtitleDelivery.Delivered(12), result)
    }

    @Test
    fun `zero cues is a failure even if a path is present`() {
        val result = SubtitleDeliveryPolicy.evaluate(0, "/data/subtitles/1.srt", true)
        assertTrue(result is SubtitleDelivery.Rejected)
        assertTrue((result as SubtitleDelivery.Rejected).message.isNotBlank())
    }

    @Test
    fun `missing attachment path is a failure`() {
        val result = SubtitleDeliveryPolicy.evaluate(5, null, false)
        assertTrue(result is SubtitleDelivery.Rejected)
    }

    @Test
    fun `blank attachment path is a failure`() {
        val result = SubtitleDeliveryPolicy.evaluate(5, "  ", true)
        assertTrue(result is SubtitleDelivery.Rejected)
    }

    @Test
    fun `missing file on disk is a failure`() {
        val result = SubtitleDeliveryPolicy.evaluate(5, "/data/subtitles/1.srt", attachmentExists = false)
        assertTrue(result is SubtitleDelivery.Rejected)
    }

    @Test
    fun `attachment write failure is reported and keeps the checkpoint`() {
        val result = SubtitleDeliveryPolicy.evaluate(
            cueCount = 5,
            attachmentPath = null,
            attachmentExists = false,
            attachmentFailure = "No space left on device"
        )
        assertTrue(result is SubtitleDelivery.Rejected)
        assertTrue((result as SubtitleDelivery.Rejected).message.contains("No space left on device"))
        assertFalse(SubtitleDeliveryPolicy.shouldClearCheckpoint(result))
    }

    @Test
    fun `only a durable delivery clears the checkpoint`() {
        assertTrue(
            SubtitleDeliveryPolicy.shouldClearCheckpoint(
                SubtitleDeliveryPolicy.evaluate(5, "/data/subtitles/1.srt", true)
            )
        )
        assertFalse(
            SubtitleDeliveryPolicy.shouldClearCheckpoint(
                SubtitleDeliveryPolicy.evaluate(5, null, false)
            )
        )
    }

    @Test
    fun `attachment failure takes precedence over a stale path`() {
        val result = SubtitleDeliveryPolicy.evaluate(
            cueCount = 5,
            attachmentPath = "/data/subtitles/1.srt",
            attachmentExists = true,
            attachmentFailure = "write failed"
        )
        assertTrue(result is SubtitleDelivery.Rejected)
    }
}
