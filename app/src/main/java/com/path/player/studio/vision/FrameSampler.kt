package com.path.player.studio.vision

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlin.math.roundToInt

/**
 * Real frame extraction for visual Q&A. Frames are pulled from the actual video at requested
 * timestamps with [MediaMetadataRetriever]; nothing is synthesized. Frames are downscaled to keep
 * memory bounded on low-RAM phones.
 */
object FrameSampler {

    data class SampledFrame(val timestampMs: Long, val bitmap: Bitmap)

    /** Evenly spaced timestamps across the clip, avoiding the very first/last frame. */
    fun evenTimestamps(durationMs: Long, count: Int): List<Long> {
        require(count in 1..32) { "Frame count is outside the supported range." }
        if (durationMs <= 0L) return emptyList()
        if (count == 1) return listOf(durationMs / 2)
        val step = durationMs.toDouble() / (count + 1)
        return (1..count).map { index -> (step * index).toLong().coerceIn(0L, durationMs - 1) }
    }

    fun sample(
        context: Context,
        source: Uri,
        timestampsMs: List<Long>,
        maxWidth: Int = 640,
        shouldContinue: () -> Boolean = { true }
    ): List<SampledFrame> {
        if (timestampsMs.isEmpty()) return emptyList()
        require(timestampsMs.all { isValidTimestamp(it) }) {
            "A frame timestamp is negative or outside the supported range."
        }
        val retriever = MediaMetadataRetriever()
        val frames = ArrayList<SampledFrame>(timestampsMs.size)
        return try {
            retriever.setDataSource(context, source)
            for (timestamp in timestampsMs) {
                if (!shouldContinue()) {
                    throw java.util.concurrent.CancellationException("Frame sampling was cancelled.")
                }
                val frame = extractFrame(retriever, timestamp, maxWidth, maxWidth) ?: continue
                frames += SampledFrame(timestamp, frame)
            }
            frames
        } catch (failure: Throwable) {
            // The caller cannot recycle frames that were never returned after a throw.
            frames.forEach { frame -> runCatching { frame.bitmap.recycle() } }
            throw failure
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Timestamps must be non-negative and small enough that `ms * 1_000` cannot overflow. */
    fun isValidTimestamp(timestampMs: Long): Boolean = timestampMs in 0..MAX_TIMESTAMP_MS

    /**
     * Fits a source frame within [maxWidth] x [maxHeight] while preserving aspect ratio, so both
     * dimensions — not just the width — are bounded for portrait and landscape input. Invalid or
     * empty inputs collapse to `0 to 0`.
     */
    fun scaledDimensions(sourceWidth: Int, sourceHeight: Int, maxWidth: Int, maxHeight: Int): Pair<Int, Int> {
        if (sourceWidth <= 0 || sourceHeight <= 0 || maxWidth <= 0 || maxHeight <= 0) return 0 to 0
        if (sourceWidth <= maxWidth && sourceHeight <= maxHeight) return sourceWidth to sourceHeight
        val scale = minOf(maxWidth.toDouble() / sourceWidth, maxHeight.toDouble() / sourceHeight)
        val width = (sourceWidth * scale).roundToInt().coerceIn(1, maxWidth)
        val height = (sourceHeight * scale).roundToInt().coerceIn(1, maxHeight)
        return width to height
    }

    private fun extractFrame(
        retriever: MediaMetadataRetriever,
        timestampMs: Long,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap? {
        val timeUs = timestampMs * 1_000L
        val raw = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            // A square bound keeps portrait frames from being shrunk to a letterbox sliver while
            // still capping both dimensions.
            retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, maxWidth, maxHeight)
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
        }) ?: return null
        val (targetWidth, targetHeight) = scaledDimensions(raw.width, raw.height, maxWidth, maxHeight)
        if (targetWidth <= 0 || targetHeight <= 0) return raw
        if (targetWidth == raw.width && targetHeight == raw.height) return raw
        val scaled = Bitmap.createScaledBitmap(raw, targetWidth, targetHeight, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    private const val MAX_TIMESTAMP_MS = 100L * 24L * 60L * 60L * 1_000L

    fun durationMs(context: Context, source: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, source)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (error: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
