package com.path.player.studio.asr

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.vosk.Model
import org.vosk.Recognizer
import java.io.Closeable
import java.io.File

/** Words recognized inside one bounded probe window, with absolute media timing. */
data class ProbeWindowResult(
    val window: ProbeWindow,
    val words: List<AsrWord>,
    val speechDurationMs: Long,
    val meanConfidence: Float?
) {
    val text: String get() = words.joinToString(" ") { it.text }.trim()
}

/**
 * Runs one installed Vosk model over short audio windows without transcribing the whole file.
 *
 * The model is loaded once per probe session and a fresh recognizer is used per window, so
 * language identification stays bounded in time and memory. This is real inference; a failure
 * to load the native library or model is surfaced, never hidden behind a guessed language.
 */
class VoskProbeSession(
    private val modelDirectory: File,
    private val maxWordsPerWindow: Int = 5_000
) : Closeable {
    private var model: Model? = null

    suspend fun transcribeWindow(
        context: Context,
        uri: Uri,
        window: ProbeWindow,
        preferredAudioTrackIndex: Int? = null
    ): ProbeWindowResult = withContext(Dispatchers.Default) {
        require(window.durationMs > 0L)
        val loaded = model ?: try {
            Model(modelDirectory.absolutePath).also { model = it }
        } catch (failure: Exception) {
            throw IllegalStateException(
                "بارگذاری مدل Vosk برای تشخیص زبان ناموفق بود: ${failure.message ?: "مدل ناقص است."}",
                failure
            )
        }
        val recognizer = try {
            Recognizer(loaded, SAMPLE_RATE.toFloat()).apply { setWords(true) }
        } catch (failure: Exception) {
            throw IllegalStateException("ساخت موتور Vosk برای تشخیص زبان ناموفق بود.", failure)
        }
        val words = ArrayList<AsrWord>(64)
        var firstPtsUs = -1L
        try {
            AudioPcmDecoder.decode(
                context = context,
                uri = uri,
                startPositionMs = window.startMs,
                maxDurationMs = window.durationMs,
                preferredAudioTrackIndex = preferredAudioTrackIndex,
                onProgress = {},
                onPcm16Mono = { samples, count, presentationTimeUs ->
                    if (firstPtsUs < 0L) firstPtsUs = presentationTimeUs.coerceAtLeast(0L)
                    if (recognizer.acceptWaveForm(samples, count)) {
                        append(words, VoskResultParser.parse(recognizer.result), maxWordsPerWindow)
                    }
                }
            )
            append(words, VoskResultParser.parse(recognizer.finalResult), maxWordsPerWindow)
        } finally {
            runCatching { recognizer.close() }
        }
        val baseMs = if (firstPtsUs > 0L) firstPtsUs / 1000L else window.startMs
        val absolute = words.map {
            it.copy(startMs = it.startMs + baseMs, endMs = it.endMs + baseMs)
        }.filter { it.startMs >= window.startMs && it.startMs < window.endMs }
        val speechMs = absolute.sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }
        val confidences = absolute.mapNotNull { it.confidence }
        ProbeWindowResult(
            window = window,
            words = absolute,
            speechDurationMs = speechMs,
            meanConfidence = confidences.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        )
    }

    override fun close() {
        runCatching { model?.close() }
        model = null
    }

    private fun append(target: MutableList<AsrWord>, batch: List<AsrWord>, cap: Int) {
        batch.forEach { word ->
            if (target.size >= cap) return@forEach
            AsrWordTimeline.append(target, word, offsetMs = 0L, maxWords = cap)
        }
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
    }
}
