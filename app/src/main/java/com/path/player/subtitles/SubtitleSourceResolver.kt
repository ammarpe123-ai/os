package com.path.player.subtitles

import java.util.Locale

/** Resolved, validated metadata used consistently by import, playback and timing controls. */
data class SubtitleSourceDescriptor(
    val extension: String,
    val media3MimeType: String,
    val format: SubtitleFormat?
) {
    val supportsTimingOffset: Boolean get() = format != null
}

/** Resolves SAF display names and provider MIME types without guessing unsupported formats. */
object SubtitleSourceResolver {
    private val byExtension = mapOf(
        "srt" to SubtitleSourceDescriptor("srt", "application/x-subrip", SubtitleFormat.SRT),
        "vtt" to SubtitleSourceDescriptor("vtt", "text/vtt", SubtitleFormat.WEBVTT),
        "ass" to SubtitleSourceDescriptor("ass", "text/x-ssa", null),
        "ssa" to SubtitleSourceDescriptor("ssa", "text/x-ssa", null),
        "ttml" to SubtitleSourceDescriptor("ttml", "application/ttml+xml", null),
        // .xml is accepted only when the document itself has a TTML root.
        "xml" to SubtitleSourceDescriptor("xml", "application/ttml+xml", null)
    )
    private val byMimeType = mapOf(
        "application/x-subrip" to byExtension.getValue("srt"),
        "application/srt" to byExtension.getValue("srt"),
        "text/srt" to byExtension.getValue("srt"),
        "text/vtt" to byExtension.getValue("vtt"),
        "text/x-ssa" to byExtension.getValue("ssa"),
        "application/x-ssa" to byExtension.getValue("ssa"),
        "text/x-ass" to byExtension.getValue("ass"),
        "application/x-ass" to byExtension.getValue("ass"),
        "application/ttml+xml" to byExtension.getValue("ttml"),
        "application/x-ttml+xml" to byExtension.getValue("ttml")
    )

    fun resolve(displayName: String?, mimeType: String?): SubtitleSourceDescriptor? {
        val normalizedName = displayName?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()
        val extension = normalizedName
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }
        val fromExtension = extension?.let(byExtension::get)
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        val fromMime = normalizedMime?.let(byMimeType::get)

        if (extension != null && fromExtension == null && fromMime != null) return null
        if (fromExtension != null && fromMime != null &&
            fromExtension.media3MimeType != fromMime.media3MimeType
        ) return null

        return fromExtension ?: fromMime
    }
}
