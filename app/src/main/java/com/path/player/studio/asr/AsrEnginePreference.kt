package com.path.player.studio.asr

import android.content.Context

/**
 * Persists the user's ASR engine choice and resolves it against engines that can actually run.
 *
 * Only runnable engines are selectable. A saved choice that is no longer runnable (for example a
 * whisper.cpp id left over from an older build) silently falls back to the real default instead of
 * pinning the user to a dead engine.
 */
object AsrEnginePreference {
    private const val PREFERENCES_NAME = "os_asr_engine"
    private const val KEY_PROVIDER_ID = "selected_provider_id"

    fun selectable(voskRuntimeAvailable: Boolean = VoskRuntime.isAvailable()): List<AsrEngineInfo> =
        AsrEngineRegistry.engines(voskRuntimeAvailable).filter { it.canRunInference }

    /** Pure resolution used by both the UI and tests. */
    fun resolve(savedProviderId: String?, voskRuntimeAvailable: Boolean): AsrEngineInfo? {
        val runnable = selectable(voskRuntimeAvailable)
        return runnable.firstOrNull { it.id.providerId == savedProviderId }
            ?: runnable.firstOrNull { it.id == AsrEngineRegistry.defaultEngine(voskRuntimeAvailable) }
    }

    fun load(
        context: Context,
        voskRuntimeAvailable: Boolean = VoskRuntime.isAvailable()
    ): AsrEngineInfo? {
        val saved = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROVIDER_ID, null)
        return resolve(saved, voskRuntimeAvailable)
    }

    fun save(context: Context, id: AsrEngineId, voskRuntimeAvailable: Boolean = VoskRuntime.isAvailable()) {
        if (!AsrEngineRegistry.info(id, voskRuntimeAvailable).canRunInference) return
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROVIDER_ID, id.providerId)
            .apply()
    }
}
