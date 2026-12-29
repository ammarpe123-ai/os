package com.path.player.feature.player

/**
 * Process-local command channel for the sleep timer.
 *
 * [com.path.player.engine.playback.OsPlaybackService] must stay exported for MediaSession
 * clients (system UI, Bluetooth, trusted controllers), so a `startService` intent carrying a
 * sleep-timer action is not an authentic channel: any installed app can send the same intent.
 * The commands therefore travel through this registry, which only code inside this app process
 * can reach. No component declares `android:process`, so the Activity, [SleepTimerReceiver] and
 * the playback service share one process.
 *
 * Main thread only: registration happens in the service lifecycle, and every dispatch comes from
 * the Activity composition or from [SleepTimerReceiver]'s `onReceive`.
 */
object SleepTimerCommands {

    /** Implemented by the playback service, the only owner of the player instance. */
    interface Target {
        fun arm(deadlineEpochMs: Long)
        fun cancel()
        fun expire()
        fun pause()
    }

    private var target: Target? = null

    fun register(target: Target) {
        this.target = target
    }

    fun unregister(target: Target) {
        if (this.target === target) this.target = null
    }

    fun isRegistered(): Boolean = target != null

    /** @return `true` when a live playback service consumed the command. */
    fun arm(deadlineEpochMs: Long): Boolean = deliver { it.arm(deadlineEpochMs) }

    /** @return `true` when a live playback service consumed the command. */
    fun cancel(): Boolean = deliver { it.cancel() }

    /** @return `true` when a live playback service consumed the command. */
    fun expire(): Boolean = deliver { it.expire() }

    /** @return `true` when a live playback service consumed the command. */
    fun pause(): Boolean = deliver { it.pause() }

    private inline fun deliver(command: (Target) -> Unit): Boolean {
        val current = target ?: return false
        command(current)
        return true
    }
}
