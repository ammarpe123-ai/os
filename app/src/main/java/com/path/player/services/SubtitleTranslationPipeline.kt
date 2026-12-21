package com.path.player.services

import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.SubtitleDocument
import com.path.player.subtitles.SubtitleDocumentParser
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.WebVttWriter

/**
 * End-to-end, format-aware subtitle translation pipeline.
 * Parsing and serialization are local; only text translation is delegated to the provider.
 */
class SubtitleTranslationPipeline(
    provider: SubtitleTranslationProvider,
    maxCuesPerBatch: Int = SubtitleTranslationEngine.DEFAULT_MAX_CUES_PER_BATCH,
    maxCharactersPerBatch: Int = SubtitleTranslationEngine.DEFAULT_MAX_CHARACTERS_PER_BATCH
) {
    private val engine = SubtitleTranslationEngine(provider, maxCuesPerBatch, maxCharactersPerBatch)

    suspend fun translate(
        sourceText: String,
        format: SubtitleFormat,
        sourceLanguageTag: String,
        targetLanguageTag: String
    ): String {
        val document = SubtitleDocumentParser.parse(sourceText, format)
        val translated = engine.translate(sourceLanguageTag, targetLanguageTag, document.cues)
        require(translated.size == document.cues.size) {
            "ترجمه ناقص است؛ فایل خروجی ساخته نشد."
        }
        val untranslated = translated.count { it.untranslated }
        require(untranslated == 0) {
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
        return when (format) {
            SubtitleFormat.SRT -> SrtWriter.write(translatedDocument.cues)
            SubtitleFormat.WEBVTT -> WebVttWriter.write(
                translatedDocument.cues,
                translatedDocument.headerBlocks
            )
        }
    }
}
