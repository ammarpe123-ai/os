package com.path.player.feature.player

import org.junit.Assert.assertEquals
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
        accessibility: Boolean = false,
        lifecycleResumed: Boolean = true
    ) = PlayerControlsVisibility.shouldAutoHide(
        controlsVisible = visible,
        autoHideControls = autoHide,
        controlsLocked = locked,
        isPlaying = playing,
        sheetOpen = sheet,
        menuOpen = menu,
        accessibilityEnabled = accessibility,
        lifecycleResumed = lifecycleResumed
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
        assertFalse(autoHide(lifecycleResumed = false))
    }

    @Test
    fun visibleThenTimeoutThenTapRevealsAgain() {
        val visible = PlayerControlsState.INITIAL
        assertTrue(PlayerControlsVisibility.showOverlay(visible, controlsLocked = false))

        val hidden = PlayerControlsVisibility.afterTimeout(visible)
        assertFalse(PlayerControlsVisibility.showOverlay(hidden, controlsLocked = false))

        val revealed = PlayerControlsVisibility.onSurfaceTap(
            state = hidden,
            controlsLocked = false,
            sheetOpen = false
        )
        assertTrue(PlayerControlsVisibility.showOverlay(revealed, controlsLocked = false))
        assertEquals(hidden.interactionNonce + 1, revealed.interactionNonce)
    }

    @Test
    fun repeatedTapsKeepOverlayVisibleAndRestartTimer() {
        var state = PlayerControlsVisibility.afterTimeout(PlayerControlsState.INITIAL)
        repeat(3) {
            state = PlayerControlsVisibility.onSurfaceTap(
                state = state,
                controlsLocked = false,
                sheetOpen = false
            )
            assertTrue(state.visible)
        }
        assertEquals(3L, state.interactionNonce)
        assertFalse(PlayerControlsVisibility.afterTimeout(state).visible)
    }

    @Test
    fun sheetAndMenuConsumeSurfaceTapsAndBlockAutoHide() {
        val state = PlayerControlsState(visible = true, interactionNonce = 4L)
        assertEquals(
            state,
            PlayerControlsVisibility.onSurfaceTap(state, controlsLocked = false, sheetOpen = true)
        )
        assertFalse(autoHide(sheet = true))
        assertFalse(autoHide(menu = true))
    }

    @Test
    fun lockedControlsNeverAutoHideOrReactToSurfaceTaps() {
        val state = PlayerControlsState.INITIAL
        assertFalse(PlayerControlsVisibility.showOverlay(state, controlsLocked = true))
        assertEquals(
            state,
            PlayerControlsVisibility.onSurfaceTap(state, controlsLocked = true, sheetOpen = false)
        )
        assertFalse(autoHide(locked = true))
    }

    @Test
    fun timeoutIsDeterministicAndClamped() {
        assertEquals(7_000L, PlayerControlsVisibility.DEFAULT_AUTO_HIDE_DELAY_MS)
        assertEquals(7_000L, PlayerControlsVisibility.autoHideDelayMs(7_000L))
        assertEquals(
            PlayerControlsVisibility.MIN_AUTO_HIDE_DELAY_MS,
            PlayerControlsVisibility.autoHideDelayMs(500L)
        )
        assertEquals(
            PlayerControlsVisibility.MAX_AUTO_HIDE_DELAY_MS,
            PlayerControlsVisibility.autoHideDelayMs(90_000L)
        )
    }

    @Test
    fun timeoutOnHiddenStateIsIdempotent() {
        val hidden = PlayerControlsState(visible = false, interactionNonce = 2L)
        assertEquals(hidden, PlayerControlsVisibility.afterTimeout(hidden))
    }
}
