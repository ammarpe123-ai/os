package com.path.player.studio

import com.path.player.subtitles.SubtitleCue

/**
 * Boundary between the Studio UI and a real on-device inference engine.
 *
 * Phase 1 intentionally registers no provider. A future whisper.cpp/Vosk/ONNX
 * integration implements these interfaces without changing the UI or storage
 * contract, and must return real segments only.
 */
data class TranscriptionRequest(
    val mediaUri: String,
    val languageTag: String? = null
) {
    init {
        require(mediaUri.isNotBlank()) { "Transcription media URI cannot be blank." }
    }
}

data class TranscriptionResult(
    val cues: List<SubtitleCue>,
    val languageTag: String,
    val providerId: String
) {
    init {
        require(providerId.isNotBlank()) { "Transcription provider ID cannot be blank." }
        require(cues.isNotEmpty()) { "A transcription result must contain at least one cue." }
        require(cues.all { it.endMs > it.startMs && it.text.isNotBlank() }) {
            "Transcription cues must have positive timing and non-blank text."
        }
    }
}

interface SpeechToTextProvider {
    val id: String
    val displayName: String
    val requiresNetwork: Boolean

    suspend fun transcribe(
        request: TranscriptionRequest,
        onProgress: (Float) -> Unit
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
    /** No native runtime is bundled in Phase 1; both getters are deliberately null. */
    fun speechToText(): SpeechToTextProvider? = null

    fun translation(): SubtitleTranslationProvider? = null
}
