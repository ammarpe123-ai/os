package com.path.player.feature.player

/**
 * Pure D-pad / media-key policy for the player.
 *
 * OS targets Android TV through the same Compose UI (the manifest declares an optional
 * leanback launcher), but there is no `tv-material` dependency and no explicit focus graph, so
 * a full D-pad map would risk trapping focus. This policy only covers the one surface where
 * that risk does not exist: the player, where a directional press has an unambiguous meaning
 * while the overlay is hidden.
 *
 * Rules:
 * - While the overlay is visible, directional keys are **not** consumed, so Compose moves focus
 *   between the visible buttons and the focused button handles Enter itself.
 * - While the overlay is hidden, a directional press reveals the overlay and laterals seek, which
 *   is what a viewer expects from a TV remote.
 * - Locked controls and an open sheet disable every binding: a lock must not be bypassable from a
 *   remote, and a sheet owns the screen.
 * - Media transport keys act whenever the session is not PiP-restricted, independent of the
 *   overlay, because they are never used for focus traversal.
 */
enum class OsDpadKey {
    CENTER,
    UP,
    LEFT,
    RIGHT,
    DOWN,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREVIOUS
}

enum class OsDpadIntent {
    REVEAL_CONTROLS,
    SEEK_BACKWARD,
    SEEK_FORWARD,
    TOGGLE_PLAYBACK,
    NEXT,
    PREVIOUS
}

data class OsDpadContext(
    val overlayVisible: Boolean = false,
    val controlsLocked: Boolean = false,
    val sheetOpen: Boolean = false,
    val hasMedia: Boolean = false
)

object PlayerDpadPolicy {

    fun intent(key: OsDpadKey, context: OsDpadContext): OsDpadIntent? {
        if (!context.hasMedia) return null
        if (context.controlsLocked) return null

        // Sheets own the screen; the focused control inside the sheet must win.
        if (context.sheetOpen) return null

        val transport = when (key) {
            OsDpadKey.MEDIA_PLAY_PAUSE -> OsDpadIntent.TOGGLE_PLAYBACK
            OsDpadKey.MEDIA_NEXT -> OsDpadIntent.NEXT
            OsDpadKey.MEDIA_PREVIOUS -> OsDpadIntent.PREVIOUS
            else -> null
        }
        if (transport != null) return transport

        if (context.overlayVisible) return null

        return when (key) {
            OsDpadKey.CENTER, OsDpadKey.UP -> OsDpadIntent.REVEAL_CONTROLS
            OsDpadKey.LEFT -> OsDpadIntent.SEEK_BACKWARD
            OsDpadKey.RIGHT -> OsDpadIntent.SEEK_FORWARD
            OsDpadKey.DOWN -> null
            else -> null
        }
    }
}
