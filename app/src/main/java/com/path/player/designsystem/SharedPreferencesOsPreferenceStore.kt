package com.path.player.designsystem

import android.content.SharedPreferences

/** Android adapter for the pure [OsPreferenceStore] port. */
class SharedPreferencesOsPreferenceStore(
    private val preferences: SharedPreferences
) : OsPreferenceStore {
    override fun getString(key: String, defaultValue: String?): String? =
        preferences.getString(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        preferences.getBoolean(key, defaultValue)

    override fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        preferences.edit().putBoolean(key, value).apply()
    }
}
