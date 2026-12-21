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
 * One translated cue. [untranslated] marks a cue the provider could not translate and
 * returned with its source text, so callers can decide between repairing or rejecting it
 * instead of silently attaching untranslated lines.
 */
data class TranslatedCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val untranslated: Boolean = false
)

interface SubtitleTranslationProvider {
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
