package com.path.player.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleVisibilityPolicyTest {
    @Test
    fun `an existing attachment is shown when the user never turned subtitles off`() {
        assertTrue(
            SubtitleVisibilityPolicy.shouldAutoSelect(
                hasSubtitle = true,
                userDisabledSubtitles = false,
                forceVisible = false
            )
        )
    }

    @Test
    fun `a new subtitle overrides an old off preference`() {
        assertTrue(
            SubtitleVisibilityPolicy.shouldAutoSelect(
                hasSubtitle = true,
                userDisabledSubtitles = true,
                forceVisible = true
            )
        )
        assertFalse(
            SubtitleVisibilityPolicy.shouldDisableTrack(
                userDisabledSubtitles = true,
                forceVisible = true
            )
        )
    }

    @Test
    fun `ordinary playback respects the user off preference`() {
        assertFalse(
            SubtitleVisibilityPolicy.shouldAutoSelect(
                hasSubtitle = true,
                userDisabledSubtitles = true,
                forceVisible = false
            )
        )
        assertTrue(
            SubtitleVisibilityPolicy.shouldDisableTrack(
                userDisabledSubtitles = true,
                forceVisible = false
            )
        )
    }

    @Test
    fun `no attachment is never auto selected`() {
        assertFalse(
            SubtitleVisibilityPolicy.shouldAutoSelect(
                hasSubtitle = false,
                userDisabledSubtitles = false,
                forceVisible = true
            )
        )
    }
}
