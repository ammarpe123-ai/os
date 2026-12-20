package com.path.player.studio

import com.path.player.studio.asr.SpokenLanguageDetector

/**
 * Decides whether the one-tap flow must ask before downloading an ML Kit translation model.
 *
 * With an automatic source the app cannot know yet whether translation is needed, so it asks
 * up front. With a manual source it only asks when the normalized target differs.
 */
object SubtitleTranslationConsent {
    fun requiresConsent(targetLanguageTag: String?, manualSourceLanguageTag: String?): Boolean {
        val target = SpokenLanguageDetector.normalizeTag(targetLanguageTag) ?: return false
        val source = SpokenLanguageDetector.normalizeTag(manualSourceLanguageTag) ?: return true
        return target != source
    }
}
