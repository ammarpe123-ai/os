package com.path.player.studio.vision

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build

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
        val retriever = MediaMetadataRetriever()
        val frames = ArrayList<SampledFrame>(timestampsMs.size)
        return try {
            retriever.setDataSource(context, source)
            for (timestamp in timestampsMs) {
                if (!shouldContinue()) {
                    throw java.util.concurrent.CancellationException("Frame sampling was cancelled.")
                }
                val frame = extractFrame(retriever, timestamp, maxWidth) ?: continue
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

    private fun extractFrame(retriever: MediaMetadataRetriever, timestampMs: Long, maxWidth: Int): Bitmap? {
        val timeUs = timestampMs * 1_000L
        val raw = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST,
                maxWidth,
                maxWidth * 9 / 16
            )
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
        }) ?: return null
        if (raw.width <= maxWidth) return raw
        val scaled = Bitmap.createScaledBitmap(raw, maxWidth, raw.height * maxWidth / raw.width, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }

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
