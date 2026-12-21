package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscodePlanTest {

    private fun request(
        width: Int = 1920,
        height: Int = 1080,
        durationMs: Long = 60_000L,
        longEdge: Int? = null,
        trimStart: Long = 0L,
        trimEnd: Long? = null
    ) = TranscodeRequest(
        sourceDurationMs = durationMs,
        sourceWidth = width,
        sourceHeight = height,
        targetLongEdge = longEdge,
        trimStartMs = trimStart,
        trimEndMs = trimEnd
    )

    @Test
    fun `keeps source dimensions when no target is set`() {
        assertEquals(1920 to 1080, request().outputDimensions())
    }

    @Test
    fun `downscales to requested long edge preserving aspect ratio`() {
        assertEquals(1280 to 720, request(longEdge = 1280).outputDimensions())
        assertEquals(854 to 480, request(longEdge = 854).outputDimensions())
    }

    @Test
    fun `portrait source keeps its orientation when scaled`() {
        assertEquals(720 to 1280, request(width = 1080, height = 1920, longEdge = 1280).outputDimensions())
    }

    @Test
    fun `rounds odd dimensions up to even numbers`() {
        val (w, h) = request(width = 1919, height = 1079).outputDimensions()
        assertEquals(0, w % 2)
        assertEquals(0, h % 2)
    }

    @Test
    fun `larger long edge than source does not upscale`() {
        assertEquals(1920 to 1080, request(longEdge = 3840).outputDimensions())
    }

    @Test
    fun `trim reduces the output duration`() {
        val trimmed = request(durationMs = 60_000L, trimStart = 10_000L, trimEnd = 40_000L)
        assertEquals(30_000L, trimmed.outputDurationMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a trim shorter than the minimum`() {
        request(trimStart = 10_000L, trimEnd = 10_200L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a trim past the media duration`() {
        request(durationMs = 60_000L, trimStart = 10_000L, trimEnd = 90_000L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects an out-of-range long edge`() {
        request(longEdge = 8_000)
    }

    @Test
    fun `capability reports only probed encoders`() {
        val capability = TranscodeCapability(
            encoderMimes = setOf(TranscodeVideoCodec.H264.mime, TranscodeAudioCodec.AAC.mime)
        )
        assertTrue(capability.supports(TranscodeVideoCodec.H264))
        assertFalse(capability.supports(TranscodeVideoCodec.AV1))
        assertTrue(capability.supports(TranscodeAudioCodec.AAC))
        assertFalse(capability.supports(TranscodeAudioCodec.OPUS))
        assertTrue(capability.isSupported(request()))
    }

    @Test
    fun `unsupported video codec makes the plan unsupported`() {
        val capability = TranscodeCapability(encoderMimes = setOf(TranscodeAudioCodec.AAC.mime))
        assertFalse(capability.isSupported(request()))
    }

    @Test
    fun `removing audio makes the audio encoder irrelevant`() {
        val capability = TranscodeCapability(encoderMimes = setOf(TranscodeVideoCodec.H264.mime))
        val plan = TranscodeRequest(
            sourceDurationMs = 10_000L,
            sourceWidth = 1280,
            sourceHeight = 720,
            removeAudio = true
        )
        assertTrue(capability.isSupported(plan))
    }

    @Test
    fun `estimate scales with duration and bitrate`() {
        val short = TranscodeEstimator.estimateBytes(request(durationMs = 10_000L))
        val long = TranscodeEstimator.estimateBytes(request(durationMs = 20_000L))
        assertTrue(long > short)
        assertTrue(short > 0L)
    }
}
