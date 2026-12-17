package com.path.player.studio.asr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptionPresentationPolicyTest {

    @Test
    fun `progress belongs to the video it was started for`() {
        val uri = "content://media/external/video/5"
        assertTrue(TranscriptionPresentationPolicy.belongsToCurrentMedia(uri, uri))
        assertFalse(TranscriptionPresentationPolicy.isOtherMediaRunning(uri, uri))
    }

    @Test
    fun `a job for another video is reported as other media`() {
        val running = "content://media/external/video/5"
        val selected = "content://media/external/video/9"
        assertFalse(TranscriptionPresentationPolicy.belongsToCurrentMedia(running, selected))
        assertTrue(TranscriptionPresentationPolicy.isOtherMediaRunning(running, selected))
    }

    @Test
    fun `fragment differences do not create a false other-media state`() {
        assertTrue(
            TranscriptionPresentationPolicy.belongsToCurrentMedia(
                "content://media/external/video/5",
                "content://media/external/video/5#t=30"
            )
        )
    }

    @Test
    fun `no running job is never other media`() {
        assertFalse(TranscriptionPresentationPolicy.isOtherMediaRunning(null, "content://x/1"))
        assertFalse(TranscriptionPresentationPolicy.isOtherMediaRunning("", "content://x/1"))
    }

    @Test
    fun `a running job without a selected video cannot be attributed to it`() {
        assertFalse(TranscriptionPresentationPolicy.belongsToCurrentMedia("content://x/1", null))
        assertTrue(TranscriptionPresentationPolicy.isOtherMediaRunning("content://x/1", null))
    }
}
