package com.path.player.feature.player

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

internal enum class GestureAxis { HORIZONTAL, VERTICAL }

/** Preview of a horizontal seek gesture before it is committed on finger-up. */
internal data class SeekPreview(val targetMs: Long, val deltaMs: Long)

/**
 * Pure rules for horizontal swipe-to-seek. Keeping the math outside the View makes
 * threshold, clamping and conflict decisions unit-testable.
 */
internal object SeekGesturePolicy {
    const val FULL_WIDTH_SEEK_MS = 90_000L
    const val MIN_SEEK_SPAN_MS = 1_000L

    /**
     * Locks the gesture to one axis once it passes [slopPx]. A near-equal diagonal
     * is treated as vertical so brightness/volume never fight with seeking.
     */
    fun decideAxis(deltaX: Float, deltaY: Float, slopPx: Float): GestureAxis? {
        val horizontal = abs(deltaX)
        val vertical = abs(deltaY)
        if (maxOf(horizontal, vertical) < slopPx) return null
        return if (horizontal > vertical) GestureAxis.HORIZONTAL else GestureAxis.VERTICAL
    }

    /** Full width equals [fullWidthSeekMs], shortened for very short clips. */
    fun seekSpanMs(durationMs: Long, fullWidthSeekMs: Long = FULL_WIDTH_SEEK_MS): Long {
        require(fullWidthSeekMs > 0L)
        if (durationMs <= 0L) return fullWidthSeekMs
        return minOf(fullWidthSeekMs, maxOf(MIN_SEEK_SPAN_MS, durationMs))
    }

    fun seekDeltaMs(
        deltaX: Float,
        widthPx: Int,
        durationMs: Long,
        fullWidthSeekMs: Long = FULL_WIDTH_SEEK_MS
    ): Long {
        if (widthPx <= 0 || !deltaX.isFinite()) return 0L
        val fraction = (deltaX / widthPx.toFloat()).coerceIn(-1f, 1f)
        return (fraction * seekSpanMs(durationMs, fullWidthSeekMs)).roundToLong()
    }

    fun clampTarget(basePositionMs: Long, deltaMs: Long, durationMs: Long): Long {
        val target = safeAdd(basePositionMs.coerceAtLeast(0L), deltaMs)
        val bounded = target.coerceAtLeast(0L)
        return if (durationMs > 0L) bounded.coerceAtMost(durationMs) else bounded
    }

    fun feedback(targetMs: Long, deltaMs: Long): String {
        val arrow = if (deltaMs < 0L) "−" else "+"
        return "→ ${isolate(clock(targetMs))} ($arrow${isolate(clock(abs(deltaMs)))})"
    }

    fun clock(milliseconds: Long): String {
        val safe = milliseconds.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun isolate(value: String): String = "\u2066$value\u2069"

    private fun safeAdd(left: Long, right: Long): Long = try {
        Math.addExact(left, right)
    } catch (_: ArithmeticException) {
        if (right >= 0L) Long.MAX_VALUE else Long.MIN_VALUE
    }
}

/**
 * Tracks one touch gesture. It only becomes active after the horizontal threshold is
 * crossed, so taps, double-taps and vertical gestures keep working unchanged.
 */
internal class HorizontalSeekTracker {
    private var downX = 0f
    private var downY = 0f
    private var basePositionMs = 0L
    private var durationMs = 0L
    private var seekable = false
    private var locked = false
    private var lastTargetMs = 0L
    private var lastDeltaMs = 0L

    val isTracking: Boolean get() = locked

    fun onDown(x: Float, y: Float, positionMs: Long, durationMs: Long, seekable: Boolean) {
        downX = x
        downY = y
        basePositionMs = positionMs.coerceAtLeast(0L)
        this.durationMs = durationMs.coerceAtLeast(0L)
        this.seekable = seekable
        locked = false
        lastTargetMs = basePositionMs
        lastDeltaMs = 0L
    }

    fun onMove(x: Float, y: Float, widthPx: Int, slopPx: Float): SeekPreview? {
        if (!seekable || widthPx <= 0) return null
        val deltaX = x - downX
        val deltaY = y - downY
        if (!locked) {
            when (SeekGesturePolicy.decideAxis(deltaX, deltaY, slopPx)) {
                GestureAxis.HORIZONTAL -> locked = true
                GestureAxis.VERTICAL, null -> return null
            }
        }
        lastDeltaMs = SeekGesturePolicy.seekDeltaMs(deltaX, widthPx, durationMs)
        lastTargetMs = SeekGesturePolicy.clampTarget(basePositionMs, lastDeltaMs, durationMs)
        return SeekPreview(lastTargetMs, lastDeltaMs)
    }

    /** Returns the committed preview, or null when no horizontal seek happened. */
    fun onUp(): SeekPreview? {
        val committed = if (locked) SeekPreview(lastTargetMs, lastDeltaMs) else null
        reset()
        return committed
    }

    fun cancel() {
        reset()
    }

    private fun reset() {
        locked = false
        seekable = false
        lastDeltaMs = 0L
    }
}
