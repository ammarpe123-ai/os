package com.path.player.services

import com.path.player.subtitles.SubtitleCue

data class SubtitleSearchRequest(val title: String, val season: Int? = null, val episode: Int? = null, val languageTag: String)
data class SubtitleSearchResult(val id: String, val title: String, val languageTag: String, val downloadUri: String, val sourceName: String)

/** Implementations must use an authenticated backend; never embed provider secrets in the APK. */
interface SubtitleProvider {
    suspend fun search(request: SubtitleSearchRequest): List<SubtitleSearchResult>
    suspend fun download(result: SubtitleSearchResult): ByteArray
}

data class TranslationRequest(val sourceLanguageTag: String, val targetLanguageTag: String, val cues: List<SubtitleCue>)
/**
 * Why a cue was returned untranslated. Kept as a small enum so UI text is never derived
 * from a provider's free-form message.
 */
enum class TranslationRejectionReason {
    /** The provider threw or aborted while translating this cue. */
    PROVIDER_FAILED,

    /** The provider returned text that failed the offline quality guard. */
    QUALITY_GUARD,

    /** A required glossary term was missing from the translated line. */
    GLOSSARY_TERM_MISSING
}

/**
 * One translated cue. [untranslated] marks a cue the provider could not translate and
 * returned with its source text, so callers can decide between repairing or rejecting it
 * instead of silently attaching untranslated lines. [rejectionReason] is null for an
 * ordinary translated cue.
 */
data class TranslatedCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val untranslated: Boolean = false,
    val rejectionReason: TranslationRejectionReason? = null
)

interface SubtitleTranslationProvider {
    /** Stable identifier used in cache keys and provider status reporting. */
    val id: String get() = "provider"

    /** Human-readable provider name for honest UI status. */
    val displayName: String get() = id

    /** Model/runtime revision; bump it when output for the same input may change. */
    val modelVersion: String get() = "1"

    /** Honest capabilities. The default is a single-cue provider with no special claims. */
    val capabilities: TranslationCapabilities get() = TranslationCapabilities.singleCue(id)

    suspend fun translate(request: TranslationRequest): List<TranslatedCue>
}

data class SpeechRecognitionRequest(
    val mediaUri: String,
    val languageTag: String? = null,
    val fileName: String,
    val mimeType: String,
    val audioBytes: ByteArray
)
interface SpeechRecognitionProvider {
    suspend fun transcribe(request: SpeechRecognitionRequest): List<TranslatedCue>
}
