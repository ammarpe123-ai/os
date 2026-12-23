package com.path.player.ui.os6

import com.path.player.designsystem.OsNumbers

/** The four real sections of the subtitle workspace. Order is the Persian reading order. */
enum class SubtitleWorkspaceTab(val label: String, val eyebrow: String) {
    SOURCE("منبع", "ساخت"),
    TRANSLATION("ترجمه", "زبان"),
    QUALITY("کیفیت", "بازبینی"),
    EXPORT("خروجی", "فایل")
}

/** Where the workspace's working subtitle comes from. */
enum class SubtitleSourceKind(val label: String) {
    TRANSCRIPT("رونویسی ذخیره‌شده"),
    ATTACHED_FILE("زیرنویس متصل"),
    NONE("بدون منبع")
}

/** The safe repairs offered by the quality section. */
enum class SubtitleRepairKind(val label: String, val changesTiming: Boolean) {
    DEDUPLICATE("حذف ردیف‌های تکراری", false),
    RESOLVE_OVERLAPS("رفع همپوشانی زمانی", true)
}

/**
 * The state of the last repair and whether its revision is currently undone. The quality
 * section uses [actionLabel] for the toggle button and [statusLabel] for honest status.
 */
data class SubtitleRepairState(
    val kind: SubtitleRepairKind,
    val undone: Boolean,
    val versionId: String?
) {
    val actionLabel: String get() = if (undone) "بازگرداندن اصلاح" else "واگرد آخرین اصلاح"
    val statusLabel: String get() = if (undone) "اصلاح واگرد شد" else "اصلاح اعمال شد"
}

/**
 * A pure snapshot of everything the workspace needs to enable or disable an action.
 * It never decides *how* to repair or translate; it only describes what is available.
 */
data class SubtitleWorkspaceSnapshot(
    val mediaUri: String? = null,
    val cueCount: Int = 0,
    val transcriptAvailable: Boolean = false,
    val attachedFileName: String? = null,
    val attachmentTimingShifted: Boolean = false,
    val revisionCount: Int = 0,
    val rejectedCueCount: Int = 0,
    val repair: SubtitleRepairState? = null
) {
    val hasSource: Boolean get() = mediaUri != null && cueCount > 0
    val canTranslate: Boolean get() = hasSource
    val canAnalyze: Boolean get() = hasSource
    val canExport: Boolean get() = hasSource

    val sourceKind: SubtitleSourceKind get() = when {
        transcriptAvailable -> SubtitleSourceKind.TRANSCRIPT
        attachedFileName != null -> SubtitleSourceKind.ATTACHED_FILE
        else -> SubtitleSourceKind.NONE
    }

    /**
     * A repair can be recorded only when an attachment exists and carries no timing shift.
     * Re-saving a shifted attachment would reset its recorded offset and move cues.
     */
    val canRecordRevision: Boolean get() = attachedFileName != null && !attachmentTimingShifted
    val canUndoRepair: Boolean get() = repair != null && revisionCount > 0

    val statusText: String
        get() = when {
            !hasSource -> "بدون زیرنویس"
            rejectedCueCount > 0 -> "${OsNumbers.count(rejectedCueCount)} دیالوگ ترجمه‌نشده"
            canRecordRevision -> "${OsNumbers.count(cueCount)} دیالوگ • ${OsNumbers.count(revisionCount)} نسخه"
            else -> "${OsNumbers.count(cueCount)} دیالوگ"
        }

    /** One sentence explaining what this section can do with the current source. */
    fun tabHint(tab: SubtitleWorkspaceTab): String = when (tab) {
        SubtitleWorkspaceTab.SOURCE -> "ساخت خودکار، ورود فایل و ویرایش متن"
        SubtitleWorkspaceTab.TRANSLATION ->
            if (canTranslate) "ترجمه با موتور واقعی و زمان‌بندی دست‌نخورده" else "ابتدا از بخش منبع زیرنویس بساز"
        SubtitleWorkspaceTab.QUALITY -> when {
            !canAnalyze -> "برای تحلیل، ابتدا زیرنویس بساز"
            canRecordRevision -> "اصلاح امن با نسخهٔ قابل واگرد"
            else -> "اصلاح امن؛ برای واگرد، فایل متصل لازم است"
        }
        SubtitleWorkspaceTab.EXPORT ->
            if (canExport) "ذخیره SRT/VTT یا اتصال به همین ویدیو" else "برای خروجی، ابتدا زیرنویس بساز"
    }
}

object SubtitleWorkspaceModel {
    /** Revision-safe repairs are unavailable without an unshifted attachment. */
    fun revisionNotice(snapshot: SubtitleWorkspaceSnapshot): String? = when {
        snapshot.attachedFileName == null ->
            "برای واگرد، ابتدا زیرنویس را از بخش خروجی به همین ویدیو متصل کن. " +
                "اصلاح متن ذخیره‌شده بدون فایل متصل انجام می‌شود و نسخه‌ای برای واگرد ندارد."
        snapshot.attachmentTimingShifted ->
            "زیرنویس متصل جابه‌جایی زمانی دارد؛ برای جلوگیری از تغییر پنهان زمان، اصلاح فایل متصل " +
                "ثبت نمی‌شود. ابتدا جابه‌جایی را در بخش منبع صفر کن."
        else -> null
    }
}
