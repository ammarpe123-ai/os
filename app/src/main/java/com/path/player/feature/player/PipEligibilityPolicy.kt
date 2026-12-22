package com.path.player.feature.player

/**
 * Decides whether picture-in-picture may be offered or entered.
 *
 * The menu must only show a "floating window" action when the device really supports PiP:
 * Android TV and some low-end devices do not, and `enterPictureInPictureMode` then fails
 * silently. PiP is also never offered for vault media or while an OS lock gate is armed,
 * because a PiP window would keep protected video visible outside the lock gate.
 */
object PipEligibilityPolicy {
    /** Whether the PiP action may be shown at all for the current media and lock state. */
    fun available(
        hasPipFeature: Boolean,
        isVaultMedia: Boolean,
        gatesEntireApp: Boolean,
        appLocked: Boolean
    ): Boolean = hasPipFeature && !isVaultMedia && !gatesEntireApp && !appLocked

    /** Whether leaving the app right now should auto-enter PiP. */
    fun eligible(
        available: Boolean,
        isPlayerOpen: Boolean,
        isPlaying: Boolean,
        hasMedia: Boolean
    ): Boolean = available && isPlayerOpen && isPlaying && hasMedia
}
