package com.path.player.services

import com.path.player.subtitles.TermEnforcement
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.TranslationGlossary

/**
 * Deterministic orchestration for subtitle translation.
 *
 * The engine deliberately delegates actual language conversion to a provider. It never
 * silently drops cues, changes cue timing, or substitutes source text for a failed translation.
 */
class SubtitleTranslationEngine(
    private val provider: SubtitleTranslationProvider,
    private val maxCuesPerBatch: Int = DEFAULT_MAX_CUES_PER_BATCH,
    private val maxCharactersPerBatch: Int = DEFAULT_MAX_CHARACTERS_PER_BATCH,
    private val glossary: TranslationGlossary = TranslationGlossary.EMPTY
) {
    init {
        require(maxCuesPerBatch in 1..100)
        require(maxCharactersPerBatch in 256..50_000)
    }

    suspend fun translate(
        sourceLanguageTag: String,
        targetLanguageTag: String,
        cues: List<SubtitleCue>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): List<TranslatedCue> {
        val source = normalizeLanguageTag(sourceLanguageTag)
        val target = normalizeLanguageTag(targetLanguageTag)
        require(source != target) { "زبان مبدأ و مقصد یکسان است." }
        require(cues.isNotEmpty()) { "زیرنویس برای ترجمه خالی است." }
        require(cues.size <= MAX_TOTAL_CUES) { "تعداد دیالوگ‌ها از حد مجاز بیشتر است." }
        require(cues.all { it.startMs >= 0L && it.endMs > it.startMs && it.text.isNotBlank() }) {
            "زمان یا متن یکی از دیالوگ‌ها معتبر نیست."
        }

        val output = ArrayList<TranslatedCue>(cues.size)
        var start = 0
        while (start < cues.size) {
            var end = start
            var characters = 0
            while (end < cues.size && end - start < maxCuesPerBatch) {
                val nextSize = cues[end].text.length
                if (end > start && characters + nextSize > maxCharactersPerBatch) break
                require(nextSize <= maxCharactersPerBatch) {
                    "یکی از دیالوگ‌ها به‌تنهایی از ظرفیت ترجمه بیشتر است."
                }
                characters += nextSize
                end++
            }

            val batch = cues.subList(start, end)
            val translated = provider.translate(
                TranslationRequest(source, target, batch.toList())
            )
            require(translated.size == batch.size) {
                "سرویس ترجمه تعداد دیالوگ‌ها را تغییر داده است؛ خروجی رد شد تا زیرنویس ناقص نشود."
            }
            translated.forEachIndexed { index, cue ->
                require(cue.startMs == batch[index].startMs && cue.endMs == batch[index].endMs) {
                    "سرویس ترجمه زمان‌بندی دیالوگ‌ها را تغییر داده است."
                }
                require(cue.text.isNotBlank()) {
                    "سرویس ترجمه یک دیالوگ خالی برگردانده است."
                }
                if (cue.untranslated) {
                    output += cue
                } else {
                    when (val enforcement = glossary.enforce(batch[index].text, cue.text)) {
                        is TermEnforcement.Accepted ->
                            output += cue.copy(text = enforcement.text)
                        is TermEnforcement.Rejected ->
                            // A required name is missing. Keeping the source line plus the
                            // caller's warning is honest; showing a renamed character is not.
                            output += TranslatedCue(
                                startMs = cue.startMs,
                                endMs = cue.endMs,
                                text = batch[index].text,
                                untranslated = true
                            )
                    }
                }
            }
            start = end
            onProgress(start, cues.size)
        }
        return output
    }

    private fun normalizeLanguageTag(value: String): String {
        val normalized = value.trim().replace('_', '-')
        require(normalized.matches(Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*"))) {
            "کد زبان معتبر نیست."
        }
        return normalized
    }

    companion object {
        const val DEFAULT_MAX_CUES_PER_BATCH = 20
        const val DEFAULT_MAX_CHARACTERS_PER_BATCH = 8_000
        const val MAX_TOTAL_CUES = 20_000
    }
}
