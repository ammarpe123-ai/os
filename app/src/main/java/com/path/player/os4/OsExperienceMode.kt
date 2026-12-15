package com.path.player.os4

/**
 * How much of the product a person wants to see. The mode only reduces clutter; it never
 * removes a capability that the user explicitly turned on, and it is persisted with the
 * existing appearance preferences so no migration is required.
 */
enum class OsExperienceMode(
    val storageValue: String,
    val label: String,
    val description: String,
    val showsAdvancedSettings: Boolean,
    val showsStudioTools: Boolean,
    val showsDiagnostics: Boolean
) {
    SIMPLE(
        storageValue = "simple",
        label = "ساده",
        description = "پخش، کتابخانه و زیرنویس. تنظیمات پیشرفته پنهان می‌مانند.",
        showsAdvancedSettings = false,
        showsStudioTools = false,
        showsDiagnostics = false
    ),
    ADVANCED(
        storageValue = "advanced",
        label = "پیشرفته",
        description = "همهٔ صفحه‌ها و ابزارهای استودیو، بدون عیب‌یابی فنی.",
        showsAdvancedSettings = true,
        showsStudioTools = true,
        showsDiagnostics = false
    ),
    PROFESSIONAL(
        storageValue = "professional",
        label = "حرفه‌ای",
        description = "همهٔ ابزارها به‌همراه قابلیت‌ها، عیب‌یابی و اطلاعات موتور پخش.",
        showsAdvancedSettings = true,
        showsStudioTools = true,
        showsDiagnostics = true
    );

    companion object {
        val DEFAULT = ADVANCED

        fun fromStorage(value: String?): OsExperienceMode =
            entries.firstOrNull { it.storageValue == value } ?: DEFAULT
    }
}

/** Pure rules for what an experience mode reveals. */
object OsExperiencePolicy {
    fun showsAdvancedSettings(mode: OsExperienceMode): Boolean = mode.showsAdvancedSettings

    fun showsStudioTools(mode: OsExperienceMode): Boolean = mode.showsStudioTools

    fun showsDiagnostics(mode: OsExperienceMode): Boolean = mode.showsDiagnostics

    /**
     * Whether a feature status may be shown as an active control. Experimental and
     * unavailable features are always visible in the capability matrix but never as
     * working buttons.
     */
    fun exposesFeature(mode: OsExperienceMode, status: OsFeatureStatus): Boolean =
        when (status) {
            OsFeatureStatus.IMPLEMENTED, OsFeatureStatus.PARTIAL -> true
            OsFeatureStatus.EXPERIMENTAL, OsFeatureStatus.PLANNED, OsFeatureStatus.UNAVAILABLE ->
                mode == OsExperienceMode.PROFESSIONAL
        }
}
