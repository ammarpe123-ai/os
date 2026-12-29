package com.path.player.feature.player

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * Arms the sleep timer inside the playback service instead of the Activity composition.
 *
 * The Activity can be stopped or destroyed while the media session keeps playing; a timer
 * that lived only in a `LaunchedEffect` would then never fire. The service schedules a
 * handler for the exact deadline and a `setAndAllowWhileIdle` alarm as a backup, so the
 * device still pauses after a deep sleep. The alarm needs no extra permission.
 *
 * Both paths stay inside the app: commands call [SleepTimerCommands] in-process, and the alarm
 * targets the non-exported [SleepTimerReceiver]. Nothing here sends a `startService` intent to
 * the exported playback service, so another app cannot drive the timer.
 */
object SleepTimerScheduler {
    const val ACTION_ARM = "com.path.player.action.SLEEP_TIMER_ARM"
    const val ACTION_CANCEL = "com.path.player.action.SLEEP_TIMER_CANCEL"
    const val ACTION_EXPIRED = "com.path.player.action.SLEEP_TIMER_EXPIRED"
    /**
     * Trusted pause used by the Activity fallback. It reaches the player directly inside the
     * service, so an armed playback gate (which rejects controller `play/pause`) can never keep
     * the audio going.
     */
    const val ACTION_PAUSE = "com.path.player.action.SLEEP_TIMER_PAUSE"
    const val EXTRA_DEADLINE_EPOCH_MS = "deadlineEpochMs"
    private const val REQUEST_CODE = 4711

    /** Milliseconds until [deadlineEpochMs]; 0 means the deadline already passed. */
    fun delayUntil(deadlineEpochMs: Long, nowEpochMs: Long): Long =
        (deadlineEpochMs - nowEpochMs).coerceAtLeast(0L)

    fun arm(context: Context, deadlineEpochMs: Long) {
        // With no live playback service there is nothing to pause, so a dropped command is safe:
        // the alarm below and the Activity's own countdown still cover that case.
        SleepTimerCommands.arm(deadlineEpochMs)
        runCatching {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return@runCatching
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                deadlineEpochMs,
                alarmIntent(context, ACTION_EXPIRED)
            )
        }
    }

    fun pauseNow() {
        SleepTimerCommands.pause()
    }

    fun cancel(context: Context) {
        SleepTimerCommands.cancel()
        runCatching {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return@runCatching
            alarmManager.cancel(alarmIntent(context, ACTION_EXPIRED))
        }
    }

    private fun alarmIntent(context: Context, action: String): PendingIntent {
        val intent = Intent(context, SleepTimerReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_DEADLINE_EPOCH_MS, 0L)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
