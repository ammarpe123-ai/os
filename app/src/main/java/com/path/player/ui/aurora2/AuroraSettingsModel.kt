package com.path.player.ui.aurora2

import com.path.player.os4.OsExperienceMode
import com.path.player.os4.OsExperiencePolicy

/** Stable section identity for the Settings screen and its search. */
internal enum class AuroraSettingsSection(
    val title: String,
    val eyebrow: String,
    val keywords: List<String>
) {
    EXPERIENCE("حالت تجربه", "تجربه", listOf("سطح", "ساده", "پیشرفته", "حرفه‌ای", "تجربه")),
    APPEARANCE("شخصی‌سازی", "ظاهر", listOf("تم", "رنگ", "تراکم", "تیره", "روشن", "ظاهر", "کتابخانه")),
    GRAPHICS("گرافیک AGS", "گرافیک", listOf("گرافیک", "ags", "پروفایل", "رندر", "عمق", "جلوه", "شیشه", "gpu", "vulkan")),
    SUBTITLES("ظاهر زیرنویس", "زیرنویس", listOf("زیرنویس", "اندازه", "رنگ", "پس‌زمینه", "قلم")),
    PLAYBACK("پخش", "پخش", listOf("سرعت", "اندازهٔ تصویر", "جهت", "پخش", "ژست", "صدا")),
    LIBRARY("کتابخانه و حافظه", "کتابخانه", listOf("اسکن", "پوشه", "حافظه", "تاریخچه", "رسانه")),
    ONLINE("ابزارهای آنلاین", "آنلاین", listOf("آنلاین", "ترجمه", "جست‌وجو", "گفتار", "زیرنویس")),
    DIAGNOSTICS("تشخیص و گزارش‌ها", "تشخیص", listOf("تشخیص", "کدک", "گزارش", "بازیابی", "خطا")),
    SECURITY("امنیت و قفل", "امنیت", listOf("قفل", "امنیت", "حریم", "گنجینه", "رمز")),
    ABOUT("دربارهٔ OS", "درباره", listOf("درباره", "نسخه", "بسته", "آفلاین", "تبلیغ"))
}

/** How the advanced group is presented for the current mode and search query. */
internal data class SettingsDisclosure(
    val showAdvancedGroup: Boolean,
    val advancedExpanded: Boolean,
    val showSimpleRemedy: Boolean
)

internal object AuroraSettingsModel {

    fun normalize(query: String): String = query
        .trim()
        .replace('\u200c', ' ')
        .lowercase(java.util.Locale.ROOT)
        .replace(Regex("\\s+"), " ")

    fun matches(query: String, section: AuroraSettingsSection): Boolean {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return true
        return section.title.contains(normalized, ignoreCase = true) ||
            section.eyebrow.contains(normalized, ignoreCase = true) ||
            section.keywords.any { it.contains(normalized, ignoreCase = true) }
    }

    fun visibleSections(query: String): List<AuroraSettingsSection> =
        AuroraSettingsSection.entries.filter { matches(query, it) }

    /** True when at least one section remains; drives the "no result" notice. */
    fun hasResults(query: String): Boolean = visibleSections(query).isNotEmpty()

    /**
     * Advanced rows stay available but collapsed. A search that matches advanced content
     * opens the group instead of silently hiding the result; Simple mode explains the remedy.
     */
    fun disclosure(
        mode: OsExperienceMode,
        query: String,
        advancedExpanded: Boolean
    ): SettingsDisclosure {
        val searching = normalize(query).isNotEmpty()
        val advancedMatches = matches(query, AuroraSettingsSection.ONLINE) ||
            matches(query, AuroraSettingsSection.DIAGNOSTICS)
        val showGroup = OsExperiencePolicy.showsAdvancedSettings(mode)
        return SettingsDisclosure(
            showAdvancedGroup = showGroup,
            advancedExpanded = showGroup && (advancedExpanded || (searching && advancedMatches)),
            showSimpleRemedy = !showGroup && (!searching || advancedMatches)
        )
    }
}
