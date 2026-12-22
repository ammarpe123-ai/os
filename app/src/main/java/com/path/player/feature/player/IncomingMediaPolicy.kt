package com.path.player.feature.player

/**
 * Rules for turning an external VIEW/SEND intent into one playback start.
 *
 * The launch intent is delivered again on Activity recreation, so the Activity must only read
 * it on a genuinely new launch. The pending token is also replayed when the player composition
 * is rebuilt (for example after returning from the background); it must stay consumed instead
 * of restarting the video and overriding the user's pause.
 */
internal object IncomingMediaPolicy {

    /** A restored Activity must not re-consume the intent that already started playback. */
    fun shouldReadLaunchIntent(savedInstanceStatePresent: Boolean): Boolean = !savedInstanceStatePresent

    /**
     * True exactly once per intent token, and never while the whole app is still locked.
     * A vault-only lock does not hold back an ordinary incoming video.
     */
    fun shouldConsume(
        token: Long,
        consumedToken: Long?,
        appLocked: Boolean,
        gatesEntireApp: Boolean
    ): Boolean = token != consumedToken && !(appLocked && gatesEntireApp)
}
