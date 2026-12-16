package com.path.player.services

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Real on-device neural machine translation backed by ML Kit.
 *
 * The first use of a language pair downloads that pair's model over HTTPS from Google's ML Kit
 * service; after the download the pair runs fully offline on the device. No subtitle text is
 * uploaded to the OS project's servers — only Google's ML Kit model endpoint is contacted, and only
 * to fetch the model. Translation itself is local inference.
 *
 * This is genuine neural translation, not dictionary substitution. It is implemented against the
 * `services.SubtitleTranslationProvider` contract, so [SubtitleTranslationEngine] still enforces
 * that cue count and timing never change.
 */
class MlKitTranslationProvider(
    @Suppress("UNUSED_PARAMETER") context: Context,
    private val allowMeteredDownload: Boolean = false
) : SubtitleTranslationProvider {

    override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
        withContext(Dispatchers.IO) {
            val source = TranslationLanguages.mlKitCode(request.sourceLanguageTag)
                ?: throw IOException("زبان مبدأ برای موتور روی‌دستگاه پشتیبانی نمی‌شود: ${request.sourceLanguageTag}")
            val target = TranslationLanguages.mlKitCode(request.targetLanguageTag)
                ?: throw IOException("زبان مقصد برای موتور روی‌دستگاه پشتیبانی نمی‌شود: ${request.targetLanguageTag}")
            if (source == target) throw IOException("زبان مبدأ و مقصد یکسان است.")

            val translator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
            )
            try {
                translator.ensureModel()
                val output = ArrayList<TranslatedCue>(request.cues.size)
                request.cues.forEach { cue ->
                    val text = cue.text.trim()
                    if (text.isEmpty()) {
                        output += TranslatedCue(cue.startMs, cue.endMs, cue.text)
                    } else {
                        if (text.length > MAX_CHARACTERS_PER_CUE) {
                            throw IOException("یک دیالوگ برای ترجمهٔ روی‌دستگاه بیش از حد بلند است.")
                        }
                        val translated = translator.translate(text).awaitText()
                        output += TranslatedCue(
                            startMs = cue.startMs,
                            endMs = cue.endMs,
                            text = translated.ifBlank { cue.text }
                        )
                    }
                }
                output
            } finally {
                translator.close()
            }
        }

    /** Downloads the model pair if needed. Call this only after the user opts in to the download. */
    suspend fun prepareModel(sourceLanguageTag: String, targetLanguageTag: String) =
        withContext(Dispatchers.IO) {
            val source = TranslationLanguages.mlKitCode(sourceLanguageTag)
                ?: throw IOException("زبان مبدأ پشتیبانی نمی‌شود.")
            val target = TranslationLanguages.mlKitCode(targetLanguageTag)
                ?: throw IOException("زبان مقصد پشتیبانی نمی‌شود.")
            val translator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
            )
            try {
                translator.ensureModel()
            } finally {
                translator.close()
            }
        }

    private suspend fun Translator.ensureModel() {
        val conditions = DownloadConditions.Builder().build()
        downloadModelIfNeeded(conditions).awaitUnit()
    }

    private suspend fun Task<*>.awaitUnit() = suspendCancellableCoroutine<Unit> { continuation ->
        addOnSuccessListener { continuation.resume(Unit) }
        addOnFailureListener { continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }

    private suspend fun Task<String>.awaitText(): String =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value -> continuation.resume(value) }
            addOnFailureListener { continuation.resumeWithException(it) }
            addOnCanceledListener { continuation.cancel() }
        }

    companion object {
        private const val MAX_CHARACTERS_PER_CUE = 4_000

        /** ML Kit translation is bundled; the model download needs network on first use. */
        fun isSupported(sourceLanguageTag: String, targetLanguageTag: String): Boolean =
            TranslationLanguages.canTranslate(sourceLanguageTag, targetLanguageTag)
    }
}
