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
                val texts = request.cues.map { it.text.trim() }
                texts.forEachIndexed { index, text ->
                    if (text.isEmpty()) {
                        throw IOException("دیالوگ ${index + 1} برای ترجمه خالی است.")
                    }
                }
                val output = ArrayList<TranslatedCue>(request.cues.size)
                val groups = BoundedSentenceBatcher.groups(
                    texts = texts,
                    maxCharacters = MAX_CONTEXT_CHARACTERS,
                    maxCues = MAX_CONTEXT_CUES
                )
                for (group in groups) {
                    if (group.size == 1) {
                        val index = group.single()
                        output += translator.translateCueRecovering(request.cues[index], texts[index], request.targetLanguageTag)
                        continue
                    }
                    val joined = group.joinToString(" ") { texts[it] }
                    val parts = try {
                        val translated = translator.translate(joined).awaitText().trim()
                        if (translated.isBlank()) {
                            null
                        } else {
                            TranslatedCueAligner.align(translated, group.map { texts[it] })?.takeIf { aligned ->
                                aligned.indices.all { offset ->
                                    qualityIssue(request.cues[group[offset]], aligned[offset], request.targetLanguageTag) == null
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    if (parts == null) {
                        // One group-level failure must not discard the other valid groups.
                        group.forEach { index ->
                            output += translator.translateCueRecovering(request.cues[index], texts[index], request.targetLanguageTag)
                        }
                    } else {
                        group.forEachIndexed { offset, index ->
                            val cue = request.cues[index]
                            output += TranslatedCue(cue.startMs, cue.endMs, parts[offset])
                        }
                    }
                }
                output
            } finally {
                translator.close()
            }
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
            return TranslatedCue(cue.startMs, cue.endMs, cue.text, untranslated = true)
        }
        val joined = translated.joinToString(" ").trim()
        // One unusable cue is marked, not thrown: the caller repairs it with the source line
        // and a warning instead of discarding every other translated cue.
        if (qualityIssue(cue, joined, targetTag) != null || joined.isBlank()) {
            return TranslatedCue(cue.startMs, cue.endMs, cue.text, untranslated = true)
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
        val conditions = DownloadConditions.Builder().apply {
            if (!allowMeteredDownload) requireWifi()
        }.build()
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
        private const val MAX_CHUNK_SPLIT_DEPTH = 3
        private const val MAX_CONTEXT_CHARACTERS = 600
        private const val MAX_CONTEXT_CUES = 4

        /** ML Kit translation is bundled; the model download needs network on first use. */
        fun isSupported(sourceLanguageTag: String, targetLanguageTag: String): Boolean =
            TranslationLanguages.canTranslate(sourceLanguageTag, targetLanguageTag)
    }
}
