package com.path.player.studio.asr

import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.ModelDefinition

/** Outcome of choosing a real ASR model for a detected or manually selected language. */
sealed interface LanguageRouting {
    data class Ready(
        val sourceLanguageTag: String,
        val targetLanguageTag: String?,
        val translate: Boolean,
        val modelId: String,
        val warnings: List<String> = emptyList()
    ) : LanguageRouting

    /** The spoken language is known but no installed model can transcribe it. */
    data class NeedsModel(val sourceLanguageTag: String, val message: String) : LanguageRouting

    /** Evidence was not strong enough to pick a language without guessing. */
    data class Undecided(val message: String) : LanguageRouting

    /** The requested pair cannot be handled by the bundled engines. */
    data class Unsupported(val message: String) : LanguageRouting
}

/**
 * Pure routing between detected source language, installed models, target language and the
 * on-device translation capability. It never lets an English request run a Persian-only model
 * (or the reverse): a missing same-language model is an actionable [LanguageRouting.NeedsModel].
 */
object LanguageRoutingPolicy {
    val BUNDLED_ASR_LANGUAGES: Set<String> = setOf("en", "fa")

    fun route(
        sourceLanguageTag: String?,
        targetLanguageTag: String?,
        installed: List<InstalledLocalModel>,
        catalog: List<ModelDefinition>,
        translationSupported: (String, String) -> Boolean
    ): LanguageRouting {
        val source = SpokenLanguageDetector.normalizeTag(sourceLanguageTag)
            ?: return LanguageRouting.Undecided(
                "زبان گفتار با شواهد کافی تشخیص داده نشد. زبان را دستی انتخاب کن یا هر دو مدل فارسی و انگلیسی را نصب کن."
            )
        if (source !in BUNDLED_ASR_LANGUAGES) {
            return LanguageRouting.Unsupported(
                "موتور گفتار همراه فقط انگلیسی و فارسی را می‌شناسد؛ «$source» پشتیبانی نمی‌شود."
            )
        }
        val model = installed.firstOrNull {
            it.format == LocalModelFormat.VOSK_DIRECTORY &&
                SpokenLanguageDetector.normalizeTag(modelLanguageTag(it, catalog)) == source
        } ?: return LanguageRouting.NeedsModel(
            source,
            "زبان گفتار «${languageName(source)}» تشخیص داده شد، اما مدل گفتار هم‌زبان نصب نیست. " +
                "مدل ${languageName(source)} را نصب کن تا رونویسی با مدل درست انجام شود."
        )

        val target = SpokenLanguageDetector.normalizeTag(targetLanguageTag)
        val warnings = ArrayList<String>()
        if (target == null || target == source) {
            if (target == source) {
                warnings += "زبان گفتار و مقصد یکی است؛ فقط رونویسی انجام می‌شود و ترجمه لازم نیست."
            }
            return LanguageRouting.Ready(
                sourceLanguageTag = source,
                targetLanguageTag = target,
                translate = false,
                modelId = model.id,
                warnings = warnings
            )
        }
        if (!translationSupported(source, target)) {
            return LanguageRouting.Unsupported(
                "ترجمه از «${languageName(source)}» به «${languageName(target)}» با موتور روی‌دستگاه " +
                    "پشتیبانی نمی‌شود. زبان مقصد دیگری انتخاب کن."
            )
        }
        return LanguageRouting.Ready(
            sourceLanguageTag = source,
            targetLanguageTag = target,
            translate = true,
            modelId = model.id,
            warnings = warnings
        )
    }

    fun modelLanguageTag(model: InstalledLocalModel, catalog: List<ModelDefinition>): String? =
        model.languageTag ?: catalog.firstOrNull { it.id == model.id }?.languageTag

    fun languageName(baseTag: String): String = when (baseTag) {
        "en" -> "انگلیسی"
        "fa" -> "فارسی"
        "ar" -> "عربی"
        else -> baseTag
    }
}
