package com.path.player.graphics

import com.path.player.designsystem.OsPreferenceStore

/**
 * The full persisted AGS state: which profile is active plus an independent configuration for
 * every profile. Profiles never share storage, so editing one cannot mutate another.
 */
data class AgsState(
    val activeProfile: AgsProfileId = AgsProfileId.AURORA,
    val configs: Map<AgsProfileId, AgsConfiguration> = AgsProfiles.defaults()
) {
    fun configFor(profile: AgsProfileId): AgsConfiguration =
        configs[profile] ?: AgsProfiles.defaultConfig(profile)

    /** The configuration currently applied to the interface. */
    val active: AgsConfiguration get() = configFor(activeProfile)

    fun withActive(profile: AgsProfileId): AgsState = copy(activeProfile = profile)

    fun withConfig(profile: AgsProfileId, config: AgsConfiguration): AgsState =
        copy(configs = configs + (profile to config))

    companion object {
        val DEFAULT = AgsState()
    }
}

/**
 * Persists [AgsState] over the shared preference port. The schema is flat string keys, so a
 * missing or unknown value always falls back to a documented default — no migration step is
 * required and an older build that never wrote AGS keys loads cleanly.
 *
 * AGS stores interface presentation only. The player's video-fit preference lives in its own
 * preference file (`os_player_settings`), so nothing AGS writes can move it.
 */
class AgsStore(private val store: OsPreferenceStore) {

    fun load(): AgsState {
        val active = AgsProfileId.fromStorage(store.getString(KEY_ACTIVE, null))
        val configs = AgsProfileId.entries.associateWith { profile ->
            // Start from this profile's own defaults so an untouched profile keeps its intended
            // look; only a present, recognised stored value overrides a field.
            val base = AgsProfiles.defaultConfig(profile)
            AgsConfiguration(
                motion = pick(
                    store.getString(key(profile, SUFFIX_MOTION), null),
                    AgsMotion.entries,
                    { it.storageValue },
                    base.motion
                ),
                ambient = pick(
                    store.getString(key(profile, SUFFIX_AMBIENT), null),
                    AgsAmbient.entries,
                    { it.storageValue },
                    base.ambient
                ),
                glass = pick(
                    store.getString(key(profile, SUFFIX_GLASS), null),
                    AgsGlass.entries,
                    { it.storageValue },
                    base.glass
                ),
                depth = pick(
                    store.getString(key(profile, SUFFIX_DEPTH), null),
                    AgsDepth.entries,
                    { it.storageValue },
                    base.depth
                ),
                vignette = pick(
                    store.getString(key(profile, SUFFIX_VIGNETTE), null),
                    AgsVignette.entries,
                    { it.storageValue },
                    base.vignette
                )
            )
        }
        return AgsState(activeProfile = active, configs = configs)
    }

    private fun <T> pick(value: String?, options: List<T>, storage: (T) -> String, fallback: T): T {
        if (value == null) return fallback
        return options.firstOrNull { storage(it) == value } ?: fallback
    }

    fun save(state: AgsState) {
        store.putString(KEY_ACTIVE, state.activeProfile.storageValue)
        AgsProfileId.entries.forEach { profile ->
            val config = state.configFor(profile)
            store.putString(key(profile, SUFFIX_MOTION), config.motion.storageValue)
            store.putString(key(profile, SUFFIX_AMBIENT), config.ambient.storageValue)
            store.putString(key(profile, SUFFIX_GLASS), config.glass.storageValue)
            store.putString(key(profile, SUFFIX_DEPTH), config.depth.storageValue)
            store.putString(key(profile, SUFFIX_VIGNETTE), config.vignette.storageValue)
        }
    }

    private fun key(profile: AgsProfileId, suffix: String): String =
        "ags.${profile.storageValue}.$suffix"

    companion object {
        const val PREFERENCES_NAME = "os_ags"
        const val KEY_ACTIVE = "ags.active_profile"
        const val SUFFIX_MOTION = "motion"
        const val SUFFIX_AMBIENT = "ambient"
        const val SUFFIX_GLASS = "glass"
        const val SUFFIX_DEPTH = "depth"
        const val SUFFIX_VIGNETTE = "vignette"

        /**
         * Written by the previous AGS build, which mistakenly owned the player's resize mode.
         * The key is deliberately left on disk untouched (no destructive migration) and is
         * ignored on read and write.
         */
        const val LEGACY_SUFFIX_VIDEO_FIT = "video_fit"
    }
}
