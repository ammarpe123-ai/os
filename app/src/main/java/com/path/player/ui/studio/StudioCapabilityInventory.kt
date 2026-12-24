package com.path.player.ui.studio

/**
 * Where a user-facing capability is reached from.
 *
 * Playback-time tools live behind the single floating chevron in [com.path.player.ui.PlayerScreen].
 * Everything that manages the library, models, storage or security stays in the Studio hub, which
 * is the app's management surface rather than a second playback-tools menu.
 */
internal enum class CapabilityHome {
    /** Reachable while watching, without leaving the player. */
    IN_PLAYER,

    /** Library/processing management, reached from the Studio hub. */
    STUDIO_MANAGEMENT,

    /** App-level configuration, reached from Settings. */
    SETTINGS
}

internal data class OsCapability(
    val id: String,
    val title: String,
    val home: CapabilityHome,
    /** Studio destination that hosts a management capability; null for in-player/settings. */
    val studioPage: StudioPage? = null
)

/**
 * The single inventory of visible actions. Tests assert that every [StudioPage] has exactly one
 * home and that no playback-time tool is duplicated into the management hub. Add a row here when a
 * new visible action is introduced so a dead or duplicate entry point cannot slip in unnoticed.
 */
internal object OsCapabilityInventory {

    val capabilities: List<OsCapability> = listOf(
        // In-player playback tools (one floating chevron -> one sheet).
        OsCapability("player.speed", "سرعت پخش", CapabilityHome.IN_PLAYER),
        OsCapability("player.tracks", "ترک صدا و زیرنویس", CapabilityHome.IN_PLAYER),
        OsCapability("player.subtitles", "زیرنویس: ساخت، ترجمه، ظاهر، هماهنگی", CapabilityHome.IN_PLAYER),
        OsCapability("player.audio", "اکولایزر و تقویت صدا", CapabilityHome.IN_PLAYER),
        OsCapability("player.sleep", "تایمر خواب", CapabilityHome.IN_PLAYER),
        OsCapability("player.details", "جزئیات فنی", CapabilityHome.IN_PLAYER),
        OsCapability("player.chapters", "فصل‌ها و خط زمانی هوشمند", CapabilityHome.IN_PLAYER),
        OsCapability("player.queue", "پیمایش صف پخش", CapabilityHome.IN_PLAYER),

        // Library and processing management (Studio hub).
        OsCapability("studio.models", "مرکز مدل هوش مصنوعی", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.AI),
        OsCapability("studio.subtitles", "استودیوی زیرنویس کتابخانه", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.SUBTITLES),
        OsCapability("studio.queue", "صف پردازش", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.QUEUE),
        OsCapability("studio.search", "جست‌وجو در متن", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.SEARCH),
        OsCapability("studio.chapters", "ویرایش فصل‌ها", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.CHAPTERS),
        OsCapability("studio.metadata", "فراداده", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.METADATA),
        OsCapability("studio.collections", "مجموعه‌ها", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.COLLECTIONS),
        OsCapability("studio.storage", "فضای ذخیره‌سازی", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.STORAGE),
        OsCapability("studio.analytics", "آمار کتابخانه", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.ANALYTICS),
        OsCapability("studio.backup", "پشتیبان‌گیری", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.BACKUP),
        OsCapability("studio.health", "سلامت کتابخانه", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.HEALTH),
        OsCapability("studio.vault", "گنجینهٔ خصوصی", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.VAULT),
        OsCapability("studio.learning", "حالت یادگیری", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.LEARNING),
        OsCapability("studio.quality", "کیفیت زیرنویس و واژه‌نامه", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.QUALITY),
        OsCapability("studio.export", "برش و خروجی رسانه", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.EXPORT),
        OsCapability("studio.advanced", "موتورهای پیشرفته", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.ADVANCED),
        OsCapability("studio.capabilities", "ماتریس قابلیت‌ها", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.CAPABILITIES),
        OsCapability("studio.cast", "اطلاعات Cast", CapabilityHome.STUDIO_MANAGEMENT, StudioPage.CAST_INFO),

        // App configuration. Backup is intentionally not listed here: it lives only in the
        // Studio hub (studio.backup), and Settings exposes no backup control.
        OsCapability("settings.appearance", "ظاهر و تم", CapabilityHome.SETTINGS),
        OsCapability("settings.lock", "قفل برنامه", CapabilityHome.SETTINGS),
        OsCapability("settings.behavior", "رفتار پخش", CapabilityHome.SETTINGS)
    )

    fun studioPages(): List<StudioPage> = capabilities.mapNotNull { it.studioPage }

    fun inPlayer(): List<OsCapability> = capabilities.filter { it.home == CapabilityHome.IN_PLAYER }
}
