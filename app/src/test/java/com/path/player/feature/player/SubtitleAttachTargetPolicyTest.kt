package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleAttachTargetPolicyTest {

    @Test
    fun `attach only while the completed media is still the live player item`() {
        val completed = "content://media/external/video/42"
        assertTrue(SubtitleAttachTargetPolicy.isActiveTarget(completed, completed))
    }

    @Test
    fun `switching media while a subtitle job runs must not attach`() {
        val completed = "content://media/external/video/42"
        val liveAfterSwitch = "content://media/external/video/99"
        assertFalse(SubtitleAttachTargetPolicy.isActiveTarget(completed, liveAfterSwitch))
    }

    @Test
    fun `a fragment-only difference is still the same media`() {
        assertTrue(
            SubtitleAttachTargetPolicy.isActiveTarget(
                "content://media/external/video/42",
                "content://media/external/video/42#t=12"
            )
        )
    }

    @Test
    fun `scheme casing does not split identity`() {
        assertTrue(
            SubtitleAttachTargetPolicy.isActiveTarget(
                "content://media/external/video/42",
                "CONTENT://media/external/video/42"
            )
        )
    }

    @Test
    fun `no live media means nothing to attach to`() {
        assertFalse(SubtitleAttachTargetPolicy.isActiveTarget("content://media/external/video/42", null))
        assertFalse(SubtitleAttachTargetPolicy.isActiveTarget("content://media/external/video/42", ""))
    }

    @Test
    fun `blank completed media is never a target`() {
        assertFalse(SubtitleAttachTargetPolicy.isActiveTarget("", "content://media/external/video/42"))
    }

    @Test
    fun `vault media is never attached outside the vault`() {
        val vault = "osvault://item/abc"
        assertFalse(SubtitleAttachTargetPolicy.isActiveTarget(vault, vault))
    }

    @Test
    fun `duplicate completion keys are suppressed but a new run is not`() {
        val first = "content://media/external/video/42|120|/data/x.srt|1000"
        assertTrue(SubtitleAttachTargetPolicy.isDuplicateCompletion(first, first))
        assertFalse(SubtitleAttachTargetPolicy.isDuplicateCompletion(first, null))
        val second = "content://media/external/video/42|120|/data/x.srt|2000"
        assertFalse(SubtitleAttachTargetPolicy.isDuplicateCompletion(second, first))
    }
}
