package com.path.player.studio.asr

import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.ModelDefinition
import java.util.Locale

/** Languages the bundled offline engines can meaningfully recognise today. */
enum class AsrLanguage { PERSIAN, ENGLISH, UNKNOWN }

data class LanguageCompatibility(
    val compatible: Boolean,
    val modelLanguageTag: String?,
    val reason: String?
) {
    companion object {
        fun ok(tag: String?) = LanguageCompatibility(true, tag, null)
        fun reject(reason: String) = LanguageCompatibility(false, null, reason)
    }
}

/**
 * Guards against the common failure of running a Persian model on English audio
 * (or the reverse). It checks the declared model language against the catalog
 * definition and the user's explicit choice, then offers a post-hoc script
 * check because ASR output can reveal an obvious mismatch even when metadata is
 * missing. It never rewrites text and never guesses a language from a single
 * word.
 */
object AsrLanguagePolicy {
    fun languageOf(languageTag: String?): AsrLanguage {
        val normalized = languageTag?.trim()?.lowercase(Locale.ROOT)?.replace('_', '-')
            ?: return AsrLanguage.UNKNOWN
        return when {
            PersianTextNormalizer.isPersianLanguage(normalized) -> AsrLanguage.PERSIAN
            normalized == "en" ||
                normalized.startsWith("en-") ||
                normalized == "eng" ||
                normalized == "english" -> AsrLanguage.ENGLISH
            else -> AsrLanguage.UNKNOWN
        }
    }

    fun displayName(language: AsrLanguage): String = when (language) {
        AsrLanguage.PERSIAN -> "فارسی"
        AsrLanguage.ENGLISH -> "انگلیسی"
        AsrLanguage.UNKNOWN -> "نامشخص"
    }

    fun checkModel(
        requestedLanguageTag: String?,
        model: InstalledLocalModel,
        definition: ModelDefinition?
    ): LanguageCompatibility {
        // Older installs may predate the persisted language tag; the catalog is authoritative then.
        val effectiveModelTag = model.languageTag ?: definition?.languageTag
        val modelLanguage = languageOf(effectiveModelTag)
        if (modelLanguage == AsrLanguage.UNKNOWN) {
            return LanguageCompatibility.reject(
                "زبان این مدل مشخص نیست. یک مدل فارسی یا انگلیسی را از فهرست رسمی دوباره نصب کن."
            )
        }
        val declared = definition?.let { languageOf(it.languageTag) } ?: AsrLanguage.UNKNOWN
        if (declared != AsrLanguage.UNKNOWN && declared != modelLanguage) {
            return LanguageCompatibility.reject(
                "زبان ثبت‌شدهٔ مدل با تعریف رسمی آن هم‌خوان نیست؛ مدل را دوباره نصب کن تا از ناسازگاری فارسی/انگلیسی جلوگیری شود."
            )
        }
        if (requestedLanguageTag != null) {
            val requested = languageOf(requestedLanguageTag)
            if (requested != AsrLanguage.UNKNOWN && requested != modelLanguage) {
                return LanguageCompatibility.reject(
                    "زبان انتخاب‌شده (${displayName(requested)}) با زبان مدل (${displayName(modelLanguage)}) یکی نیست. " +
                        "برای جلوگیری از خروجی اشتباه، مدل هم‌زبان را انتخاب کن."
                )
            }
        }
        return LanguageCompatibility.ok(effectiveModelTag)
    }

    /**
     * Picks the initial model for the one-tap workflow. Persian wins because this
     * feature is Persian-first; the user can still switch to any installed model.
     */
    fun preferredModelId(
        installed: List<InstalledLocalModel>,
        catalog: List<ModelDefinition>
    ): String? {
        val voskInstalled = installed.filter { it.format == LocalModelFormat.VOSK_DIRECTORY }
        fun installedLanguage(model: InstalledLocalModel): AsrLanguage = languageOf(
            model.languageTag ?: catalog.firstOrNull { it.id == model.id }?.languageTag
        )
        return voskInstalled.firstOrNull { installedLanguage(it) == AsrLanguage.PERSIAN }?.id
            ?: voskInstalled.firstOrNull()?.id
            ?: catalog.firstOrNull { languageOf(it.languageTag) == AsrLanguage.PERSIAN }?.id
            ?: catalog.firstOrNull()?.id
    }

    /**
     * Returns a user-facing warning when recognised text plainly contradicts the
     * model language. A null result means no script-level contradiction was
     * found; it is not a claim that the language is correct.
     */
    fun detectScriptMismatch(language: AsrLanguage, text: String): String? {
        if (text.isBlank()) return null
        val script = ScriptDetector.classify(text)
        return when {
            language == AsrLanguage.PERSIAN && script == TextScript.LATIN ->
                "متن تشخیص‌داده‌شده لاتین است، اما مدل فارسی انتخاب شده است. احتمالاً زبان صدا با مدل هم‌خوان نیست؛ مدل انگلیسی را بررسی کن."
            language == AsrLanguage.ENGLISH && script == TextScript.PERSIAN_ARABIC ->
                "متن تشخیص‌داده‌شده فارسی/عربی است، اما مدل انگلیسی انتخاب شده است. احتمالاً زبان صدا با مدل هم‌خوان نیست؛ مدل فارسی را بررسی کن."
            language != AsrLanguage.UNKNOWN && script == TextScript.MIXED ->
                "متن تشخیص‌داده‌شده ترکیبی از خط فارسی و لاتین است. اگر صدا یک‌زبانه است، مدل زبان را بررسی کن."
            else -> null
        }
    }
}
