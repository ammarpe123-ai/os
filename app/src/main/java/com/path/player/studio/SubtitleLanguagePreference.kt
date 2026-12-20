package com.path.player.studio

import android.content.Context
import com.path.player.services.TranslationLanguages
import java.util.Locale

/**
 * Persists the user's preferred subtitle target language. Persian is the product default and
 * stays independent of the detected spoken source language.
 */
object SubtitleLanguagePreference {
    const val DEFAULT_TARGET_LANGUAGE = "fa"
    const val OFF = "off"
    private const val PREFERENCES_NAME = "os_subtitle_language"
    private const val KEY_TARGET = "target_language"

    fun load(context: Context): String? {
        val saved = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TARGET, DEFAULT_TARGET_LANGUAGE)
        return normalize(saved)
    }

    fun save(context: Context, languageTag: String?) {
        val value = if (languageTag == null || languageTag.trim().equals(OFF, ignoreCase = true)) {
            OFF
        } else {
            TranslationLanguages.mlKitCode(languageTag) ?: DEFAULT_TARGET_LANGUAGE
        }
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TARGET, value)
            .apply()
    }

    fun normalize(languageTag: String?): String? {
        val tag = languageTag?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return DEFAULT_TARGET_LANGUAGE
        if (tag == OFF) return null
        return TranslationLanguages.mlKitCode(tag) ?: DEFAULT_TARGET_LANGUAGE
    }

    /** Target languages offered by the one-tap flow, Persian first. */
    fun options(): List<String> = listOf(
        "fa", "en", "ar", "tr", "de", "fr", "es", "ru", "zh", "hi", "ur"
    ).filter { TranslationLanguages.isSupported(it) }
}
