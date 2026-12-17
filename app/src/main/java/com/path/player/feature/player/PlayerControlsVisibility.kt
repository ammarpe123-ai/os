package com.path.player.feature.player

/**
 * One visibility policy for every Compose player control surface.
 *
 * Media3's native controller is disabled; this policy is the only authority for the
 * portrait and fullscreen overlays. Auto-hide is allowed only during active playback
 * and never while a sheet, menu, locked-control state or accessibility service needs
 * the controls to stay reachable.
 */
object PlayerControlsVisibility {
    fun showOverlay(controlsVisible: Boolean, controlsLocked: Boolean): Boolean =
        controlsVisible && !controlsLocked

    fun shouldAutoHide(
        controlsVisible: Boolean,
        autoHideControls: Boolean,
        controlsLocked: Boolean,
        isPlaying: Boolean,
        sheetOpen: Boolean,
        menuOpen: Boolean,
        accessibilityEnabled: Boolean
    ): Boolean = controlsVisible &&
        autoHideControls &&
        !controlsLocked &&
        isPlaying &&
        !sheetOpen &&
        !menuOpen &&
        !accessibilityEnabled

    /** A blank-area tap toggles the single Compose overlay. */
    fun afterBlankTap(controlsVisible: Boolean): Boolean = !controlsVisible
}
