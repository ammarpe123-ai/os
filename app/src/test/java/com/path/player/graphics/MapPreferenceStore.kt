package com.path.player.graphics

import com.path.player.designsystem.OsPreferenceStore

/** In-memory [OsPreferenceStore] for JVM tests; mirrors SharedPreferences semantics. */
internal class MapPreferenceStore(
    val strings: MutableMap<String, String> = mutableMapOf(),
    val booleans: MutableMap<String, Boolean> = mutableMapOf()
) : OsPreferenceStore {
    override fun getString(key: String, defaultValue: String?): String? = strings[key] ?: defaultValue

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue

    override fun putString(key: String, value: String) {
        strings[key] = value
    }

    override fun putBoolean(key: String, value: Boolean) {
        booleans[key] = value
    }
}
