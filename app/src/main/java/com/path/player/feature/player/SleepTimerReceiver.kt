package com.path.player.feature.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * The one sleep-timer entry point that has to cross a process boundary: the `AlarmManager` alarm
 * that backs a timer while the device is asleep.
 *
 * The receiver is declared `android:exported="false"` in the manifest, so another app cannot
 * deliver these actions to it. Our own `PendingIntent` still can, because a `PendingIntent` runs
 * with the identity of the app that created it. In-app commands do not come through here at all;
 * they call [SleepTimerCommands] directly.
 */
class SleepTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        when (SleepTimerAction.fromAction(intent?.action)) {
            SleepTimerAction.ARM -> SleepTimerCommands.arm(
                intent?.getLongExtra(SleepTimerScheduler.EXTRA_DEADLINE_EPOCH_MS, 0L) ?: 0L
            )
            SleepTimerAction.CANCEL -> SleepTimerCommands.cancel()
            SleepTimerAction.EXPIRED -> SleepTimerCommands.expire()
            SleepTimerAction.PAUSE -> SleepTimerCommands.pause()
            null -> Unit
        }
    }
}

/** The sleep-timer actions this app understands; every other action is ignored. */
enum class SleepTimerAction(val wireAction: String) {
    ARM(SleepTimerScheduler.ACTION_ARM),
    CANCEL(SleepTimerScheduler.ACTION_CANCEL),
    EXPIRED(SleepTimerScheduler.ACTION_EXPIRED),
    PAUSE(SleepTimerScheduler.ACTION_PAUSE);

    companion object {
        fun fromAction(action: String?): SleepTimerAction? =
            entries.firstOrNull { it.wireAction == action }
    }
}
