package com.path.player.services

import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.LanguageIdentification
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

    private suspend fun Task<String>.awaitResult(): String? =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value -> continuation.resume(value) }
            addOnFailureListener { error -> continuation.resumeWithException(error) }
            addOnCanceledListener { continuation.cancel() }
        }

    private const val MIN_SAMPLE_CHARACTERS = 8
    private const val MAX_SAMPLE_CHARACTERS = 4_000
}
