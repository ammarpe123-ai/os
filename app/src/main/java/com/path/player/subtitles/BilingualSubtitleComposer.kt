package com.path.player.subtitles

/** Which language is shown on the first line of a bilingual cue. */
enum class BilingualLineOrder(val label: String) {
    SOURCE_FIRST("متن اصلی، سپس ترجمه"),
    TRANSLATION_FIRST("ترجمه، سپس متن اصلی")
}

/**
 * Builds a single bilingual subtitle track from the source cues and their translation.
 *
 * The player renders one text track, so a two-line cue is the only faithful way to show both
 * languages without a second renderer. Timing, order and cue count stay identical to the source;
 * a cue whose translation equals the source is not duplicated. Line-level font sizing is not
 * supported by Media3's caption renderer, so this does not claim per-line sizing.
 */
object BilingualSubtitleComposer {
    const val DEFAULT_SEPARATOR = "\n"

    fun compose(
        source: List<SubtitleCue>,
        translated: List<SubtitleCue>,
        order: BilingualLineOrder = BilingualLineOrder.TRANSLATION_FIRST,
        separator: String = DEFAULT_SEPARATOR
    ): List<SubtitleCue> {
        require(source.size == translated.size) {
            "Source and translated cue lists must align."
        }
        require(separator.isNotEmpty()) { "Bilingual separator cannot be empty." }
        return source.mapIndexed { index, cue ->
            val original = translated[index]
            require(original.startMs == cue.startMs && original.endMs == cue.endMs) {
                "Bilingual composition cannot change cue timing."
            }
            val sourceText = cue.text.trim()
            val translatedText = original.text.trim()
            val text = when {
                sourceText.isEmpty() -> translatedText
                translatedText.isEmpty() || translatedText == sourceText -> sourceText
                order == BilingualLineOrder.SOURCE_FIRST -> sourceText + separator + translatedText
                else -> translatedText + separator + sourceText
            }
            SubtitleCue(
                startMs = cue.startMs,
                endMs = cue.endMs,
                text = text,
                identifier = cue.identifier,
                settings = cue.settings
            )
        }
    }
}
