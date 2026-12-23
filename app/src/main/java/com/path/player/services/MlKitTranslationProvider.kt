package com.path.player.services

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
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
) : SubtitleTranslationProvider, Closeable {

    private val translators = ConcurrentHashMap<String, Translator>()

    override val id: String = PROVIDER_ID

    override val displayName: String = "ML Kit روی‌دستگاه"

    override val modelVersion: String = "mlkit-translate-17.0.3"

    override val capabilities: TranslationCapabilities = CAPABILITIES

    override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
        withContext(Dispatchers.IO) {
            val source = TranslationLanguages.mlKitCode(request.sourceLanguageTag)
                ?: throw IOException("زبان مبدأ برای موتور روی‌دستگاه پشتیبانی نمی‌شود: ${request.sourceLanguageTag}")
            val target = TranslationLanguages.mlKitCode(request.targetLanguageTag)
                ?: throw IOException("زبان مقصد برای موتور روی‌دستگاه پشتیبانی نمی‌شود: ${request.targetLanguageTag}")
            if (source == target) throw IOException("زبان مبدأ و مقصد یکسان است.")

            val translator = translatorFor(source, target)
            val output = ArrayList<TranslatedCue>(request.cues.size)
            try {
                translator.ensureModel()
                request.cues.forEach { cue ->
                    val text = cue.text.trim()
                    if (text.isEmpty()) {
                        throw IOException("یکی از دیالوگ‌ها برای ترجمه خالی است.")
                    }
                    // Context grouping lives in SubtitleTranslationEngine so every provider
                    // shares the same bounded, validated behaviour.
                    output += translator.translateCueRecovering(cue, text, request.targetLanguageTag)
                }
            } catch (failure: Exception) {
                // A failed client can be stuck in a broken state; drop it so a later job
                // creates a fresh one instead of reusing the failure forever.
                translators.remove(translatorKey(source, target), translator)
                runCatching { translator.close() }
                throw failure
            }
            output
        }
    private suspend fun Translator.translateCueRecovering(
        cue: com.path.player.subtitles.SubtitleCue,
        text: String,
        targetTag: String
    ): TranslatedCue {
        val chunks = TranslationChunker.chunks(text, MAX_CHARACTERS_PER_CUE)
        val translated = ArrayList<String>(chunks.size)
        try {
            chunks.forEach { chunk ->
                translated += translateChunkRecovering(cue, chunk, depth = 0)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A cue-level failure stays local; the caller repairs this cue only.
            return TranslatedCue(
                cue.startMs,
                cue.endMs,
                cue.text,
                untranslated = true,
                rejectionReason = TranslationRejectionReason.PROVIDER_FAILED
            )
        }
        val joined = translated.joinToString(" ").trim()
        // One unusable cue is marked, not thrown: the caller repairs it with the source line
        // and a warning instead of discarding every other translated cue.
        if (qualityIssue(cue, joined, targetTag) != null || joined.isBlank()) {
            return TranslatedCue(
                cue.startMs,
                cue.endMs,
                cue.text,
                untranslated = true,
                rejectionReason = TranslationRejectionReason.QUALITY_GUARD
            )
        }
        return TranslatedCue(cue.startMs, cue.endMs, joined)
    }

    private fun qualityIssue(
        cue: com.path.player.subtitles.SubtitleCue,
        text: String,
        targetTag: String?
    ): String? {
        val tag = targetTag ?: return null
        return TranslationQualityGuard.blockingIssues(
            listOf(TranslatedCue(cue.startMs, cue.endMs, text)),
            tag,
            listOf(cue)
        ).firstOrNull()
    }

    /**
     * A single over-long or malformed chunk must not discard the rest of the cue. Retry by
     * splitting on a smaller text boundary before surfacing the failure.
     */
    private suspend fun Translator.translateChunkRecovering(
        cue: com.path.player.subtitles.SubtitleCue,
        chunk: String,
        depth: Int
    ): String {
        return try {
            translateCue(cue, chunk).text
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (depth >= MAX_CHUNK_SPLIT_DEPTH || chunk.length <= 1) throw failure
            val smaller = TranslationChunker.chunks(chunk, (chunk.length + 1) / 2)
            if (smaller.size <= 1) throw failure
            val recovered = ArrayList<String>(smaller.size)
            smaller.forEach { part ->
                recovered += translateChunkRecovering(cue, part, depth + 1)
            }
            recovered.joinToString(" ").trim()
        }
    }

    private suspend fun Translator.translateCue(cue: com.path.player.subtitles.SubtitleCue, text: String): TranslatedCue {
        val translated = translate(text).awaitText().trim()
        if (translated.isBlank()) {
            throw IOException("ترجمهٔ دیالوگ ${cue.startMs / 1000} ثانیه خالی برگشت؛ متن اصلی جایگزین نشد.")
        }
        return TranslatedCue(cue.startMs, cue.endMs, translated)
    }

    /** Downloads the model pair if needed. Call this only after the user opts in to the download. */
    suspend fun prepareModel(sourceLanguageTag: String, targetLanguageTag: String) =
        withContext(Dispatchers.IO) {
            val source = TranslationLanguages.mlKitCode(sourceLanguageTag)
                ?: throw IOException("زبان مبدأ پشتیبانی نمی‌شود.")
            val target = TranslationLanguages.mlKitCode(targetLanguageTag)
                ?: throw IOException("زبان مقصد پشتیبانی نمی‌شود.")
            if (source == target) throw IOException("زبان مبدأ و مقصد یکسان است.")
            val translator = translatorFor(source, target)
            try {
                translator.ensureModel()
            } catch (failure: Exception) {
                translators.remove(translatorKey(source, target), translator)
                runCatching { translator.close() }
                throw failure
            }
        }

    private fun translatorFor(source: String, target: String): Translator =
        translators.computeIfAbsent(translatorKey(source, target)) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
            )
        }

    private fun translatorKey(source: String, target: String): String = "$source>$target"

    /** Releases every cached ML Kit client. Call when the owning service is destroyed. */
    override fun close() {
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
    }

    private suspend fun Translator.ensureModel() {
        val conditions = DownloadConditions.Builder().apply {
            if (!allowMeteredDownload) requireWifi()
        }.build()
        downloadModelIfNeeded(conditions).awaitUnit()
    }

    private suspend fun Task<*>.awaitUnit(): Unit {
        suspendCancellableCoroutine<Unit> { continuation ->
            addOnSuccessListener { continuation.resume(Unit) }
            addOnFailureListener { continuation.resumeWithException(it) }
            addOnCanceledListener { continuation.cancel() }
        }
    }

    private suspend fun Task<String>.awaitText(): String {
        return suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value -> continuation.resume(value) }
            addOnFailureListener { continuation.resumeWithException(it) }
            addOnCanceledListener { continuation.cancel() }
        }
    }

    companion object {
        const val PROVIDER_ID = "mlkit-ondevice"

        val CAPABILITIES: TranslationCapabilities = TranslationCapabilities(
            providerId = PROVIDER_ID,
            displayName = "ML Kit روی‌دستگاه",
            offlineAfterDownload = true,
            requiresNetworkForFirstUse = true,
            requiresNetworkAlways = false,
            contextWindowCues = 1,
            supportsGlossaryVerification = true,
            modelDownloadBytes = null,
            notes = "مدل هر جفت‌زبان را ML Kit مدیریت و یک‌بار با اجازهٔ کاربر دانلود می‌کند؛ " +
                "اندازهٔ دقیق کش از SDK خوانده نمی‌شود. ML Kit API زمینهٔ چند دیالوگی ندارد، " +
                "بنابراین هر دیالوگ جدا ترجمه می‌شود و ترتیب/زمان‌بندی دست‌نخورده می‌ماند. " +
                "پس از دانلود، ترجمه آفلاین است."
        )

        private const val MAX_CHARACTERS_PER_CUE = 4_000
        private const val MAX_CHUNK_SPLIT_DEPTH = 3

        /** ML Kit translation is bundled; the model download needs network on first use. */
        fun isSupported(sourceLanguageTag: String, targetLanguageTag: String): Boolean =
            TranslationLanguages.canTranslate(sourceLanguageTag, targetLanguageTag)
    }
}
