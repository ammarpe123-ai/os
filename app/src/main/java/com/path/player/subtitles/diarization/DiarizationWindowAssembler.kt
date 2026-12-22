package com.path.player.subtitles.diarization

/** One fixed-size analysis window with timestamps derived from the decoded stream PTS. */
data class DiarizationWindow(
    val startMs: Long,
    val endMs: Long,
    val samples: FloatArray
) {
    init {
        require(startMs >= 0L && endMs > startMs) { "Diarization window timing is invalid." }
        require(samples.isNotEmpty()) { "Diarization window cannot be empty." }
    }
}

/**
 * Slices decoded PCM into fixed-size windows without assuming the stream is contiguous.
 *
 * Every window start comes from the presentation timestamp of the first sample it contains,
 * and its end from the last sample. A PTS gap or a backwards jump flushes the pending window
 * before the new timestamp, so a discontinuity cannot silently compress later timestamps.
 * Pure and Android-free so PTS drift can be unit-tested.
 */
class DiarizationWindowAssembler(
    private val windowSamples: Int,
    private val sampleRateHz: Int,
    private val maxWindows: Int,
    private val minPartialSamples: Int = windowSamples / 2,
    private val gapToleranceMs: Long = DEFAULT_GAP_TOLERANCE_MS
) {
    init {
        require(windowSamples > 0 && sampleRateHz > 0 && maxWindows > 0)
        require(minPartialSamples in 0..windowSamples)
        require(gapToleranceMs >= 0L)
    }

    private val buffer = FloatArray(windowSamples)
    private var filled = 0
    private var windowStartMs = -1L
    private var lastSampleEndMs = -1L
    private val windows = ArrayList<DiarizationWindow>(maxWindows)

    var truncated: Boolean = false
        private set

    val windowCount: Int get() = windows.size

    /**
     * Appends PCM16 mono samples whose first sample starts at [bufferStartMs].
     * Returns false once [maxWindows] is reached; the caller should stop decoding.
     */
    fun pushPcm16(samples: ShortArray, count: Int, bufferStartMs: Long): Boolean {
        require(count in 0..samples.size)
        if (count == 0) return windowCapNotReached()
        var offset = 0
        while (offset < count) {
            if (windows.size >= maxWindows) {
                truncated = true
                return false
            }
            val sampleStartMs = bufferStartMs + offset * 1_000L / sampleRateHz
            if (filled > 0 && isDiscontinuity(sampleStartMs)) {
                flushPartial()
                if (windows.size >= maxWindows) {
                    truncated = true
                    return false
                }
            }
            if (filled == 0) windowStartMs = sampleStartMs
            val copy = minOf(count - offset, windowSamples - filled)
            for (index in 0 until copy) {
                buffer[filled + index] = samples[offset + index] / 32_768f
            }
            filled += copy
            offset += copy
            lastSampleEndMs = bufferStartMs + offset * 1_000L / sampleRateHz
            if (filled == windowSamples) {
                appendWindow(windowStartMs, lastSampleEndMs)
                filled = 0
                windowStartMs = -1L
            }
        }
        // Reaching the cap means the caller must stop decoding. Mark it as truncation here too:
        // the exact-boundary case used to return false without flagging, so the service stopped
        // early while still reporting a complete analysis.
        return windowCapNotReached()
    }

    private fun windowCapNotReached(): Boolean {
        if (windows.size >= maxWindows) {
            truncated = true
            return false
        }
        return true
    }

    /** Flushes a long-enough trailing window. A very short tail is discarded, not guessed. */
    fun finish() {
        if (filled <= 0) return
        if (filled >= minPartialSamples && windows.size < maxWindows) {
            appendWindow(windowStartMs, lastSampleEndMs)
        } else if (windows.size >= maxWindows) {
            truncated = true
        }
        filled = 0
        windowStartMs = -1L
    }

    fun windows(): List<DiarizationWindow> = windows.toList()

    private fun isDiscontinuity(sampleStartMs: Long): Boolean {
        val expected = lastSampleEndMs
        if (expected < 0L) return false
        val delta = sampleStartMs - expected
        return delta > gapToleranceMs || delta < -gapToleranceMs
    }

    private fun flushPartial() {
        if (filled > 0 && windows.size < maxWindows) {
            appendWindow(windowStartMs, lastSampleEndMs)
        }
        filled = 0
        windowStartMs = -1L
    }

    private fun appendWindow(startMs: Long, endMs: Long) {
        if (windows.size >= maxWindows) {
            truncated = true
            return
        }
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 1L)
        windows += DiarizationWindow(safeStart, safeEnd, buffer.copyOf(filled))
    }

    companion object {
        const val DEFAULT_GAP_TOLERANCE_MS = 250L
    }
}
