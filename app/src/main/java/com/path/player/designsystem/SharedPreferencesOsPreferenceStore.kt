package com.path.player.designsystem

import android.content.SharedPreferences

/** Android adapter for the pure [OsPreferenceStore] port. */
class SharedPreferencesOsPreferenceStore(
    private val preferences: SharedPreferences,
    /**
     * When true, writes are committed before returning. Security settings use this so a
     * process death milliseconds after enabling or disabling the lock cannot restore the
     * previous value; cosmetic settings can stay asynchronous.
     */
    private val synchronousWrites: Boolean = false
) : OsPreferenceStore {
    override fun getString(key: String, defaultValue: String?): String? =
        preferences.getString(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        preferences.getBoolean(key, defaultValue)

    // Two short keys written by an explicit user action: the main-thread cost is negligible.
    @Suppress("ApplySharedPref")
    override fun putString(key: String, value: String) {
        val editor = preferences.edit().putString(key, value)
        if (synchronousWrites) editor.commit() else editor.apply()
    }

    @Suppress("ApplySharedPref")
    override fun putBoolean(key: String, value: Boolean) {
        val editor = preferences.edit().putBoolean(key, value)
        if (synchronousWrites) editor.commit() else editor.apply()
    }
}
