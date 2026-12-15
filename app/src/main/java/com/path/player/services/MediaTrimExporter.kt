package com.path.player.services

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.path.player.studio.MediaExportMode
import com.path.player.studio.MediaExportPlan
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

data class MediaExportSourceInfo(
    val durationMs: Long,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    val videoMime: String?,
    val audioMime: String?
)

/** Reads real track facts from the file so the UI can hide impossible export modes. */
object MediaExportProbe {
    fun probe(context: Context, source: Uri): MediaExportSourceInfo {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, source, null)
            var durationUs = 0L
            var videoMime: String? = null
            var audioMime: String? = null
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    durationUs = maxOf(durationUs, format.getLong(MediaFormat.KEY_DURATION))
                }
                if (mime.startsWith("video/") && videoMime == null) videoMime = mime
                if (mime.startsWith("audio/") && audioMime == null) audioMime = mime
            }
            return MediaExportSourceInfo(
                durationMs = durationUs / 1_000L,
                hasVideo = videoMime != null,
                hasAudio = audioMime != null,
                videoMime = videoMime,
                audioMime = audioMime
            )
        } finally {
            runCatching { extractor.release() }
        }
    }
}

/**
 * Lossless clip export. Video and audio samples are remuxed into an MP4 without re-encoding.
 *
 * The video start snaps back to the previous sync frame because a non-keyframe cannot start a
 * decodable stream. Audio is trimmed at the sample boundary. If the source codecs cannot be
 * stored in MP4, the muxer rejects the track and the caller gets a clear error; no fake
 * "conversion" is attempted.
 */
object MediaTrimExporter {
    private const val MIN_BUFFER_BYTES = 1 * 1024 * 1024
    private const val MAX_BUFFER_BYTES = 16 * 1024 * 1024

    data class ExportResult(
        val file: File,
        val durationMs: Long,
        val hasAudio: Boolean,
        val startSnappedMs: Long
    )

    fun export(
        context: Context,
        source: Uri,
        plan: MediaExportPlan,
        output: File
    ): ExportResult {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        var success = false
        try {
            extractor.setDataSource(context, source, null)
            val videoTrack = findTrack(extractor, "video/")
            val audioTrack = findTrack(extractor, "audio/")
            if (plan.mode == MediaExportMode.VIDEO_AND_AUDIO && videoTrack == null) {
                throw IOException("این فایل مسیر ویدیویی قابل برش ندارد.")
            }
            if (plan.isAudioOnly && audioTrack == null) {
                throw IOException("این فایل مسیر صوتی قابل استخراج ندارد.")
            }

            val selected = listOfNotNull(
                videoTrack?.takeIf { !plan.isAudioOnly },
                audioTrack
            )
            require(selected.isNotEmpty()) { "هیچ مسیر قابل برش پیدا نشد." }
            selected.forEach { extractor.selectTrack(it) }

            val startUs = plan.startMs * 1_000L
            val endUs = plan.endMs * 1_000L
            val baseUs = resolveBaseUs(extractor, videoTrack.takeIf { !plan.isAudioOnly }, startUs)
            extractor.seekTo(baseUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            output.parentFile?.mkdirs()
            val activeMuxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            val trackMap = HashMap<Int, Int>()
            selected.forEach { extractorTrack ->
                val format = extractor.getTrackFormat(extractorTrack)
                val muxerTrack = runCatching { activeMuxer.addTrack(format) }.getOrElse { failure ->
                    throw IOException(
                        "این ترکیب کدک در ظرف MP4 پشتیبانی نمی‌شود: " +
                            (format.getString(MediaFormat.KEY_MIME) ?: "نامشخص"),
                        failure
                    )
                }
                trackMap[extractorTrack] = muxerTrack
                if (extractorTrack == videoTrack) {
                    runCatching {
                        val rotation = if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                            format.getInteger(MediaFormat.KEY_ROTATION)
                        } else 0
                        if (rotation != 0) activeMuxer.setOrientationHint(rotation)
                    }
                }
            }
            activeMuxer.start()
            started = true

            val buffer = ByteBuffer.allocateDirect(bufferSize(extractor, selected))
            val info = android.media.MediaCodec.BufferInfo()
            var written = 0
            var audioWritten = 0
            var videoWritten = 0
            var lastWrittenUs = baseUs
            while (true) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val timeUs = extractor.sampleTime
                if (timeUs < 0L) {
                    if (!extractor.advance()) break
                    continue
                }
                if (timeUs > endUs) break
                val extractorTrack = extractor.sampleTrackIndex
                val muxerTrack = trackMap[extractorTrack]
                if (muxerTrack == null || timeUs < baseUs) {
                    if (!extractor.advance()) break
                    continue
                }
                val flags = extractor.sampleFlags
                if (flags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED != 0) {
                    throw IOException("نمونهٔ رمزگذاری‌شده قابل برش نیست.")
                }
                val sampleFlags = if (flags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                    android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                info.set(0, size, timeUs - baseUs, sampleFlags)
                buffer.position(0)
                buffer.limit(size)
                activeMuxer.writeSampleData(muxerTrack, buffer, info)
                written++
                if (extractorTrack == audioTrack) audioWritten++ else videoWritten++
                lastWrittenUs = maxOf(lastWrittenUs, timeUs)
                if (!extractor.advance()) break
            }

            if (plan.isAudioOnly) {
                if (audioWritten == 0) throw IOException("نمونهٔ صوتی قابل نوشتن پیدا نشد.")
            } else if (videoWritten == 0) {
                throw IOException("نمونهٔ ویدیویی قابل نوشتن پیدا نشد.")
            }
            if (written == 0) throw IOException("هیچ نمونه‌ای برای خروجی پیدا نشد.")

            activeMuxer.stop()
            started = false
            success = true
            return ExportResult(
                file = output,
                durationMs = ((lastWrittenUs - baseUs) / 1_000L).coerceAtLeast(0L),
                hasAudio = audioWritten > 0,
                startSnappedMs = baseUs / 1_000L
            )
        } catch (failure: Exception) {
            if (failure is IOException) throw failure
            throw IOException("برش ویدیو ناموفق بود: ${failure.message ?: "کدک پشتیبانی نمی‌شود."}", failure)
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            if (!success) output.delete()
        }
    }

    private fun findTrack(extractor: MediaExtractor, prefix: String): Int? {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(prefix)) return index
        }
        return null
    }

    private fun resolveBaseUs(extractor: MediaExtractor, videoTrack: Int?, startUs: Long): Long {
        if (videoTrack == null) return startUs
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val buffer = ByteBuffer.allocateDirect(bufferSize(extractor, listOf(videoTrack)))
        while (true) {
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            if (extractor.sampleTrackIndex == videoTrack) {
                return extractor.sampleTime.coerceAtLeast(0L)
            }
            if (!extractor.advance()) break
        }
        return startUs
    }

    private fun bufferSize(extractor: MediaExtractor, tracks: List<Int>): Int {
        var size = MIN_BUFFER_BYTES
        tracks.forEach { track ->
            val format = extractor.getTrackFormat(track)
            if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                size = maxOf(size, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
            }
        }
        return size.coerceIn(MIN_BUFFER_BYTES, MAX_BUFFER_BYTES)
    }
}
