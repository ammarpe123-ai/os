package com.path.player.os4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCapabilityReportTest {

    private val report = MediaCapabilityReport(
        videoCodecs = listOf(
            VideoCodecCapability(MediaCodecNames.H264, hardwareDecode = true, softwareDecode = true),
            VideoCodecCapability(MediaCodecNames.HEVC, hardwareDecode = true, softwareDecode = true, hdr = true),
            VideoCodecCapability(MediaCodecNames.AV1, hardwareDecode = false, softwareDecode = false)
        ),
        audioCodecs = listOf(
            AudioCodecCapability(MediaCodecNames.AAC, decode = true),
            AudioCodecCapability(MediaCodecNames.OPUS, decode = false)
        ),
        containerParsers = setOf(MediaContainer.MP4, MediaContainer.MKV),
        hdrSupported = true,
        pictureInPictureSupported = true,
        backgroundAudioSupported = true,
        supportedAbis = listOf("arm64-v8a"),
        probedOnApi = 34
    )

    @Test
    fun `codec support reflects the probed decoders`() {
        assertTrue(report.supportsVideoCodec(MediaCodecNames.H264))
        assertTrue(report.hasHardwareDecoder(MediaCodecNames.HEVC))
        assertFalse(report.supportsVideoCodec(MediaCodecNames.AV1))
        assertFalse(report.hasHardwareDecoder(MediaCodecNames.AV1))
        assertNull(report.videoCodec("Unknown"))
    }

    @Test
    fun `audio support is explicit`() {
        assertTrue(report.supportsAudioCodec(MediaCodecNames.AAC))
        assertFalse(report.supportsAudioCodec(MediaCodecNames.OPUS))
    }

    @Test
    fun `container support matches the parser set`() {
        assertTrue(report.supportsContainer(MediaContainer.MP4))
        assertFalse(report.supportsContainer(MediaContainer.AVI))
        assertTrue(report.supportsContainerExtension("mkv"))
        assertTrue(report.supportsContainerExtension(".MP4"))
        assertFalse(report.supportsContainerExtension("flv"))
        assertNull(MediaContainer.fromExtension("flv"))
    }

    @Test
    fun `summary lists playable, hardware and unavailable codecs`() {
        val text = report.summaryLines().joinToString("\n")
        assertTrue(text.contains(MediaCodecNames.H264))
        assertTrue(text.contains("بدون رمزگشا"))
        assertTrue(text.contains("HDR"))
    }

    @Test
    fun `unknown report is conservative`() {
        val unknown = MediaCapabilityReport.unknown(apiLevel = 26, abis = listOf("armeabi-v7a"))
        assertTrue(unknown.playableVideoCodecs.isEmpty())
        assertFalse(unknown.hdrSupported)
        assertFalse(unknown.supportsContainer(MediaContainer.MP4))
        assertEquals(26, unknown.probedOnApi)
    }
}
