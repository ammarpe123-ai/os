package com.path.player.subtitles.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiarizationWindowAssemblerTest {

    private fun samples(count: Int, value: Short = 1_000): ShortArray = ShortArray(count) { value }

    @Test
    fun `window timestamps follow contiguous buffer offsets`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 16_000,
            sampleRateHz = 16_000,
            maxWindows = 10
        )
        assembler.pushPcm16(samples(8_000), 8_000, bufferStartMs = 0L)
        assembler.pushPcm16(samples(8_000), 8_000, bufferStartMs = 500L)
        assembler.finish()

        val window = assembler.windows().single()
        assertEquals(0L, window.startMs)
        assertEquals(1_000L, window.endMs)
        assertEquals(16_000, window.samples.size)
    }

    @Test
    fun `a nonzero first PTS is preserved instead of rebasing to zero`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 16_000,
            sampleRateHz = 16_000,
            maxWindows = 10
        )
        assembler.pushPcm16(samples(16_000), 16_000, bufferStartMs = 5_000L)
        assembler.finish()

        val window = assembler.windows().single()
        assertEquals(5_000L, window.startMs)
        assertEquals(6_000L, window.endMs)
    }

    @Test
    fun `a PTS gap flushes the pending window and later windows keep the real timestamp`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 16_000,
            sampleRateHz = 16_000,
            maxWindows = 10
        )
        assembler.pushPcm16(samples(8_000), 8_000, bufferStartMs = 0L)
        assembler.pushPcm16(samples(8_000), 8_000, bufferStartMs = 2_000L)
        assembler.finish()

        val windows = assembler.windows()
        assertEquals(2, windows.size)
        assertEquals(0L, windows[0].startMs)
        assertEquals(500L, windows[0].endMs)
        assertEquals(2_000L, windows[1].startMs)
        assertEquals(2_500L, windows[1].endMs)
    }

    @Test
    fun `a backwards PTS jump does not compress later timestamps`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 16_000,
            sampleRateHz = 16_000,
            maxWindows = 10
        )
        assembler.pushPcm16(samples(8_000), 8_000, bufferStartMs = 10_000L)
        assembler.pushPcm16(samples(8_000), 8_000, bufferStartMs = 1_000L)
        assembler.finish()

        val windows = assembler.windows()
        assertEquals(2, windows.size)
        assertEquals(10_000L, windows[0].startMs)
        assertEquals(1_000L, windows[1].startMs)
        assertEquals(1_500L, windows[1].endMs)
    }

    @Test
    fun `a short trailing tail is discarded and not reported as truncation`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 16_000,
            sampleRateHz = 16_000,
            maxWindows = 10
        )
        assembler.pushPcm16(samples(4_000), 4_000, bufferStartMs = 0L)
        assembler.finish()

        assertTrue(assembler.windows().isEmpty())
        assertFalse(assembler.truncated)
    }

    @Test
    fun `reaching the window cap marks the analysis truncated`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 1_000,
            sampleRateHz = 16_000,
            maxWindows = 2
        )
        val more = assembler.pushPcm16(samples(3_000), 3_000, bufferStartMs = 0L)

        assertFalse(more)
        assertEquals(2, assembler.windowCount)
        assertTrue(assembler.truncated)
    }

    @Test
    fun `hitting the window cap exactly still reports truncation`() {
        val assembler = DiarizationWindowAssembler(
            windowSamples = 1_000,
            sampleRateHz = 16_000,
            maxWindows = 2
        )
        val more = assembler.pushPcm16(samples(2_000), 2_000, bufferStartMs = 0L)

        assertFalse(more)
        assertEquals(2, assembler.windowCount)
        assertTrue(assembler.truncated)
    }
}
