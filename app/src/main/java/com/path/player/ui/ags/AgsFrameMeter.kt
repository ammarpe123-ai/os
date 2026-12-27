package com.path.player.ui.ags

import android.view.Choreographer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Real, measured UI frame statistics. Never fabricated: [measured] is false until real frames arrive. */
data class AgsFrameStats(
    val measured: Boolean = false,
    val averageFps: Float = 0f,
    val p95FrameMs: Float = 0f,
    val sampleCount: Int = 0
)

/**
 * Measures real interface frame intervals with the platform [Choreographer] while the calling
 * screen is composed. This is the OS *interface* frame time — it is not the video decoder's
 * frame rate, which the app does not measure, and the UI says so.
 */
@Composable
fun rememberUiFrameStats(enabled: Boolean): AgsFrameStats {
    var stats by remember { mutableStateOf(AgsFrameStats()) }
    DisposableEffect(enabled) {
        if (!enabled) {
            stats = AgsFrameStats()
            return@DisposableEffect onDispose { }
        }
        val choreographer = Choreographer.getInstance()
        val intervals = ArrayDeque<Double>()
        var lastFrameNanos = 0L
        var lastPublishNanos = 0L
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastFrameNanos != 0L) {
                    val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000.0
                    // Guard against absurd outliers (debugger pause, process suspend).
                    if (deltaMs in 0.1..1_000.0) {
                        intervals.addLast(deltaMs)
                        while (intervals.size > WINDOW_FRAMES) intervals.removeFirst()
                    }
                }
                lastFrameNanos = frameTimeNanos
                if (frameTimeNanos - lastPublishNanos >= PUBLISH_INTERVAL_NANOS && intervals.isNotEmpty()) {
                    lastPublishNanos = frameTimeNanos
                    val sorted = intervals.sorted()
                    val avg = sorted.average()
                    val p95 = sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.lastIndex)]
                    stats = AgsFrameStats(
                        measured = true,
                        averageFps = if (avg > 0.0) (1_000.0 / avg).toFloat() else 0f,
                        p95FrameMs = p95.toFloat(),
                        sampleCount = sorted.size
                    )
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose { choreographer.removeFrameCallback(callback) }
    }
    return stats
}

private const val WINDOW_FRAMES = 120
private const val PUBLISH_INTERVAL_NANOS = 500_000_000L
