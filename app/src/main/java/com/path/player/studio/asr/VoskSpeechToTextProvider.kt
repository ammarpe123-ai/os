package com.path.player.studio.asr

import android.content.Context
import android.net.Uri
import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.SpeechToTextProvider
import com.path.player.studio.TranscriptionRequest
import com.path.player.studio.TranscriptionResult
import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File

/**
 * Real offline speech-to-text backed by Vosk (Apache-2.0).
 *
 * Audio is decoded from the selected local media file and fed to the recognizer
 * as 16 kHz mono PCM. Word timestamps are offset by the decoded stream start so
 * cues remain absolute even after a resume seek.
 */
class VoskSpeechToTextProvider(
    private val context: Context,
    private val model: InstalledLocalModel,
    private val modelDirectory: File
) : SpeechToTextProvider {
    override val id: String = PROVIDER_ID
    override val displayName: String = "Vosk (offline)"
    override val requiresNetwork: Boolean = false

    override suspend fun transcribe(
        request: TranscriptionRequest,
        onProgress: (Float) -> Unit,
        onWords: (List<AsrWord>) -> Unit
    ): TranscriptionResult = withContext(Dispatchers.Default) {
        require(modelDirectory.isDirectory) { "پوشهٔ مدل Vosk پیدا نشد." }
        val voskModel = try {
            Model(modelDirectory.absolutePath)
        } catch (failure: Exception) {
            throw IllegalStateException("بارگذاری مدل Vosk ناموفق بود: ${failure.message ?: "فایل مدل ناقص است."}", failure)
        }
        val recognizer = try {
            Recognizer(voskModel, SAMPLE_RATE.toFloat()).apply { setWords(true) }
        } catch (failure: Exception) {
            runCatching { voskModel.close() }
            throw IllegalStateException("ساخت موتور Vosk ناموفق بود: ${failure.message ?: "حافظه کافی نیست."}", failure)
        }

        val words = ArrayList<AsrWord>(request.resumeWords)
        var lastEndMs = words.maxOfOrNull { it.endMs } ?: 0L
        var baseTimeMs = -1L
        var lastCheckpointWallMs = 0L
        var lastCheckpointWordCount = words.size

        fun appendBatch(batch: List<AsrWord>) {
            if (batch.isEmpty()) return
            val offset = baseTimeMs.coerceAtLeast(0L)
            for (word in batch) {
                val start = word.startMs + offset
                val end = word.endMs + offset
                if (start < lastEndMs) continue
                if (end <= lastEndMs) continue
                if (words.size >= MAX_WORDS) {
                    throw IllegalStateException("تعداد کلمات تشخیص‌داده‌شده از سقف مجاز بیشتر است.")
                }
                words += AsrWord(word.text, start, end, word.confidence)
                lastEndMs = end
            }
        }

        try {
            AudioPcmDecoder.decode(
                context = context,
                uri = Uri.parse(request.mediaUri),
                startPositionMs = request.resumeFromMs,
                onProgress = onProgress,
                onPcm16Mono = { samples, count, presentationTimeUs ->
                    if (baseTimeMs < 0L) {
                        baseTimeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                    }
                    if (recognizer.acceptWaveForm(samples, count)) {
                        appendBatch(VoskResultParser.parse(recognizer.result))
                        val now = System.currentTimeMillis()
                        if (now - lastCheckpointWallMs >= CHECKPOINT_INTERVAL_MS &&
                            words.size - lastCheckpointWordCount >= MIN_NEW_WORDS
                        ) {
                            lastCheckpointWallMs = now
                            lastCheckpointWordCount = words.size
                            onWords(words.toList())
                        }
                    }
                }
            )
            appendBatch(VoskResultParser.parse(recognizer.finalResult))
            onWords(words.toList())
        } finally {
            runCatching { onWords(words.toList()) }
            runCatching { recognizer.close() }
            runCatching { voskModel.close() }
        }

        val ordered = words.sortedBy { it.startMs }
        val drafts = AsrCueBuilder.buildCues(
            words = ordered,
            minCueDurationMs = MIN_CUE_DURATION_MS,
            extendEndToNextCueMs = EXTEND_TO_NEXT_CUE_MS
        )
        if (drafts.isEmpty()) {
            throw IllegalStateException(
                "هیچ گفتار قابل تشخیصی در این فایل پیدا نشد. مدل زبان و وضوح صدا را بررسی کن."
            )
        }
        val rawCues = drafts.map { SubtitleCue(it.startMs, it.endMs, it.text) }
        val changes = linkedSetOf<PersianNormalizationChange>()
        val cues = if (PersianTextNormalizer.isPersianLanguage(model.languageTag)) {
            rawCues.map { cue ->
                val result = PersianTextNormalizer.normalize(cue.text)
                changes += result.changes
                cue.copy(text = result.normalized.ifBlank { cue.text })
            }
        } else {
            rawCues
        }
        val language = AsrLanguagePolicy.languageOf(model.languageTag)
        val warnings = buildList {
            AsrLanguagePolicy.detectScriptMismatch(language, rawCues.joinToString(" "))?.let { add(it) }
        }
        TranscriptionResult(
            cues = cues,
            languageTag = model.languageTag ?: "und",
            providerId = id,
            rawCues = rawCues,
            cueConfidence = drafts.map { it.confidence },
            normalizationChanges = changes,
            warnings = warnings
        )
    }

    private companion object {
        const val PROVIDER_ID = "vosk-android"
        const val SAMPLE_RATE = 16_000
        const val MAX_WORDS = 200_000
        const val CHECKPOINT_INTERVAL_MS = 30_000L
        const val MIN_NEW_WORDS = 25
        const val MIN_CUE_DURATION_MS = 600L
        const val EXTEND_TO_NEXT_CUE_MS = 400L
    }
}
