package com.path.player.studio.vision

/** A single visual label produced by an on-device (or remote) vision model. */
data class VisionLabel(val text: String, val confidence: Float) {
    init {
        require(text.isNotBlank()) { "A vision label must not be blank." }
        require(confidence in 0f..1f) { "Confidence must be within 0..1." }
    }
}

/** Everything a vision model reported for one sampled frame. */
data class FrameAnnotation(
    val timestampMs: Long,
    val labels: List<VisionLabel>,
    val recognizedText: String = ""
) {
    init { require(timestampMs >= 0L) { "Frame timestamp must not be negative." } }
}

enum class VisionMode(val label: String) {
    ON_DEVICE_LABELS_OCR("بینایی روی‌دستگاه (برچسب و متن)"),
    REMOTE_VLM("مدل چندوجهی از راه دور (با رضایت)")
}

data class GroundedAnswer(
    val answerText: String,
    val usedFrameTimestampsMs: List<Long>,
    val inspectedFrameCount: Int,
    val matched: Boolean,
    val mode: VisionMode,
    val disclaimer: String
)

/**
 * Grounds a question in the frames that were actually inspected.
 *
 * The answer is extractive: it cites only the timestamps present in [FrameAnnotation] input and
 * never claims to have looked at a frame that was not sampled. This is the pure core; the Android
 * layer produces the annotations with a real on-device vision model.
 */
object VisionGrounding {

    private val STOP_WORDS = setOf(
        "از", "به", "در", "که", "این", "آن", "را", "و", "است", "چه", "کدام", "چی", "کجا", "برای", "با", "روی",
        "what", "is", "the", "a", "an", "of", "on", "in", "this", "that", "which", "are", "there", "do", "does",
        "show", "see", "how", "who", "where", "when"
    )

    fun answer(
        question: String,
        frames: List<FrameAnnotation>,
        mode: VisionMode = VisionMode.ON_DEVICE_LABELS_OCR,
        maxCitedFrames: Int = 3
    ): GroundedAnswer {
        require(maxCitedFrames in 1..8) { "Cited frame count is outside the supported range." }
        val keywords = keywords(question)
        val disclaimer = disclaimerFor(mode)
        if (frames.isEmpty()) {
            return GroundedAnswer(
                answerText = "هیچ فریمی بررسی نشد؛ بنابراین نمی‌توان دربارهٔ محتوای تصویر اظهارنظر کرد.",
                usedFrameTimestampsMs = emptyList(),
                inspectedFrameCount = 0,
                matched = false,
                mode = mode,
                disclaimer = disclaimer
            )
        }
        if (keywords.isEmpty()) {
            return GroundedAnswer(
                answerText = "پرسش واژهٔ قابل جست‌وجویی نداشت؛ پرسش را دقیق‌تر بنویس.",
                usedFrameTimestampsMs = emptyList(),
                inspectedFrameCount = frames.size,
                matched = false,
                mode = mode,
                disclaimer = disclaimer
            )
        }

        val scored = frames.map { frame -> frame to scoreFrame(keywords, frame) }
        val matchedFrames = scored
            .filter { it.second > 0.0 }
            .sortedWith(compareByDescending<Pair<FrameAnnotation, Double>> { it.second }.thenBy { it.first.timestampMs })
            .take(maxCitedFrames)
            .map { it.first }

        if (matchedFrames.isEmpty()) {
            return GroundedAnswer(
                answerText = "در ${frames.size} فریم بررسی‌شده نشانهٔ مرتبطی با پرسش پیدا نشد.",
                usedFrameTimestampsMs = emptyList(),
                inspectedFrameCount = frames.size,
                matched = false,
                mode = mode,
                disclaimer = disclaimer
            )
        }

        val body = matchedFrames.joinToString(separator = "\n") { frame ->
            val labels = frame.labels.take(5).joinToString("، ") { it.text }
            val text = frame.recognizedText.trim().take(120)
            buildString {
                append("زمان ").append(formatTimestamp(frame.timestampMs)).append(": ")
                if (labels.isNotBlank()) append("برچسب‌ها: ").append(labels)
                if (text.isNotBlank()) {
                    if (labels.isNotBlank()) append(" • ")
                    append("متن: ").append(text)
                }
            }
        }
        return GroundedAnswer(
            answerText = "بر پایهٔ ${matchedFrames.size} فریم از ${frames.size} فریم بررسی‌شده:\n$body",
            usedFrameTimestampsMs = matchedFrames.map { it.timestampMs },
            inspectedFrameCount = frames.size,
            matched = true,
            mode = mode,
            disclaimer = disclaimer
        )
    }

    fun keywords(question: String): List<String> =
        question.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .distinct()

    private fun scoreFrame(keywords: List<String>, frame: FrameAnnotation): Double {
        var score = 0.0
        val labelTexts = frame.labels.map { it.text.lowercase() }
        val recognized = frame.recognizedText.lowercase()
        keywords.forEach { keyword ->
            labelTexts.forEach { label ->
                if (label.contains(keyword) || keyword.contains(label)) score += 1.0
            }
            if (recognized.contains(keyword)) score += 0.5
        }
        return score
    }

    private fun disclaimerFor(mode: VisionMode): String = when (mode) {
        VisionMode.ON_DEVICE_LABELS_OCR ->
            "پاسخ فقط بر پایهٔ فریم‌های نمونه‌برداری‌شده و برچسب/متن روی‌دستگاه است؛ فریم‌های بررسی‌نشده ادعا نمی‌شوند."
        VisionMode.REMOTE_VLM ->
            "پاسخ از یک مدل چندوجهی از راه دور آمده و فقط فریم‌های ارسال‌شده را دیده است؛ با رضایت صریح کاربر ارسال شده."
    }

    fun formatTimestamp(timestampMs: Long): String {
        val totalSeconds = (timestampMs / 1_000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }
}
