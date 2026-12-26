package com.path.player.security.lock

import android.content.Context
import com.path.player.designsystem.OsPreferenceStore
import com.path.player.designsystem.SharedPreferencesOsPreferenceStore

/**
 * Persists only the lock scope and grace window. It stores no PIN, pattern, biometric or
 * key material; verification always goes through the platform keyguard, which keeps the
 * secret out of the app process. The pure [OsPreferenceStore] port keeps the mapping
 * unit-testable on the JVM.
 */
class AppLockStore(private val store: OsPreferenceStore) {
    fun load(): AppLockSettings = AppLockSettings(
        // Fail closed: a corrupted/tampered scope unlocks nothing.
        scope = AppLockScope.fromStorageFailClosed(store.getString(KEY_SCOPE, null)),
        // An unknown timeout already falls back to the strictest window (IMMEDIATE).
        timeout = AppLockTimeout.fromStorage(store.getString(KEY_TIMEOUT, null))
    ).normalized()

    fun save(settings: AppLockSettings) {
        val safe = settings.normalized()
        store.putString(KEY_SCOPE, safe.scope.storageValue)
        store.putString(KEY_TIMEOUT, safe.timeout.storageValue)
    }

    companion object {
        const val PREFERENCES_NAME = "os_app_lock"
        const val KEY_SCOPE = "scope"
        const val KEY_TIMEOUT = "timeout"

        fun create(context: Context): AppLockStore = AppLockStore(
            SharedPreferencesOsPreferenceStore(
                context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
                synchronousWrites = true
            )
        )
    }
}
