package com.path.player.services

import com.path.player.subtitles.BilingualLineOrder

/**
 * Identifies the exact form state that produced a pending manual translation.
 *
 * A result may only be saved while the form still matches. Changing the languages, the
 * bilingual order or the engine after a translation has finished must not let the user save
 * bytes that were produced for a different request.
 */
data class TranslationRequestSignature(
    val sourceLanguageTag: String,
    val targetLanguageTag: String,
    val bilingual: Boolean,
    val lineOrder: BilingualLineOrder,
    val onDevice: Boolean,
    val serverUrl: String
)

object TranslationResultGuard {
    fun isCurrent(
        result: TranslationRequestSignature,
        current: TranslationRequestSignature
    ): Boolean = result == current
}
