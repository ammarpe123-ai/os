package com.path.player.services

import java.util.Locale

/**
 * Language tags that ML Kit's on-device translation model supports, plus directionality used by
 * the subtitle pipeline. Pure data so the mapping and RTL rules are JVM-tested without the engine.
 *
 * ML Kit language identifiers are base BCP-47 codes ("fa", "en"). A regional tag such as "fa-IR"
 * is reduced to its base code; anything outside the supported set is rejected rather than silently
 * translated by a wrong model.
 */
object TranslationLanguages {

    /** Base codes supported by the bundled ML Kit translation runtime. */
    val supportedBaseCodes: Set<String> = setOf(
        "af", "ar", "be", "bg", "bn", "ca", "cs", "cy", "da", "de", "el", "en", "eo", "es",
        "et", "fa", "fi", "fr", "ga", "gl", "gu", "he", "hi", "hr", "ht", "hu", "id", "is",
        "it", "ja", "ka", "kn", "ko", "lt", "lv", "mk", "mr", "ms", "mt", "nl", "no", "pl",
        "pt", "ro", "ru", "sk", "sl", "sq", "sv", "sw", "ta", "te", "th", "tl", "tr", "uk",
        "ur", "vi", "zh"
    )

    /** Right-to-left scripts among the supported languages. */
    private val rtlBaseCodes = setOf("ar", "fa", "he", "ur")

    fun baseCode(languageTag: String): String? {
        val trimmed = languageTag.trim().replace('_', '-')
        if (trimmed.isEmpty()) return null
        val base = trimmed.substringBefore('-').lowercase(Locale.ROOT)
        return base.takeIf { it.matches(Regex("[a-z]{2,3}")) }
    }

    /** Returns the ML Kit code for a tag, or null when the engine cannot translate it. */
    fun mlKitCode(languageTag: String): String? =
        baseCode(languageTag)?.takeIf { it in supportedBaseCodes }

    fun isSupported(languageTag: String): Boolean = mlKitCode(languageTag) != null

    fun isRtl(languageTag: String): Boolean = baseCode(languageTag) in rtlBaseCodes

    fun canTranslate(sourceLanguageTag: String, targetLanguageTag: String): Boolean {
        val source = mlKitCode(sourceLanguageTag) ?: return false
        val target = mlKitCode(targetLanguageTag) ?: return false
        return source != target
    }

    /** Human-readable Persian label for a language tag. */
    fun displayName(languageTag: String): String = when (baseCode(languageTag)) {
        "fa" -> "فارسی"
        "en" -> "انگلیسی"
        "ar" -> "عربی"
        "de" -> "آلمانی"
        "fr" -> "فرانسوی"
        "es" -> "اسپانیایی"
        "tr" -> "ترکی"
        "ru" -> "روسی"
        "it" -> "ایتالیایی"
        "ja" -> "ژاپنی"
        "ko" -> "کره‌ای"
        "zh" -> "چینی"
        "hi" -> "هندی"
        "ur" -> "اردو"
        "ht" -> "کرئول هائیتی"
        "tl" -> "تاگالوگ"
        else -> languageTag
    }
}
