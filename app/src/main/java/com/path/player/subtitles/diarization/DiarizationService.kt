package com.path.player.subtitles.diarization

import android.content.Context
import android.net.Uri
import com.path.player.studio.asr.AudioPcmDecoder
import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android glue that turns a real media file into speaker-attributed segments.
 *
 * It streams the file's audio through [AudioPcmDecoder] (16 kHz mono PCM16), slices it into fixed
 * windows with wall-clock timestamps, runs [DiarizationPipeline], and maps the result onto subtitle
 * cues. The window count is bounded so a multi-hour film cannot exhaust memory; the UI must say the
 * analysis is capped rather than pretend it covered everything.
 */
object DiarizationService {

    data class Result(
        val report: DiarizationReport,
        val cueSpeakers: List<Int>,
        val truncated: Boolean
    )

    suspend fun analyze(
        context: Context,
        uri: Uri,
        cues: List<SubtitleCue>,
        options: DiarizationOptions = DiarizationOptions(),
        windowMs: Long = 1_500L,
        maxWindows: Int = 400,
        onProgress: (Float) -> Unit = {}
    ): Result = withContext(Dispatchers.Default) {
        val sampleRate = 16_000
        val windowSamples = (sampleRate * windowMs / 1_000L).toInt().coerceAtLeast(1)
        val segments = ArrayList<AudioSegment>(maxWindows)
        val buffer = ShortArray(windowSamples)
        var filled = 0
        var windowIndex = 0
        var baseMs = -1L
        var truncated = false

        AudioPcmDecoder.decode(
            context = context,
            uri = uri,
            onProgress = onProgress,
            onPcm16Mono = { samples, count, presentationTimeUs ->
                if (baseMs < 0L) baseMs = (presentationTimeUs / 1_000L).coerceAtLeast(0L)
                var offset = 0
                while (offset < count) {
                    if (segments.size >= maxWindows) {
                        truncated = true
                        return@decode
                    }
                    val copy = minOf(count - offset, windowSamples - filled)
                    System.arraycopy(samples, offset, buffer, filled, copy)
                    filled += copy
                    offset += copy
                    if (filled == windowSamples) {
                        val startMs = baseMs + windowIndex * windowMs
                        val floats = FloatArray(windowSamples) { buffer[it] / 32_768f }
                        segments += AudioSegment(startMs, startMs + windowMs, floats)
                        windowIndex++
                        filled = 0
                    }
                }
            }
        )

        if (filled >= (windowSamples / 2) && segments.size < maxWindows) {
            val startMs = baseMs.coerceAtLeast(0L) + windowIndex * windowMs
            val floats = FloatArray(filled) { buffer[it] / 32_768f }
            segments += AudioSegment(startMs, startMs + (filled * 1_000L / sampleRate), floats)
        }

        val report = DiarizationPipeline.diarize(segments, sampleRate, options)
        Result(report, DiarizationPipeline.assignToCues(cues, report), truncated)
    }
}
