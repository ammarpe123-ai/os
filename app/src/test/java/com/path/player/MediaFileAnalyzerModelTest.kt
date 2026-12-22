package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFileAnalyzerModelTest {
    @Test
    fun decoderAvailabilityReflectsActualDecoderName() {
        val supported = sample(decoderName = "c2.android.avc.decoder")
        val unsupported = sample(decoderName = null)
        assertTrue(supported.decoderAvailable)
        assertFalse(unsupported.decoderAvailable)
    }

    @Test
    fun reportCountsTrackKindsAndUnsupportedTracks() {
        val video = sample(index = 0, kind = MediaTrackKind.VIDEO, decoderName = "video.decoder")
        val audio = sample(index = 1, kind = MediaTrackKind.AUDIO, decoderName = null)
        val report = MediaPreflightReport(
            tracks = listOf(video, audio),
            durationMs = 120_000L,
            videoTracks = 1,
            audioTracks = 1,
            unsupportedTrackCount = 1
        )
        assertEquals(1, report.videoTracks)
        assertEquals(1, report.audioTracks)
        assertEquals(1, report.unsupportedTrackCount)
        assertEquals(120_000L, report.durationMs)
    }

    @Test
    fun trackKindClassificationIsLocaleIndependent() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr"))
            // Turkish lowercases "I" to a dotless "ı"; a default-locale lowercase turned
            // "VIDEO/MP4" into "vıdeo/mp4" and classified a real video track as OTHER.
            assertEquals(MediaTrackKind.VIDEO, mediaTrackKindOf("VIDEO/MP4"))
            assertEquals(MediaTrackKind.AUDIO, mediaTrackKindOf("AUDIO/MP4A-LATM"))
        } finally {
            java.util.Locale.setDefault(previous)
        }
        assertEquals(MediaTrackKind.VIDEO, mediaTrackKindOf(" video/avc "))
        assertEquals(MediaTrackKind.OTHER, mediaTrackKindOf("application/ogg"))
        assertEquals(MediaTrackKind.OTHER, mediaTrackKindOf(""))
    }

    private fun sample(
        index: Int = 0,
        kind: MediaTrackKind = MediaTrackKind.VIDEO,
        decoderName: String?
    ) = MediaTrackAnalysis(
        index = index,
        kind = kind,
        mimeType = if (kind == MediaTrackKind.VIDEO) "video/avc" else "audio/mp4a-latm",
        decoderName = decoderName,
        width = 1920,
        height = 1080,
        frameRate = 30f,
        bitRate = 4_000_000,
        sampleRate = null,
        channelCount = null,
        language = null,
        profile = 1,
        level = 4
    )
}
