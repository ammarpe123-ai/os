package com.path.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.provider.Settings
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.path.player.feature.player.HorizontalSeekTracker
import com.path.player.feature.player.ScreenBrightnessPolicy
import com.path.player.feature.player.SeekGesturePolicy
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Adds horizontal swipe-to-seek, double-tap seeking and vertical
 * brightness/volume gestures while forwarding normal touches to PlayerView's
 * native controls.
 */
@SuppressLint("ViewConstructor")
internal class OsGesturePlayerView(
    context: Context,
    private val targetPlayer: Player,
    private val onSeekGesture: (String) -> Unit,
    private val onSeekPreview: (String) -> Unit = onSeekGesture,
    private val onSeekCommit: (Long) -> Unit = { targetPlayer.seekTo(it) }
) : PlayerView(context) {

    var allowSwipeSeek: Boolean = true
    var allowVerticalGestures: Boolean = true
    var allowDoubleTapSeek: Boolean = true

    var isInteractionLocked: Boolean = false

    /** A confirmed blank-area tap; Compose uses it to reveal its own control overlay. */
    var onSurfaceTap: (() -> Unit)? = null

    private enum class VerticalGesture { BRIGHTNESS, VOLUME }
    private var activeVerticalGesture: VerticalGesture? = null
    private var brightnessLevel = Float.NaN
    private var volumeLevel = Float.NaN
    private var originalScreenBrightness: Float? = null
    private val horizontalSeek = HorizontalSeekTracker()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val hostActivity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<Activity>()
        .firstOrNull()

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (isInteractionLocked) return true
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            activeVerticalGesture = null
        }
        return super.dispatchTouchEvent(event)
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean {
                activeVerticalGesture = null
                brightnessLevel = Float.NaN
                volumeLevel = Float.NaN
                return true
            }

            override fun onSingleTapConfirmed(event: MotionEvent): Boolean {
                if (isInteractionLocked) return false
                // Confirmed taps only: the double-tap window keeps a seek gesture from
                // revealing controls under the second finger and firing a control.
                performClick()
                return true
            }

            override fun onDoubleTap(event: MotionEvent): Boolean {
                if (!allowDoubleTapSeek) return false
                if (!targetPlayer.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) {
                    return false
                }
                if (width <= 0) return false

                if (event.x < width / 2f) {
                    targetPlayer.seekBack()
                    onSeekGesture("−۱۰ ثانیه")
                } else {
                    targetPlayer.seekForward()
                    onSeekGesture("+۱۰ ثانیه")
                }
                return true
            }

            override fun onScroll(
                first: MotionEvent?,
                current: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (!allowVerticalGestures) return false
                val start = first ?: return false
                if (height <= 0 || abs(current.y - start.y) < 18f ||
                    abs(current.y - start.y) <= abs(current.x - start.x)) {
                    return false
                }

                if (activeVerticalGesture == null) {
                    activeVerticalGesture = if (start.x < width / 2f) {
                        VerticalGesture.BRIGHTNESS
                    } else {
                        VerticalGesture.VOLUME
                    }
                }

                // A finger moving upward raises the selected level.
                when (activeVerticalGesture) {
                    VerticalGesture.BRIGHTNESS -> adjustBrightness(distanceY)
                    VerticalGesture.VOLUME -> adjustVolume(distanceY)
                    null -> return false
                }
                return true
            }
        }
    ).apply {
        setIsLongpressEnabled(false)
    }

    private fun adjustBrightness(distanceY: Float) {
        val window = hostActivity?.window ?: return
        val attributes = window.attributes
        if (originalScreenBrightness == null) originalScreenBrightness = attributes.screenBrightness
        val current = if (brightnessLevel.isNaN()) {
            // The window only carries an override when this app set one; otherwise the screen
            // follows the system setting, which must be the base of the first swipe.
            ScreenBrightnessPolicy.startLevel(
                windowOverride = attributes.screenBrightness,
                systemBrightness = systemBrightnessSetting()
            )
        } else brightnessLevel
        brightnessLevel = (current + distanceY / height.coerceAtLeast(1) * 1.5f).coerceIn(0.01f, 1f)
        attributes.screenBrightness = brightnessLevel
        window.attributes = attributes
        onSeekGesture("روشنایی ${(brightnessLevel * 100).roundToInt()}٪")
    }

    private fun systemBrightnessSetting(): Int = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrDefault(-1)

    private fun adjustVolume(distanceY: Float) {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxVolume <= 0 || height <= 0) return
        val current = if (volumeLevel.isNaN()) {
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
        } else volumeLevel
        volumeLevel = (current + distanceY / height * 1.5f).coerceIn(0f, 1f)
        val target = (volumeLevel * maxVolume).roundToInt().coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        volumeLevel = target.toFloat() / maxVolume
        onSeekGesture("صدا ${(volumeLevel * 100).roundToInt()}٪")
    }

    override fun onDetachedFromWindow() {
        originalScreenBrightness?.let { original ->
            hostActivity?.window?.let { window ->
                window.attributes = window.attributes.apply { screenBrightness = original }
            }
        }
        originalScreenBrightness = null
        horizontalSeek.cancel()
        super.onDetachedFromWindow()
    }

    // performClick() runs from GestureDetector.onSingleTapConfirmed, after the double-tap
    // window, so lint cannot trace the accessibility click path from this method.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (allowSwipeSeek) {
                    horizontalSeek.onDown(
                        x = event.x,
                        y = event.y,
                        positionMs = targetPlayer.currentPosition,
                        durationMs = targetPlayer.duration,
                        seekable = targetPlayer.isCommandAvailable(
                            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
                        )
                    )
                }
                gestureDetector.onTouchEvent(event)
                // PlayerView is not clickable when its native controller is disabled, so
                // super.onTouchEvent returns false for DOWN. Consuming here is what keeps
                // the gesture alive: without it Android never delivers MOVE/UP and the tap
                // detector can never reveal the Compose overlay.
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val preview = if (allowSwipeSeek) {
                    horizontalSeek.onMove(
                        x = event.x,
                        y = event.y,
                        widthPx = width,
                        slopPx = touchSlop
                    )
                } else {
                    null
                }
                if (preview != null) {
                    onSeekPreview(SeekGesturePolicy.feedback(preview.targetMs, preview.deltaMs))
                    return true
                }
                gestureDetector.onTouchEvent(event)
                return true
            }

            MotionEvent.ACTION_UP -> {
                val committed = horizontalSeek.onUp()
                if (committed != null) {
                    onSeekPreview(SeekGesturePolicy.feedback(committed.targetMs, committed.deltaMs))
                    onSeekCommit(committed.targetMs)
                    return true
                }
                gestureDetector.onTouchEvent(event)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                horizontalSeek.cancel()
                gestureDetector.onTouchEvent(event)
                return true
            }
        }
        gestureDetector.onTouchEvent(event)
        return true
    }

    override fun performClick(): Boolean {
        val handled = super.performClick()
        if (isInteractionLocked) return handled
        val tap = onSurfaceTap ?: return handled
        tap.invoke()
        return true
    }
}
