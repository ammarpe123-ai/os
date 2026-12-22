package com.path.player.services

import com.path.player.subtitles.TermEnforcement
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.TranslationGlossary
import kotlinx.coroutines.CancellationException

/**
 * Deterministic orchestration for subtitle translation.
 *
 * The engine delegates language conversion to a provider, but owns the invariants that keep a
 * subtitle usable: cue count and timestamps never change, a blank result is rejected, a glossary
 * term is verified, and a cached translation is only reused for the exact provider/model/glossary
 * revision that produced it. Context-aware providers get a bounded group of real sentence
 * fragments; the translated sentence is split back only when every part passes the output check,
 * otherwise the cues are translated individually instead of guessing.
 */
class SubtitleTranslationEngine(
    private val provider: SubtitleTranslationProvider,
    private val maxCuesPerBatch: Int = DEFAULT_MAX_CUES_PER_BATCH,
    private val maxCharactersPerBatch: Int = DEFAULT_MAX_CHARACTERS_PER_BATCH,
    private val glossary: TranslationGlossary = TranslationGlossary.EMPTY,
    private val cache: TranslationCache? = null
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

        val pairGlossary = glossary.forPair(source, target)
        val glossaryVersion = TranslationCache.glossaryVersion(pairGlossary.entries)
        val contextWindow = provider.capabilities.contextWindowCues.coerceIn(1, MAX_CONTEXT_CUES)
        val output = ArrayList<TranslatedCue>(cues.size)
        var start = 0
        while (start < cues.size) {
            var end = start
            var characters = 0
            while (end < cues.size && end - start < maxCuesPerBatch) {
                val nextSize = cues[end].text.length
                if (end > start && characters + nextSize > maxCharactersPerBatch) break
                // A single cue may exceed the per-batch character budget: providers chunk long
                // text internally, and aborting here would discard an otherwise valid file.
                // Only an absurdly long cue (well past the parser's per-cue limit) is refused.
                require(nextSize <= MAX_SINGLE_CUE_CHARACTERS) {
                    "یکی از دیالوگ‌ها به‌تنهایی از ظرفیت ترجمه بیشتر است."
                }
                characters += nextSize
                end++
            }

            val batch = cues.subList(start, end)
            if (contextWindow > 1) {
                translateContextualBatch(
                    batch = batch,
                    source = source,
                    target = target,
                    glossary = pairGlossary,
                    glossaryVersion = glossaryVersion,
                    contextWindow = contextWindow,
                    output = output
                )
            } else {
                translatePlainBatch(
                    batch = batch,
                    source = source,
                    target = target,
                    glossary = pairGlossary,
                    glossaryVersion = glossaryVersion,
                    output = output
                )
            }
            start = end
            onProgress(start, cues.size)
        }
        return output
    }

    private suspend fun translatePlainBatch(
        batch: List<SubtitleCue>,
        source: String,
        target: String,
        glossary: TranslationGlossary,
        glossaryVersion: String,
        output: MutableList<TranslatedCue>
    ) {
        val keys = batch.map { keyFor(it.text, source, target, glossaryVersion) }
        val missing = batch.indices.filter { cache?.get(keys[it]) == null }
        val translated = HashMap<Int, TranslatedCue>()
        if (missing.isNotEmpty()) {
            val requestCues = missing.map { batch[it] }
            val result = provider.translate(TranslationRequest(source, target, requestCues))
            require(result.size == requestCues.size) {
                "سرویس ترجمه تعداد دیالوگ‌ها را تغییر داده است؛ خروجی رد شد تا زیرنویس ناقص نشود."
            }
            result.forEachIndexed { position, cue ->
                val original = requestCues[position]
                require(cue.startMs == original.startMs && cue.endMs == original.endMs) {
                    "سرویس ترجمه زمان‌بندی دیالوگ‌ها را تغییر داده است."
                }
                require(cue.text.isNotBlank()) {
                    "سرویس ترجمه یک دیالوگ خالی برگردانده است."
                }
                translated[missing[position]] = cue
                if (!cue.untranslated) cache?.put(keys[missing[position]], cue.text)
            }
        }
        batch.forEachIndexed { index, cue ->
            val result = translated[index]
                ?: TranslatedCue(cue.startMs, cue.endMs, cache?.get(keys[index]).orEmpty())
            output += applyGlossary(cue, result, glossary)
        }
    }

    private suspend fun translateContextualBatch(
        batch: List<SubtitleCue>,
        source: String,
        target: String,
        glossary: TranslationGlossary,
        glossaryVersion: String,
        contextWindow: Int,
        output: MutableList<TranslatedCue>
    ) {
        val groups = ContextualCueGroupPlanner.plan(
            cues = batch,
            maxCues = contextWindow,
            maxCharacters = MAX_CONTEXT_CHARACTERS
        )
        groups.forEach { group ->
            if (group.size == 1) {
                output += translateSingle(batch[group.single()], source, target, glossary, glossaryVersion)
                return@forEach
            }
            val sources = group.map { batch[it] }
            val joined = sources.joinToString(" ") { it.text.trim() }
            val contextFingerprint = sources.joinToString("|") { it.text.trim() }
            val key = keyFor(joined, source, target, glossaryVersion, contextFingerprint)
            val translatedText = cache?.get(key) ?: run {
                val synthetic = SubtitleCue(
                    startMs = sources.first().startMs,
                    endMs = sources.last().endMs,
                    text = joined
                )
                val candidate = try {
                    provider.translate(TranslationRequest(source, target, listOf(synthetic)))
                        .singleOrNull()
                        ?.takeIf { !it.untranslated && it.text.isNotBlank() }
                        ?.text
                        ?.trim()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                candidate?.let { cache?.put(key, it) }
                candidate
            }
            val parts = translatedText?.let { ContextualCueAssembler.split(it, sources, target) }
            if (parts != null) {
                sources.forEachIndexed { index, cue ->
                    output += applyGlossary(cue, TranslatedCue(cue.startMs, cue.endMs, parts[index]), glossary)
                }
            } else {
                // A group that cannot be split faithfully is translated cue by cue.
                sources.forEach { cue ->
                    output += translateSingle(cue, source, target, glossary, glossaryVersion)
                }
            }
        }
    }

    private suspend fun translateSingle(
        cue: SubtitleCue,
        source: String,
        target: String,
        glossary: TranslationGlossary,
        glossaryVersion: String
    ): TranslatedCue {
        val key = keyFor(cue.text, source, target, glossaryVersion)
        cache?.get(key)?.let { return applyGlossary(cue, TranslatedCue(cue.startMs, cue.endMs, it), glossary) }
        val result = provider.translate(TranslationRequest(source, target, listOf(cue)))
        require(result.size == 1) {
            "سرویس ترجمه تعداد دیالوگ‌ها را تغییر داده است؛ خروجی رد شد تا زیرنویس ناقص نشود."
        }
        val translated = result.single()
        require(translated.startMs == cue.startMs && translated.endMs == cue.endMs) {
            "سرویس ترجمه زمان‌بندی دیالوگ‌ها را تغییر داده است."
        }
        require(translated.text.isNotBlank()) {
            "سرویس ترجمه یک دیالوگ خالی برگردانده است."
        }
        if (!translated.untranslated) cache?.put(key, translated.text)
        return applyGlossary(cue, translated, glossary)
    }

    private fun applyGlossary(
        source: SubtitleCue,
        translated: TranslatedCue,
        glossary: TranslationGlossary
    ): TranslatedCue {
        if (translated.untranslated) return translated
        return when (val enforcement = glossary.enforce(source.text, translated.text)) {
            is TermEnforcement.Accepted -> translated.copy(text = enforcement.text)
            is TermEnforcement.Rejected ->
                // A required name is missing. Keeping the source line plus the caller's
                // warning is honest; showing a renamed character is not.
                TranslatedCue(
                    startMs = translated.startMs,
                    endMs = translated.endMs,
                    text = source.text,
                    untranslated = true
                )
        }
    }

    private fun keyFor(
        text: String,
        source: String,
        target: String,
        glossaryVersion: String,
        contextFingerprint: String = ""
    ): TranslationCacheKey = TranslationCacheKey(
        sourceLanguageTag = source,
        targetLanguageTag = target,
        providerId = provider.id,
        modelVersion = provider.modelVersion,
        glossaryVersion = glossaryVersion,
        text = text,
        contextFingerprint = contextFingerprint
    )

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
        /** Hard ceiling for one cue; comfortably above the parser's 16 KiB per-cue limit. */
        const val MAX_SINGLE_CUE_CHARACTERS = 20_000
        const val MAX_TOTAL_CUES = 20_000
        const val MAX_CONTEXT_CUES = 3
        const val MAX_CONTEXT_CHARACTERS = 600
    }
}
