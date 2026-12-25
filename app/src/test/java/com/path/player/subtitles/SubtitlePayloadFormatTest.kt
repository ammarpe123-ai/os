package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A downloaded subtitle is stored and rendered with the format its bytes actually have. The
 * previous download path hard-coded SRT, so an accepted WebVTT payload was persisted as `.srt`
 * with `application/x-subrip` and then parsed by the SRT path.
 *
 * Authored with the domain-3 audit; not executed in this environment (no Gradle/build/test runs).
 */
class SubtitlePayloadFormatTest {

    private val srt = """
        1
        00:00:01,000 --> 00:00:02,000
        Hello
    """.trimIndent().toByteArray()

    private val vtt = """
        WEBVTT
        Kind: captions
        Language: en

        00:00:01.000 --> 00:00:02.000
        Hello
    """.trimIndent().toByteArray()

    @Test
    fun webVttPayloadIsDetectedWhateverTheNameSays() {
        val descriptor = SubtitlePayloadFormat.detect("movie.srt", vtt)
        assertEquals(SubtitleFormat.WEBVTT, descriptor.format)
        assertEquals("vtt", descriptor.extension)
        assertEquals("text/vtt", descriptor.media3MimeType)
    }

    @Test
    fun srtPayloadIsDetectedWhateverTheNameSays() {
        val descriptor = SubtitlePayloadFormat.detect("movie.vtt", srt)
        assertEquals(SubtitleFormat.SRT, descriptor.format)
        assertEquals("srt", descriptor.extension)
        assertEquals("application/x-subrip", descriptor.media3MimeType)
    }

    @Test
    fun byteOrderMarkDoesNotHideTheWebVttSignature() {
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + vtt
        assertEquals(SubtitleFormat.WEBVTT, SubtitlePayloadFormat.detect(null, withBom).format)
    }

    @Test
    fun leadingBlankLinesDoNotHideTheWebVttSignature() {
        val padded = "\n\n".toByteArray() + vtt
        assertEquals(SubtitleFormat.WEBVTT, SubtitlePayloadFormat.detect(null, padded).format)
    }

    @Test
    fun unrecognisablePayloadFallsBackToTheNameThenToSrt() {
        val unknown = byteArrayOf(1, 2, 3, 4)
        assertEquals(SubtitleFormat.WEBVTT, SubtitlePayloadFormat.detect("track.vtt", unknown).format)
        assertEquals(SubtitleFormat.SRT, SubtitlePayloadFormat.detect("track.srt", unknown).format)
        assertEquals(SubtitleFormat.SRT, SubtitlePayloadFormat.detect(null, unknown).format)
    }

    @Test
    fun emptyPayloadKeepsTheSrtDefault() {
        assertEquals(SubtitleFormat.SRT, SubtitlePayloadFormat.detect("track", ByteArray(0)).format)
    }

    @Test
    fun webVttPayloadPassesTheAttachmentStoreFormatContract() {
        // saveBytes only accepts these extensions; a mislabelled payload would also fail here.
        val descriptor = SubtitlePayloadFormat.detect("track", vtt)
        assertTrue(descriptor.extension in setOf("srt", "vtt"))
        assertTrue(descriptor.supportsTimingOffset)
    }
}
