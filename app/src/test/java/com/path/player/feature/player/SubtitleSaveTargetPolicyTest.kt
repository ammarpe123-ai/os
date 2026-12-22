package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleSaveTargetPolicyTest {

    private val video = "content://media/external/video/media/7"
    private val other = "content://media/external/video/media/8"

    @Test
    fun `saving for the open video reloads it with the track`() {
        assertEquals(
            SubtitleSaveAction.RELOAD_TARGET,
            SubtitleSaveTargetPolicy.afterSave(video, video)
        )
    }

    @Test
    fun `switching videos while saving keeps the file without restarting the old video`() {
        assertEquals(
            SubtitleSaveAction.KEEP_FOR_LATER,
            SubtitleSaveTargetPolicy.afterSave(video, other)
        )
    }

    @Test
    fun `no open video keeps the subtitle for the next playback`() {
        assertEquals(
            SubtitleSaveAction.NO_MEDIA,
            SubtitleSaveTargetPolicy.afterSave(null, video)
        )
    }

    @Test
    fun `a lost live identity is not treated as the saved target`() {
        assertEquals(
            SubtitleSaveAction.KEEP_FOR_LATER,
            SubtitleSaveTargetPolicy.afterSave(video, null)
        )
    }

    @Test
    fun `vault media is never reloaded through the unencrypted subtitle path`() {
        assertEquals(
            SubtitleSaveAction.KEEP_FOR_LATER,
            SubtitleSaveTargetPolicy.afterSave("osvault://item-1", "osvault://item-1")
        )
    }
}
