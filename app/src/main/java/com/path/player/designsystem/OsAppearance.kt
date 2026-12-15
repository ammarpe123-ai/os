package com.path.player.designsystem

import com.path.player.os4.OsExperienceMode

/**
 * Persisted presentation preferences. The mapping is deliberately free of Android types so
 * the defaults, validation and round-trip behaviour stay unit-testable on the JVM.
 */
enum class OsThemeMode(val storageValue: String, val label: String) {
    SYSTEM("system", "هماهنگ با سیستم"),
    LIGHT("light", "روشن"),
    DARK("dark", "تیره");

    companion object {
        fun fromStorage(value: String?): OsThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

enum class OsAccent(val storageValue: String, val label: String) {
    VIOLET("violet", "بنفش"),
    OCEAN("ocean", "اقیانوس"),
    EMBER("ember", "کهربا"),
    MINT("mint", "نعناع");

    companion object {
        fun fromStorage(value: String?): OsAccent =
            entries.firstOrNull { it.storageValue == value } ?: VIOLET
    }
}

enum class OsDensity(
    val storageValue: String,
    val label: String,
    /** Multiplier applied to spacing and minimum card width. */
    val scale: Float
) {
    COMPACT("compact", "فشرده", 0.85f),
    COMFORTABLE("comfortable", "متعادل", 1f),
    SPACIOUS("spacious", "جادار", 1.2f);

    companion object {
        fun fromStorage(value: String?): OsDensity =
            entries.firstOrNull { it.storageValue == value } ?: COMFORTABLE
    }
}

enum class OsLibraryView(val storageValue: String, val label: String) {
    GRID("grid", "شبکه‌ای"),
    LIST("list", "فهرست");

    companion object {
        fun fromStorage(value: String?): OsLibraryView =
            entries.firstOrNull { it.storageValue == value } ?: GRID
    }
}

data class OsAppearance(
    val themeMode: OsThemeMode = OsThemeMode.SYSTEM,
    val accent: OsAccent = OsAccent.VIOLET,
    val density: OsDensity = OsDensity.COMFORTABLE,
    val libraryView: OsLibraryView = OsLibraryView.GRID,
    val reducedMotion: Boolean = false,
    val showHiddenFolders: Boolean = false,
    val experienceMode: OsExperienceMode = OsExperienceMode.DEFAULT
) {
    companion object {
        val DEFAULT = OsAppearance()
    }
}

/** Minimal port so appearance mapping can be tested without an Android runtime. */
interface OsPreferenceStore {
    fun getString(key: String, defaultValue: String?): String?
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putString(key: String, value: String)
    fun putBoolean(key: String, value: Boolean)
}

class OsAppearanceStore(private val store: OsPreferenceStore) {
    fun load(): OsAppearance = OsAppearance(
        themeMode = OsThemeMode.fromStorage(store.getString(KEY_THEME_MODE, null)),
        accent = OsAccent.fromStorage(store.getString(KEY_ACCENT, null)),
        density = OsDensity.fromStorage(store.getString(KEY_DENSITY, null)),
        libraryView = OsLibraryView.fromStorage(store.getString(KEY_LIBRARY_VIEW, null)),
        reducedMotion = store.getBoolean(KEY_REDUCED_MOTION, false),
        showHiddenFolders = store.getBoolean(KEY_HIDDEN_FOLDERS, false),
        experienceMode = OsExperienceMode.fromStorage(store.getString(KEY_EXPERIENCE_MODE, null))
    )

    fun save(appearance: OsAppearance) {
        store.putString(KEY_THEME_MODE, appearance.themeMode.storageValue)
        store.putString(KEY_ACCENT, appearance.accent.storageValue)
        store.putString(KEY_DENSITY, appearance.density.storageValue)
        store.putString(KEY_LIBRARY_VIEW, appearance.libraryView.storageValue)
        store.putBoolean(KEY_REDUCED_MOTION, appearance.reducedMotion)
        store.putBoolean(KEY_HIDDEN_FOLDERS, appearance.showHiddenFolders)
        store.putString(KEY_EXPERIENCE_MODE, appearance.experienceMode.storageValue)
    }

    companion object {
        const val PREFERENCES_NAME = "os_appearance"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_ACCENT = "accent"
        const val KEY_DENSITY = "density"
        const val KEY_LIBRARY_VIEW = "library_view"
        const val KEY_REDUCED_MOTION = "reduced_motion"
        const val KEY_HIDDEN_FOLDERS = "show_hidden_folders"
        const val KEY_EXPERIENCE_MODE = "experience_mode"
    }
}
