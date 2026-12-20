package com.path.player.services

import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.IdentifiedLanguage
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.path.player.studio.asr.SpokenLanguageDetector
import com.path.player.studio.asr.TextLanguageSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Real on-device language identification through ML Kit. Used to pre-fill the subtitle
 * translation source language instead of guessing from a hard-coded list.
 */
object OnDeviceLanguageId {

    /** Returns a base BCP-47 code (e.g. "fa") or null when the text is too short/ambiguous. */
    suspend fun identify(text: String): String? = withContext(Dispatchers.IO) {
        val sample = text.trim()
        if (sample.length < MIN_SAMPLE_CHARACTERS) return@withContext null
        val identifier = LanguageIdentification.getClient()
        try {
            val code = identifier.identifyLanguage(sample.take(MAX_SAMPLE_CHARACTERS)).awaitResult()
            if (code.isNullOrBlank() || code == "und") null else code
        } finally {
            identifier.close()
        }
    }

    /**
     * Returns ML Kit's ranked languages with its own confidence values. Only languages in
     * [allowedLanguages] are returned; an unsupported or ambiguous result is an empty list,
     * never a fabricated confidence.
     */
    suspend fun possibleLanguages(
        text: String,
        allowedLanguages: Set<String>,
        maxResults: Int = 3
    ): List<TextLanguageSample> = withContext(Dispatchers.IO) {
        val sample = text.trim()
        if (sample.length < MIN_SAMPLE_CHARACTERS || allowedLanguages.isEmpty()) {
            return@withContext emptyList()
        }
        val identifier = LanguageIdentification.getClient()
        try {
            val allowed = allowedLanguages.mapNotNull { SpokenLanguageDetector.normalizeTag(it) }.toSet()
            identifier.identifyPossibleLanguages(sample.take(MAX_SAMPLE_CHARACTERS))
                .awaitLanguages()
                .mapNotNull { language ->
                    val tag = SpokenLanguageDetector.normalizeTag(language.getLanguageTag()) ?: return@mapNotNull null
                    if (tag !in allowed) return@mapNotNull null
                    TextLanguageSample(
                        languageTag = tag,
                        confidence = language.getConfidence().coerceIn(0f, 1f),
                        characters = sample.length
                    )
                }
                .sortedByDescending { it.confidence }
                .take(maxResults.coerceIn(1, 5))
        } finally {
            identifier.close()
        }
    }

    private suspend fun Task<String>.awaitResult(): String? =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value -> continuation.resume(value) }
            addOnFailureListener { error -> continuation.resumeWithException(error) }
            addOnCanceledListener { continuation.cancel() }
        }

    private suspend fun Task<List<IdentifiedLanguage>>.awaitLanguages(): List<IdentifiedLanguage> =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value -> continuation.resume(value) }
            addOnFailureListener { error -> continuation.resumeWithException(error) }
            addOnCanceledListener { continuation.cancel() }
        }

    private const val MIN_SAMPLE_CHARACTERS = 8
    private const val MAX_SAMPLE_CHARACTERS = 4_000
}
