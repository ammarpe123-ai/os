package com.path.player.feature.onboarding

import com.path.player.designsystem.OsPreferenceStore

/** One short, actionable first-run tip. Titles and bodies are Persian UI copy. */
data class OnboardingStep(
    val id: String,
    val title: String,
    val body: String
)

/** Compact first-run card. Every action maps to a real SAF or MediaStore flow. */
data class OnboardingHomePlan(
    val title: String,
    val body: String,
    val primaryLabel: String,
    val secondaryLabel: String,
    val privacyNote: String
)

/**
 * First-run guidance shown once on Home and reopenable from Settings. The version lets a
 * future release re-introduce guidance without losing the fact that older tips were read.
 */
object OnboardingModel {
    const val VERSION = 1

    /** The card is short on purpose: one sentence and two real actions. */
    val homePlan: OnboardingHomePlan = OnboardingHomePlan(
        title = "شروع سریع",
        body = "یک ویدیو باز کن یا پوشه‌ات را انتخاب کن؛ کتابخانه خودش ساخته می‌شود.",
        primaryLabel = "باز کردن ویدیو",
        secondaryLabel = "انتخاب پوشه",
        privacyNote = "بدون آپلود؛ فایل‌ها روی همین گوشی می‌مانند."
    )

    val steps: List<OnboardingStep> = listOf(
        OnboardingStep(
            id = "library",
            title = "کتابخانه‌ات را بساز",
            body = "از «اسکن دستگاه» ویدیوهای گوشی را پیدا کن، یا یک پوشه انتخاب کن. OS فقط فایل‌هایی را می‌بیند که خودت اجازه بدهی."
        ),
        OnboardingStep(
            id = "play",
            title = "پخش بدون حواس‌پرتی",
            body = "با بازکردن هر ویدیو، تمام‌صفحه و بدون منوهای اضافه پخش می‌شود. با یک ضربه کنترل‌ها را نشان بده و با دوتایی‌زدن ۱۰ ثانیه جابه‌جا شو."
        ),
        OnboardingStep(
            id = "gestures",
            title = "حرکت‌های یک‌دستی",
            body = "سوایپ افقی زمان را جابه‌جا می‌کند؛ کشیدن عمودی سمت چپ روشنایی و سمت راست صدا را. هر حرکت را می‌توانی از تنظیمات خاموش کنی."
        ),
        OnboardingStep(
            id = "subtitles",
            title = "زیرنویس خودکار آفلاین",
            body = "در استودیو می‌توانی مدل گفتار فارسی را یک‌بار دانلود کنی و بدون اینترنت برای ویدیوی خودت زیرنویس بسازی. Vosk فقط گفتار را به متن تبدیل می‌کند و ترجمه نمی‌کند."
        ),
        OnboardingStep(
            id = "privacy",
            title = "حریم خصوصی پیش‌فرض",
            body = "کتابخانه، تاریخچه و زیرنویس‌ها روی همین گوشی می‌مانند. هیچ داده‌ای بدون انتخاب تو ارسال نمی‌شود."
        )
    )
}

/** Persists whether the current onboarding version has been dismissed. */
class OnboardingStore(private val store: OsPreferenceStore) {
    fun completedVersion(): Int =
        store.getString(KEY_COMPLETED_VERSION, null)?.toIntOrNull() ?: 0

    fun isCompleted(): Boolean = completedVersion() >= OnboardingModel.VERSION

    fun markCompleted() {
        store.putString(KEY_COMPLETED_VERSION, OnboardingModel.VERSION.toString())
    }

    fun reset() {
        store.putString(KEY_COMPLETED_VERSION, "0")
    }

    companion object {
        const val PREFERENCES_NAME = "os_onboarding"
        const val KEY_COMPLETED_VERSION = "completed_version"
    }
}
