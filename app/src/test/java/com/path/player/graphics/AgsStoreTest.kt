package com.path.player.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgsStoreTest {

    @Test
    fun `defaults reproduce the shipped look with Aurora active`() {
        val state = AgsStore(MapPreferenceStore()).load()

        assertEquals(AgsProfileId.AURORA, state.activeProfile)
        // Aurora's default config maps to identity tuning, so a first run looks unchanged.
        assertTrue(AgsTuning.isIdentity(state.active))
        assertEquals(AgsProfiles.defaults(), state.configs)
    }

    @Test
    fun `save and load round-trips every profile independently`() {
        val store = MapPreferenceStore()
        val agsStore = AgsStore(store)
        val edited = AgsState.DEFAULT
            .withActive(AgsProfileId.SPATIAL)
            .withConfig(
                AgsProfileId.CINEMATIC,
                AgsConfiguration(
                    motion = AgsMotion.REDUCED,
                    ambient = AgsAmbient.OFF,
                    glass = AgsGlass.GLASS,
                    depth = AgsDepth.DEEP,
                    vignette = AgsVignette.STRONG
                )
            )
            .withConfig(
                AgsProfileId.PERFORMANCE,
                AgsConfiguration(depth = AgsDepth.RAISED, vignette = AgsVignette.SOFT)
            )

        agsStore.save(edited)
        val loaded = agsStore.load()

        assertEquals(edited, loaded)
        assertEquals(AgsProfileId.SPATIAL, loaded.activeProfile)
        assertEquals(AgsVignette.STRONG, loaded.configFor(AgsProfileId.CINEMATIC).vignette)
        assertEquals(AgsAmbient.OFF, loaded.configFor(AgsProfileId.CINEMATIC).ambient)
        assertEquals(AgsDepth.RAISED, loaded.configFor(AgsProfileId.PERFORMANCE).depth)
        assertEquals(AgsVignette.SOFT, loaded.configFor(AgsProfileId.PERFORMANCE).vignette)
    }

    @Test
    fun `editing one profile never mutates another`() {
        val store = MapPreferenceStore()
        val agsStore = AgsStore(store)
        val before = AgsProfiles.defaultConfig(AgsProfileId.AURORA)

        agsStore.save(
            AgsState.DEFAULT.withConfig(
                AgsProfileId.CLASSIC,
                AgsConfiguration(ambient = AgsAmbient.VIVID, glass = AgsGlass.GLASS)
            )
        )

        val loaded = agsStore.load()
        assertEquals(before, loaded.configFor(AgsProfileId.AURORA))
        assertEquals(AgsAmbient.VIVID, loaded.configFor(AgsProfileId.CLASSIC).ambient)
    }

    @Test
    fun `unknown and malformed storage values fall back to documented defaults`() {
        val store = MapPreferenceStore(
            strings = mutableMapOf(
                AgsStore.KEY_ACTIVE to "not-a-profile",
                "ags.classic.motion" to "warp-speed",
                "ags.classic.ambient" to "",
                "ags.classic.glass" to "chrome",
                "ags.classic.depth" to "abyss",
                "ags.classic.vignette" to "blackout"
            )
        )

        val state = AgsStore(store).load()

        assertEquals(AgsProfileId.AURORA, state.activeProfile)
        assertEquals(AgsProfiles.defaultConfig(AgsProfileId.CLASSIC), state.configFor(AgsProfileId.CLASSIC))
    }

    @Test
    fun `an empty store loads without any prior schema`() {
        val state = AgsStore(MapPreferenceStore()).load()
        assertEquals(AgsProfiles.all.toSet(), state.configs.keys)
        assertEquals(AgsProfiles.all.size, state.configs.size)
    }

    @Test
    fun `AgsState helpers keep a single active config`() {
        val state = AgsState.DEFAULT.withActive(AgsProfileId.PERFORMANCE)
        assertEquals(AgsProfileId.PERFORMANCE, state.activeProfile)
        assertEquals(AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE), state.active)

        val updated = state.withConfig(
            AgsProfileId.PERFORMANCE,
            state.active.copy(motion = AgsMotion.FULL)
        )
        assertEquals(AgsMotion.FULL, updated.active.motion)
        assertNotEquals(state.active.motion, updated.active.motion)
    }

    @Test
    fun `legacy video-fit keys from the previous AGS build are ignored and left intact`() {
        // The old build stored a resize mode per profile. Those keys must not be read back into
        // an AGS config, and a save must not overwrite or delete them (no destructive migration).
        val legacy = mutableMapOf(
            "ags.active_profile" to "cinematic",
            "ags.cinematic.video_fit" to "zoom",
            "ags.performance.video_fit" to "fixed_width"
        )
        val store = MapPreferenceStore(strings = legacy.toMutableMap())

        val loaded = AgsStore(store).load()
        assertEquals(AgsProfileId.CINEMATIC, loaded.activeProfile)
        assertEquals(AgsProfiles.defaultConfig(AgsProfileId.CINEMATIC), loaded.configFor(AgsProfileId.CINEMATIC))

        AgsStore(store).save(loaded)

        assertEquals("zoom", store.strings["ags.cinematic.video_fit"])
        assertEquals("fixed_width", store.strings["ags.performance.video_fit"])
        assertEquals("cinematic", store.strings["ags.active_profile"])
    }

    @Test
    fun `a save writes interface keys only`() {
        val store = MapPreferenceStore()
        AgsStore(store).save(AgsState.DEFAULT)

        assertFalse(store.strings.isEmpty())
        store.strings.keys.forEach { key ->
            assertTrue("unexpected AGS key: $key", key.startsWith("ags."))
            assertFalse("AGS must not write a video-fit key: $key", key.endsWith(AgsStore.LEGACY_SUFFIX_VIDEO_FIT))
            assertFalse("AGS must not write the player's resize mode: $key", key.contains("resize"))
        }
        // Exactly one active-profile key plus five fields per profile.
        assertEquals(1 + AgsProfiles.all.size * 5, store.strings.size)
    }
}
