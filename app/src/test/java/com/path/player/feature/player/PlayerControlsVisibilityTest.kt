package com.path.player.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControlsVisibilityTest {

    private fun autoHide(
        visible: Boolean = true,
        autoHide: Boolean = true,
        locked: Boolean = false,
        playing: Boolean = true,
        sheet: Boolean = false,
        menu: Boolean = false,
        accessibility: Boolean = false
    ) = PlayerControlsVisibility.shouldAutoHide(
        controlsVisible = visible,
        autoHideControls = autoHide,
        controlsLocked = locked,
        isPlaying = playing,
        sheetOpen = sheet,
        menuOpen = menu,
        accessibilityEnabled = accessibility
    )

    @Test
    fun autoHidesOnlyWhilePlayingAndUnobstructed() {
        assertTrue(autoHide())
        assertFalse(autoHide(playing = false))
        assertFalse(autoHide(sheet = true))
        assertFalse(autoHide(menu = true))
        assertFalse(autoHide(accessibility = true))
        assertFalse(autoHide(autoHide = false))
        assertFalse(autoHide(locked = true))
        assertFalse(autoHide(visible = false))
    }

    @Test
    fun lockedControlsStayHiddenButBlankTapTogglesTheOverlay() {
        assertFalse(PlayerControlsVisibility.showOverlay(controlsVisible = true, controlsLocked = true))
        assertTrue(PlayerControlsVisibility.afterBlankTap(false))
        assertFalse(PlayerControlsVisibility.afterBlankTap(true))
    }
}
