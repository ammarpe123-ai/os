package com.path.player.services

import com.path.player.subtitles.SrtWriter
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
    val untranslatedCues: Int
)

/**
 * End-to-end, format-aware subtitle translation pipeline.
 * Parsing and serialization are local; only text translation is delegated to the provider.
 */
class SubtitleTranslationPipeline(
    provider: SubtitleTranslationProvider,
    maxCuesPerBatch: Int = SubtitleTranslationEngine.DEFAULT_MAX_CUES_PER_BATCH,
    maxCharactersPerBatch: Int = SubtitleTranslationEngine.DEFAULT_MAX_CHARACTERS_PER_BATCH,
    glossary: TranslationGlossary = TranslationGlossary.EMPTY
) {
    private val engine = SubtitleTranslationEngine(
        provider,
        maxCuesPerBatch,
        maxCharactersPerBatch,
        glossary
    )

    suspend fun translate(
        sourceText: String,
        format: SubtitleFormat,
        sourceLanguageTag: String,
        targetLanguageTag: String
    ): SubtitleTranslationOutcome {
        val document = SubtitleDocumentParser.parse(sourceText, format)
        val translated = engine.translate(sourceLanguageTag, targetLanguageTag, document.cues)
        require(translated.size == document.cues.size) {
            "ترجمه ناقص است؛ فایل خروجی ساخته نشد."
        }
        val untranslated = translated.count { it.untranslated }
        // A cue the provider could not translate keeps its source line, exactly like the
        // one-tap flow. Only a fully failed translation is refused, so a translated file is
        // never presented as complete when nothing in it was actually translated.
        require(untranslated < document.cues.size) {
            "ترجمهٔ $untranslated دیالوگ معتبر نبود؛ فایل خروجی ساخته نشد. دوباره تلاش کن."
        }
        val translatedDocument = document.copy(
            cues = document.cues.mapIndexed { index, cue ->
                val result = translated[index]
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
        return SubtitleTranslationOutcome(text = text, untranslatedCues = untranslated)
    }
}
