package com.path.player.studio.asr

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri

/** Real audio-track metadata read from the container. */
data class MediaAudioLayout(
    val tracks: List<AudioTrackCandidate>,
    val durationMs: Long
) {
    /** Distinct declared languages of the selectable audio tracks, normalized to base codes. */
    fun declaredLanguages(): Set<String> =
        tracks.mapNotNull { SpokenLanguageDetector.normalizeTag(it.languageTag) }.toSet()
}

/**
 * Reads audio-track language tags and the container duration with MediaExtractor.
 *
 * A declared tag is real container metadata, not a guess. Many files omit it; the
 * caller must then fall back to acoustic evidence instead of inventing a language.
 */
object AudioTrackInspector {
    fun inspect(context: Context, uri: Uri): MediaAudioLayout {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val tracks = ArrayList<AudioTrackCandidate>(2)
            var durationMs = 0L
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.stringOrNull(MediaFormat.KEY_MIME).orEmpty()
                if (!mime.startsWith("audio/")) continue
                val durationUs = format.longOrNull(MediaFormat.KEY_DURATION) ?: 0L
                if (durationUs > durationMs * 1000L) durationMs = durationUs / 1000L
                tracks += AudioTrackCandidate(
                    index = index,
                    mimeType = mime,
                    languageTag = format.stringOrNull(MediaFormat.KEY_LANGUAGE),
                    isDefault = format.intOrNull(MediaFormat.KEY_IS_DEFAULT) == 1 ||
                        format.intOrNull("isDefault") == 1,
                    channelCount = format.intOrNull(MediaFormat.KEY_CHANNEL_COUNT) ?: 0,
                    isAutoselect = format.intOrNull(MediaFormat.KEY_IS_AUTOSELECT) != 0
                )
            }
            return MediaAudioLayout(tracks, durationMs)
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun MediaFormat.intOrNull(key: String): Int? =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrNull() else null

    private fun MediaFormat.longOrNull(key: String): Long? =
        if (containsKey(key)) runCatching { getLong(key) }.getOrNull() else null

    private fun MediaFormat.stringOrNull(key: String): String? =
        if (containsKey(key)) runCatching { getString(key) }.getOrNull() else null
}
