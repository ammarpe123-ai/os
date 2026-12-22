package com.path.player.services

import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleDocument
import com.path.player.subtitles.SubtitleDocumentParser
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.TranslationGlossary
import com.path.player.subtitles.WebVttWriter

/**
 * Result of a manual file translation.
 *
 * [untranslatedCues] counts the cues whose translation was rejected. Their source line is
 * kept in [text] so the timeline and every other cue survive; the caller must tell the user.
 */
data class SubtitleTranslationOutcome(
    val text: String,
    val untranslatedCues: Int,
    /** Source cues exactly as parsed, for bilingual composition. */
    val sourceCues: List<SubtitleCue> = emptyList(),
    /** Delivered cues (translated, or source text for rejected cues), timing unchanged. */
    val translatedCues: List<SubtitleCue> = emptyList(),
    /** Original WebVTT STYLE/REGION/NOTE blocks, preserved for bilingual re-serialization. */
    val headerBlocks: List<String> = emptyList()
)

/**
 * End-to-end, format-aware subtitle translation pipeline.
 * Parsing and serialization are local; only text translation is delegated to the provider.
 */
class SubtitleTranslationPipeline(
    provider: SubtitleTranslationProvider,
    maxCuesPerBatch: Int = SubtitleTranslationEngine.DEFAULT_MAX_CUES_PER_BATCH,
    maxCharactersPerBatch: Int = SubtitleTranslationEngine.DEFAULT_MAX_CHARACTERS_PER_BATCH,
    glossary: TranslationGlossary = TranslationGlossary.EMPTY,
    cache: TranslationCache? = null
) {
    private val engine = SubtitleTranslationEngine(
        provider,
        maxCuesPerBatch,
        maxCharactersPerBatch,
        glossary,
        cache
    )

    suspend fun translate(
        sourceText: String,
        format: SubtitleFormat,
        sourceLanguageTag: String,
        targetLanguageTag: String,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): SubtitleTranslationOutcome {
        val document = SubtitleDocumentParser.parse(sourceText, format)
        val translated = engine.translate(
            sourceLanguageTag,
            targetLanguageTag,
            document.cues,
            onProgress
        )
        require(translated.size == document.cues.size) {
            "ترجمه ناقص است؛ فایل خروجی ساخته نشد."
        }
        // Validate every cue, not only the flags a provider chose to set. A provider that
        // echoes the source or returns the wrong script must not be saved as a translation.
        val failing = TranslationQualityGuard.failingCueIndices(
            translated,
            targetLanguageTag,
            document.cues
        )
        val delivered = translated.mapIndexed { index, result ->
            if (index in failing && !result.untranslated) {
                result.copy(text = document.cues[index].text, untranslated = true)
            } else {
                result
            }
        }
        val untranslated = delivered.count { it.untranslated }
        // A cue the provider could not translate keeps its source line, exactly like the
        // one-tap flow. Only a fully failed translation is refused, so a translated file is
        // never presented as complete when nothing in it was actually translated.
        require(untranslated < document.cues.size) {
            "ترجمهٔ $untranslated دیالوگ معتبر نبود؛ فایل خروجی ساخته نشد. دوباره تلاش کن."
        }
        val translatedDocument = document.copy(
            cues = document.cues.mapIndexed { index, cue ->
                val result = delivered[index]
                require(result.startMs == cue.startMs && result.endMs == cue.endMs) {
                    "زمان‌بندی زیرنویس تغییر کرده است؛ فایل خروجی ساخته نشد."
                }
                cue.copy(text = result.text)
            }
        )
        val text = when (format) {
            SubtitleFormat.SRT -> SrtWriter.write(translatedDocument.cues)
            SubtitleFormat.WEBVTT -> WebVttWriter.write(
                translatedDocument.cues,
                translatedDocument.headerBlocks
            )
        }
        return SubtitleTranslationOutcome(
            text = text,
            untranslatedCues = untranslated,
            sourceCues = document.cues,
            translatedCues = translatedDocument.cues,
            headerBlocks = translatedDocument.headerBlocks
        )
    }
}
