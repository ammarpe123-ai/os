package com.path.player.library

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class MediaPreview(
    val thumbnail: Bitmap?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?
)

object MediaPreviewExtractor {
    private const val THUMBNAIL_WIDTH = 320
    private const val THUMBNAIL_HEIGHT = 180
    private val decodeSlots = Semaphore(2)
    private val cache = object : LruCache<String, MediaPreview>(12 * 1024) {
        override fun sizeOf(key: String, value: MediaPreview): Int {
            return (value.thumbnail?.byteCount ?: 1024).coerceAtLeast(1) / 1024
        }
    }

    suspend fun load(context: Context, uriString: String): MediaPreview? {
        cache.get(uriString)?.let { return it }
        return decodeSlots.withPermit {
            cache.get(uriString)?.let { return@withPermit it }
            withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(uriString))
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.takeIf { it > 0L }
                    var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()?.takeIf { it > 0 }
                    var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()?.takeIf { it > 0 }
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) {
                        val oldWidth = width
                        width = height
                        height = oldWidth
                    }

                    val frameTimeUs = duration?.let { (it.coerceAtMost(10_000L) * 1_000L) } ?: 1_000_000L
                    val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            frameTimeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            THUMBNAIL_WIDTH,
                            THUMBNAIL_HEIGHT
                        )
                    } else if ((width ?: 0) > 1920 || (height ?: 0) > 1080) {
                        // API 26 has no scaled-frame API; avoid decoding a large source frame into memory.
                        null
                    } else {
                        retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?.let { source ->
                                val scale = minOf(
                                    THUMBNAIL_WIDTH.toFloat() / source.width,
                                    THUMBNAIL_HEIGHT.toFloat() / source.height,
                                    1f
                                )
                                val scaled = Bitmap.createScaledBitmap(
                                    source,
                                    (source.width * scale).toInt().coerceAtLeast(1),
                                    (source.height * scale).toInt().coerceAtLeast(1),
                                    true
                                )
                                if (scaled !== source) source.recycle()
                                scaled
                            }
                    }
                    MediaPreview(frame, duration, width, height).also { cache.put(uriString, it) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
    }

    fun clearCache() = cache.evictAll()
}

object MediaPreviewFormatter {
    fun duration(durationMs: Long?): String? {
        if (durationMs == null || durationMs <= 0L) return null
        val totalSeconds = durationMs / 1000L
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun resolution(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        return "${width}×${height}"
    }
}
