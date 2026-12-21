package com.path.player.feature.player

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.path.player.engine.playback.OsPlaybackService

/**
 * Arms the sleep timer inside the playback service instead of the Activity composition.
 *
 * The Activity can be stopped or destroyed while the media session keeps playing; a timer
 * that lived only in a `LaunchedEffect` would then never fire. The service schedules a
 * handler for the exact deadline and a `setAndAllowWhileIdle` alarm as a backup, so the
 * device still pauses after a deep sleep. The alarm needs no extra permission.
 */
object SleepTimerScheduler {
    const val ACTION_ARM = "com.path.player.action.SLEEP_TIMER_ARM"
    const val ACTION_CANCEL = "com.path.player.action.SLEEP_TIMER_CANCEL"
    const val ACTION_EXPIRED = "com.path.player.action.SLEEP_TIMER_EXPIRED"
    /**
     * Trusted pause used by the Activity fallback. It runs inside the service, so an armed
     * playback gate (which rejects controller `play/pause`) can never keep the audio going.
     */
    const val ACTION_PAUSE = "com.path.player.action.SLEEP_TIMER_PAUSE"
    const val EXTRA_DEADLINE_EPOCH_MS = "deadlineEpochMs"
    private const val REQUEST_CODE = 4711

    /** Milliseconds until [deadlineEpochMs]; 0 means the deadline already passed. */
    fun delayUntil(deadlineEpochMs: Long, nowEpochMs: Long): Long =
        (deadlineEpochMs - nowEpochMs).coerceAtLeast(0L)

    fun arm(context: Context, deadlineEpochMs: Long) {
        sendToService(context, ACTION_ARM, deadlineEpochMs)
        runCatching {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return@runCatching
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                deadlineEpochMs,
                alarmIntent(context, ACTION_EXPIRED, 0L)
            )
        }
    }

    fun pauseNow(context: Context) {
        sendToService(context, ACTION_PAUSE, 0L)
    }

    fun cancel(context: Context) {
        sendToService(context, ACTION_CANCEL, 0L)
        runCatching {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return@runCatching
            alarmManager.cancel(alarmIntent(context, ACTION_EXPIRED, 0L))
        }
    }

    private fun sendToService(context: Context, action: String, deadlineEpochMs: Long) {
        runCatching {
            context.startService(
                Intent(context, OsPlaybackService::class.java)
                    .setAction(action)
                    .putExtra(EXTRA_DEADLINE_EPOCH_MS, deadlineEpochMs)
            )
        }
    }

    private fun alarmIntent(context: Context, action: String, deadlineEpochMs: Long): PendingIntent {
        val intent = Intent(context, OsPlaybackService::class.java)
            .setAction(action)
            .putExtra(EXTRA_DEADLINE_EPOCH_MS, deadlineEpochMs)
        return PendingIntent.getService(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
