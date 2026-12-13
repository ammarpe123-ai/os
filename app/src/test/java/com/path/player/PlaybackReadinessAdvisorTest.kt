package com.path.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackReadinessAdvisorTest {
    @Test
    fun missingDecoderIsUnsupported() {
        val result = PlaybackReadinessAdvisor.assess(report(track(decoderName = null)))
        assertEquals(PlaybackReadiness.UNSUPPORTED, result.readiness)
        assertTrue(result.recommendations.isNotEmpty())
    }

    @Test
    fun demandingVideoIsCautionRatherThanGuaranteedFailure() {
        val result = PlaybackReadinessAdvisor.assess(
            report(track(width = 7680, height = 4320, frameRate = 120f, bitRate = 100_000_000))
        )
        assertEquals(PlaybackReadiness.CAUTION, result.readiness)
        assertTrue(result.findings.size >= 2)
    }

    @Test
    fun ordinaryVideoWithDecoderIsReady() {
        val result = PlaybackReadinessAdvisor.assess(report(track()))
        assertEquals(PlaybackReadiness.READY, result.readiness)
    }

    @Test
    fun highChannelAudioAddsCaution() {
        val audio = track(kind = MediaTrackKind.AUDIO, width = null, height = null, channelCount = 8)
        val result = PlaybackReadinessAdvisor.assess(report(audio))
        assertEquals(PlaybackReadiness.CAUTION, result.readiness)
    }

    private fun report(track: MediaTrackAnalysis) = MediaPreflightReport(
        tracks = listOf(track),
        durationMs = 60_000L,
        videoTracks = if (track.kind == MediaTrackKind.VIDEO) 1 else 0,
        audioTracks = if (track.kind == MediaTrackKind.AUDIO) 1 else 0,
        unsupportedTrackCount = if (track.decoderAvailable) 0 else 1
    )

    private fun track(
        decoderName: String? = "c2.android.avc.decoder",
        kind: MediaTrackKind = MediaTrackKind.VIDEO,
        width: Int? = 1920,
        height: Int? = 1080,
        frameRate: Float? = 30f,
        bitRate: Int? = 8_000_000,
        channelCount: Int? = null
    ) = MediaTrackAnalysis(
        index = 0,
        kind = kind,
        mimeType = if (kind == MediaTrackKind.VIDEO) "video/avc" else "audio/mp4a-latm",
        decoderName = decoderName,
        width = width,
        height = height,
        frameRate = frameRate,
        bitRate = bitRate,
        sampleRate = if (kind == MediaTrackKind.AUDIO) 48_000 else null,
        channelCount = channelCount,
        language = null,
        profile = null,
        level = null
    )
}
