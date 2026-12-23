package com.path.player.feature.player

import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsLayoutMetrics
import com.path.player.designsystem.OsNumbers
import com.path.player.os4.PlaybackEnginePolicy
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlayerQuickActionId { PLAY_PAUSE, REWIND, FORWARD, SPEED, SUBTITLE }

/**
 * One quick transport control in the transient playback overlay.
 *
 * [contentDescription] always states the current state, so a TalkBack user never has to
 * infer whether tapping will play or pause. [active] marks a control whose non-default
 * state is currently applied (non-1x speed, subtitles on) for a truthful highlight.
 */
data class PlayerQuickAction(
    val id: PlayerQuickActionId,
    val label: String,
    val contentDescription: String,
    val enabled: Boolean,
    val active: Boolean = false
)

data class PlayerQuickControlsInput(
    val hasMedia: Boolean,
    val isPlaying: Boolean,
    val isSeekable: Boolean,
    val speed: Float,
    val subtitleActive: Boolean,
    val seekStepMs: Long
)

/** The exact set of quick controls the overlay may render. Nothing here is inert. */
data class PlayerQuickControlPlan(
    val playPause: PlayerQuickAction,
    val rewind: PlayerQuickAction,
    val forward: PlayerQuickAction,
    val speed: PlayerQuickAction,
    val subtitle: PlayerQuickAction
) {
    /** The centred primary cluster: rewind / play-pause / forward. */
    val transport: List<PlayerQuickAction> get() = listOf(rewind, playPause, forward)
}

/**
 * Pure policy for the playback overlay's most frequent actions. It only decides what is
 * usable and how it is announced; the real playback state stays in Media3.
 */
object PlayerQuickControls {

    fun plan(input: PlayerQuickControlsInput): PlayerQuickControlPlan {
        val hasMedia = input.hasMedia
        val seekable = hasMedia && input.isSeekable
        val seekLabel = seekSecondsLabel(input.seekStepMs)
        val safeSpeed = if (input.speed.isFinite()) {
            input.speed.coerceAtLeast(0f)
        } else {
            PlaybackEnginePolicy.DEFAULT_SPEED
        }
        val defaultSpeed = abs(safeSpeed - PlaybackEnginePolicy.DEFAULT_SPEED) < 0.001f
        val speedText = persianSpeed(input.speed)

        return PlayerQuickControlPlan(
            playPause = PlayerQuickAction(
                id = PlayerQuickActionId.PLAY_PAUSE,
                label = if (input.isPlaying) "توقف" else "پخش",
                contentDescription = if (input.isPlaying) "توقف موقت" else "پخش",
                enabled = hasMedia || input.isPlaying
            ),
            rewind = PlayerQuickAction(
                id = PlayerQuickActionId.REWIND,
                label = "عقب",
                contentDescription = "عقب رفتن $seekLabel ثانیه",
                enabled = seekable
            ),
            forward = PlayerQuickAction(
                id = PlayerQuickActionId.FORWARD,
                label = "جلو",
                contentDescription = "جلو رفتن $seekLabel ثانیه",
                enabled = seekable
            ),
            speed = PlayerQuickAction(
                id = PlayerQuickActionId.SPEED,
                label = speedLabel(input.speed),
                contentDescription = if (defaultSpeed) {
                    "سرعت پخش عادی؛ تغییر سرعت"
                } else {
                    "سرعت پخش $speedText برابر؛ تغییر سرعت"
                },
                enabled = hasMedia,
                active = hasMedia && !defaultSpeed
            ),
            subtitle = PlayerQuickAction(
                id = PlayerQuickActionId.SUBTITLE,
                label = "زیرنویس",
                contentDescription = if (input.subtitleActive) {
                    "زیرنویس روشن؛ مدیریت زیرنویس"
                } else {
                    "زیرنویس خاموش؛ مدیریت زیرنویس"
                },
                enabled = hasMedia,
                active = hasMedia && input.subtitleActive
            )
        )
    }

    /** Compact chip label such as «۱٫۵×»; a whole speed drops the decimal point. */
    fun speedLabel(speed: Float): String = persianSpeed(speed) + "×"

    /** Persian-digit speed with the Persian decimal separator, e.g. «۱٫۵» or «۲». */
    fun persianSpeed(speed: Float): String =
        OsNumbers.count(speedPlainText(speed)).replace('.', '٫')

    /** Spoken/plotted numeric speed with a dot decimal separator, e.g. "1.5" or "2". */
    fun speedPlainText(speed: Float): String {
        val safe = if (speed.isFinite()) speed.coerceAtLeast(0f) else PlaybackEnginePolicy.DEFAULT_SPEED
        return if (safe == safe.toInt().toFloat()) {
            safe.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", safe).trimEnd('0').trimEnd('.')
        }
    }

    private fun seekSecondsLabel(seekStepMs: Long): String {
        val millis = seekStepMs.coerceAtLeast(0L)
        val text = if (millis % 1000L == 0L) {
            (millis / 1000L).toString()
        } else {
            String.format(Locale.US, "%.1f", millis / 1000.0)
        }
        return OsBidiText.isolateLtr(text)
    }
}

/**
 * Touch-target math for the playback controls. A user preference may shrink the icon, but
 * never the tappable area below the accessibility floor.
 */
object PlayerTouchTarget {
    fun controlHeightDp(scale: OsPlayerControlScale): Int = maxOf(
        OsLayoutMetrics.MIN_TOUCH_TARGET_DP,
        (OsLayoutMetrics.MIN_TOUCH_TARGET_DP * scale.factor).roundToInt()
    )

    fun primaryHeightDp(scale: OsPlayerControlScale): Int = controlHeightDp(scale) + 8
}
