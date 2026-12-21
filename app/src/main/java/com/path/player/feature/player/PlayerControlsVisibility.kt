package com.path.player.feature.player

/**
 * Single source of truth for the Compose player overlay.
 *
 * Media3's native controller is disabled; this state machine owns portrait and fullscreen
 * visibility. A surface tap always reveals the controls (it never hides them), every
 * interaction restarts the hide timer, and auto-hide is allowed only during active
 * playback, while the host is resumed, and never under a sheet, menu, locked controls or
 * an accessibility service.
 */
data class PlayerControlsState(
    val visible: Boolean = true,
    /** Increments on every interaction so the hide timer restarts deterministically. */
    val interactionNonce: Long = 0L
) {
    companion object {
        val INITIAL = PlayerControlsState()
    }
}

object PlayerControlsVisibility {
    /** Long enough to reach a control, short enough to keep the picture unobstructed. */
    const val DEFAULT_AUTO_HIDE_DELAY_MS = 7_000L
    const val MIN_AUTO_HIDE_DELAY_MS = 2_000L
    const val MAX_AUTO_HIDE_DELAY_MS = 30_000L

    fun autoHideDelayMs(configuredMs: Long): Long =
        configuredMs.coerceIn(MIN_AUTO_HIDE_DELAY_MS, MAX_AUTO_HIDE_DELAY_MS)

    fun showOverlay(state: PlayerControlsState, controlsLocked: Boolean): Boolean =
        state.visible && !controlsLocked

    fun shouldAutoHide(
        controlsVisible: Boolean,
        autoHideControls: Boolean,
        controlsLocked: Boolean,
        isPlaying: Boolean,
        sheetOpen: Boolean,
        menuOpen: Boolean,
        accessibilityEnabled: Boolean,
        lifecycleResumed: Boolean = true
    ): Boolean = controlsVisible &&
        autoHideControls &&
        !controlsLocked &&
        isPlaying &&
        !sheetOpen &&
        !menuOpen &&
        !accessibilityEnabled &&
        lifecycleResumed

    /** Reveals the overlay and restarts the hide timer. Never hides an already visible overlay. */
    fun reveal(state: PlayerControlsState): PlayerControlsState =
        state.copy(visible = true, interactionNonce = state.interactionNonce + 1)

    /**
     * A confirmed blank-area tap. Locked controls and open sheets consume the gesture;
     * a tap must never toggle the overlay into a hidden state the user cannot recover from.
     */
    fun onSurfaceTap(
        state: PlayerControlsState,
        controlsLocked: Boolean,
        sheetOpen: Boolean
    ): PlayerControlsState =
        if (controlsLocked || sheetOpen) state else reveal(state)

    fun onInteraction(state: PlayerControlsState): PlayerControlsState = reveal(state)

    fun afterTimeout(state: PlayerControlsState): PlayerControlsState =
        if (state.visible) state.copy(visible = false) else state
}
