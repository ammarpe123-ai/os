package com.path.player.studio.vision

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Real on-device visual analysis for the Q&A panel.
 *
 * Frames are extracted from the actual video, then ML Kit image labeling and Latin text recognition
 * run on each frame. The resulting annotations are grounded into an answer by [VisionGrounding].
 *
 * This is genuine vision inference on real frames, but it is **not** a generative vision-language
 * model: it reports labels and on-screen text, and it cannot describe arbitrary unseen content. The
 * UI must say exactly that. Persian/Arabic-script OCR is not supported by the bundled ML Kit text
 * recognizer, so non-Latin on-screen text is not claimed.
 */
object OnDeviceVisionQa {

    suspend fun annotate(
        context: Context,
        source: Uri,
        timestampsMs: List<Long>
    ): List<FrameAnnotation> = withContext(Dispatchers.Default) {
        val frames = FrameSampler.sample(context, source, timestampsMs)
        if (frames.isEmpty()) return@withContext emptyList()
        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.5f).build()
        )
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            frames.map { frame ->
                val image = InputImage.fromBitmap(frame.bitmap, 0)
                val labels = runCatching {
                    labeler.process(image).await().map { VisionLabel(it.text, it.confidence) }
                }.getOrDefault(emptyList())
                val text = runCatching {
                    recognizer.process(image).await().text
                }.getOrDefault("")
                frame.bitmap.recycle()
                FrameAnnotation(frame.timestampMs, labels, text)
            }
        } finally {
            runCatching { labeler.close() }
            runCatching { recognizer.close() }
        }
    }

    suspend fun answer(
        context: Context,
        source: Uri,
        question: String,
        timestampsMs: List<Long>
    ): GroundedAnswer {
        val annotations = annotate(context, source, timestampsMs)
        // ML Kit labels are English; translate a Persian/Arabic-script question for matching only.
        // The answer text stays Persian. If translation is unavailable we fall back to the raw query.
        val matchQuestion = englishQuery(question)
        return VisionGrounding.answer(matchQuestion, annotations, VisionMode.ON_DEVICE_LABELS_OCR)
    }

    private suspend fun englishQuery(question: String): String {
        val hasPersianScript = question.any { it.code in 0x0600..0x06FF }
        if (!hasPersianScript) return question
        return runCatching {
            val translator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(TranslateLanguage.PERSIAN)
                    .setTargetLanguage(TranslateLanguage.ENGLISH)
                    .build()
            )
            try {
                translator.downloadModelIfNeeded().awaitUnit()
                translator.translate(question).await()
            } finally {
                translator.close()
            }
        }.getOrDefault(question)
    }

    private suspend fun Task<*>.awaitUnit() = suspendCancellableCoroutine<Unit> { continuation ->
        addOnSuccessListener { continuation.resume(Unit) }
        addOnFailureListener { error -> continuation.resumeWithException(error) }
        addOnCanceledListener { continuation.cancel() }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value -> continuation.resume(value) }
        addOnFailureListener { error -> continuation.resumeWithException(error) }
        addOnCanceledListener { continuation.cancel() }
    }
}
