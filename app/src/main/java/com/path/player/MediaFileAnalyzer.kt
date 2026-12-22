package com.path.player

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class MediaTrackKind { VIDEO, AUDIO, OTHER }

/** Pure MIME classification, kept locale-independent so a Turkish device still finds tracks. */
internal fun mediaTrackKindOf(mimeType: String): MediaTrackKind {
    val mime = mimeType.trim().lowercase(Locale.ROOT)
    return when {
        mime.startsWith("video/") -> MediaTrackKind.VIDEO
        mime.startsWith("audio/") -> MediaTrackKind.AUDIO
        else -> MediaTrackKind.OTHER
    }
}

data class MediaTrackAnalysis(
    val index: Int,
    val kind: MediaTrackKind,
    val mimeType: String,
    val decoderName: String?,
    val width: Int?,
    val height: Int?,
    val frameRate: Float?,
    val bitRate: Int?,
    val sampleRate: Int?,
    val channelCount: Int?,
    val language: String?,
    val profile: Int?,
    val level: Int?
) {
    val decoderAvailable: Boolean
        get() = decoderName != null
}

data class MediaPreflightReport(
    val tracks: List<MediaTrackAnalysis>,
    val durationMs: Long?,
    val videoTracks: Int,
    val audioTracks: Int,
    val unsupportedTrackCount: Int
)

object MediaFileAnalyzer {
    suspend fun analyze(context: Context, uri: Uri): MediaPreflightReport =
        withContext(Dispatchers.IO) {
            require(uri.scheme == "content" || uri.scheme == "file") {
                "Only local content and file URIs can be inspected before playback."
            }
            val extractor = MediaExtractor()
            try {
                when (uri.scheme) {
                    "content" -> {
                        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                            ?: throw IllegalStateException("Media file could not be opened.")
                        descriptor.use { extractor.setDataSource(it.fileDescriptor) }
                    }
                    "file" -> extractor.setDataSource(uri.path ?: throw IllegalArgumentException("Missing file path."))
                }

                val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
                val tracks = (0 until extractor.trackCount).map { index ->
                    val format = extractor.getTrackFormat(index)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty().lowercase(Locale.ROOT)
                    val kind = mediaTrackKindOf(mime)
                    val decoder = if (kind == MediaTrackKind.OTHER || mime.isBlank()) null
                        else runCatching { codecList.findDecoderForFormat(format) }.getOrNull()
                    MediaTrackAnalysis(
                        index = index,
                        kind = kind,
                        mimeType = mime,
                        decoderName = decoder,
                        width = format.intOrNull(MediaFormat.KEY_WIDTH),
                        height = format.intOrNull(MediaFormat.KEY_HEIGHT),
                        frameRate = format.floatOrNull(MediaFormat.KEY_FRAME_RATE),
                        bitRate = format.intOrNull(MediaFormat.KEY_BIT_RATE),
                        sampleRate = format.intOrNull(MediaFormat.KEY_SAMPLE_RATE),
                        channelCount = format.intOrNull(MediaFormat.KEY_CHANNEL_COUNT),
                        language = runCatching { format.getString(MediaFormat.KEY_LANGUAGE) }.getOrNull(),
                        profile = format.intOrNull(MediaFormat.KEY_PROFILE),
                        level = format.intOrNull(MediaFormat.KEY_LEVEL)
                    )
                }
                val durationUs = tracks.mapNotNull { track ->
                    runCatching {
                        val format = extractor.getTrackFormat(track.index)
                        if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else null
                    }.getOrNull()
                }.maxOrNull()
                MediaPreflightReport(
                    tracks = tracks,
                    durationMs = durationUs?.takeIf { it > 0L }?.div(1_000L),
                    videoTracks = tracks.count { it.kind == MediaTrackKind.VIDEO },
                    audioTracks = tracks.count { it.kind == MediaTrackKind.AUDIO },
                    unsupportedTrackCount = tracks.count { it.kind != MediaTrackKind.OTHER && !it.decoderAvailable }
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                extractor.release()
            }
        }

    private fun MediaFormat.intOrNull(key: String): Int? =
        runCatching { if (containsKey(key)) getInteger(key) else null }.getOrNull()

    private fun MediaFormat.floatOrNull(key: String): Float? =
        runCatching { if (containsKey(key)) getFloat(key) else null }.getOrNull()
}
