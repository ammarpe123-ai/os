package com.path.player.studio

import android.content.Context
import com.path.player.studio.asr.AsrWord
import com.path.player.studio.asr.PersianNormalizationChange
import com.path.player.studio.asr.VoskRuntime
import com.path.player.studio.asr.VoskSpeechToTextProvider
import com.path.player.subtitles.SubtitleCue

/**
 * Boundary between the Studio UI and a real on-device inference engine.
 *
 * The bundled engine is Vosk (Apache-2.0). A provider is only returned when a
 * compatible model directory is installed and the native library loads, so the
 * UI can never claim that a model is runnable without a real runtime.
 */
data class TranscriptionRequest(
    val mediaUri: String,
    val languageTag: String? = null,
    /** Words restored from a checkpoint; used to resume a cancelled transcription. */
    val resumeWords: List<AsrWord> = emptyList(),
    /** Absolute media time to seek to before decoding when resuming. */
    val resumeFromMs: Long = 0L,
    /** Explicit audio track chosen by the user, when the container exposes one. */
    val preferredAudioTrackIndex: Int? = null,
    /** Preferred audio language for speech recognition. */
    val preferredAudioLanguageTag: String? = null
) {
    init {
        require(mediaUri.isNotBlank()) { "Transcription media URI cannot be blank." }
        require(resumeFromMs >= 0L) { "Resume position cannot be negative." }
        require(resumeWords.zipWithNext().all { (left, right) -> right.startMs >= left.startMs }) {
            "Resume words must be ordered by start time."
        }
    }
}

data class TranscriptionResult(
    val cues: List<SubtitleCue>,
    val languageTag: String,
    val providerId: String,
    /** Cues before any Persian normalization; identical to [cues] when no normalization ran. */
    val rawCues: List<SubtitleCue> = cues,
    /** Per-cue engine confidence aligned with [cues]; a null entry means the engine omitted it. */
    val cueConfidence: List<Float?> = emptyList(),
    val normalizationChanges: Set<PersianNormalizationChange> = emptySet(),
    val warnings: List<String> = emptyList()
) {
    init {
        require(providerId.isNotBlank()) { "Transcription provider ID cannot be blank." }
        require(cues.isNotEmpty()) { "A transcription result must contain at least one cue." }
        require(cues.all { it.endMs > it.startMs && it.text.isNotBlank() }) {
            "Transcription cues must have positive timing and non-blank text."
        }
        require(rawCues.size == cues.size) { "Raw and normalized cue lists must align." }
        require(cueConfidence.isEmpty() || cueConfidence.size == cues.size) {
            "Cue confidence must align with the cue list."
        }
        require(cueConfidence.all { it == null || it in 0f..1f }) {
            "Cue confidence must be within 0..1."
        }
    }
}

interface SpeechToTextProvider {
    val id: String
    val displayName: String
    val requiresNetwork: Boolean

    /**
     * @param onProgress 0..1 fraction of decoded media.
     * @param onWords receives the full accumulated word list periodically so a
     * foreground service can persist a resumable checkpoint.
     */
    suspend fun transcribe(
        request: TranscriptionRequest,
        onProgress: (Float) -> Unit,
        onWords: (List<AsrWord>) -> Unit = {}
    ): TranscriptionResult
}

data class TranslationRequest(
    val cues: List<SubtitleCue>,
    val sourceLanguageTag: String,
    val targetLanguageTag: String
) {
    init {
        require(cues.isNotEmpty()) { "Translation requires at least one cue." }
        require(sourceLanguageTag.isNotBlank() && targetLanguageTag.isNotBlank())
    }
}

interface SubtitleTranslationProvider {
    val id: String
    val displayName: String
    val requiresNetwork: Boolean

    /** Returned cues must keep the original start/end timing. */
    suspend fun translate(request: TranslationRequest): List<SubtitleCue>
}

object LocalAiProviders {
    /**
     * No-context lookup retained for callers that only need to know whether a
     * process-wide provider exists. Without an installed model there is none.
     */
    fun speechToText(): SpeechToTextProvider? = null

    /**
     * Returns a real Vosk provider only when the model is a Vosk directory and
     * the native library loads on this device.
     */
    fun speechToText(
        context: Context,
        modelStore: LocalModelPackageStore,
        model: InstalledLocalModel
    ): SpeechToTextProvider? {
        if (!model.isRunnableByBundledRuntime) return null
        if (!VoskRuntime.isAvailable()) return null
        val directory = modelStore.modelDirectory(model) ?: return null
        return VoskSpeechToTextProvider(context.applicationContext, model, directory)
    }

    /**
     * There is no process-wide translation provider. The on-device ML Kit engine is
     * constructed explicitly by the transcription flow only after the user consents
     * to its first-use model download.
     */
    fun translation(): SubtitleTranslationProvider? = null
}
