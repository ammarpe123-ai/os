package com.path.player.subtitles

/**
 * Identifies the real format of subtitle bytes that were not chosen through the system file
 * picker, for example a track downloaded from a subtitle server.
 *
 * The bytes are authoritative: a WebVTT document always opens with the `WEBVTT` signature and an
 * SRT document always contains an SRT timestamp line. A remote `fileName` (and a destination name
 * the user can rename) is only a tiebreaker, so a WebVTT payload can never be stored, rendered or
 * re-parsed as SRT just because the caller assumed SRT.
 *
 * Only SRT and WebVTT are reported: those are the two formats this app can parse and rewrite, and
 * an unrecognisable payload keeps the SRT default the caller already used instead of introducing a
 * new rejection path.
 */
object SubtitlePayloadFormat {
    private val WEBVTT_SIGNATURE = Regex("^\\s*WEBVTT(\\s|$)")
    private val SRT_TIMESTAMP = Regex(
        """(?m)^\s*\d{1,2}:\d{2}:\d{2}[,.]\d{3}\s+-->\s*\d{1,2}:\d{2}:\d{2}[,.]\d{3}"""
    )

    private val SRT_DESCRIPTOR =
        SubtitleSourceDescriptor("srt", "application/x-subrip", SubtitleFormat.SRT)
    private val WEBVTT_DESCRIPTOR =
        SubtitleSourceDescriptor("vtt", "text/vtt", SubtitleFormat.WEBVTT)

    fun detect(displayName: String?, bytes: ByteArray): SubtitleSourceDescriptor {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        if (WEBVTT_SIGNATURE.containsMatchIn(text)) return WEBVTT_DESCRIPTOR
        if (SRT_TIMESTAMP.containsMatchIn(text)) return SRT_DESCRIPTOR
        val named = SubtitleSourceResolver.resolve(displayName, null)
        return if (named?.format == SubtitleFormat.WEBVTT) WEBVTT_DESCRIPTOR else SRT_DESCRIPTOR
    }
}
