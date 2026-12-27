package com.path.player.graphics

import org.junit.Assert.assertEquals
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
                    videoFit = AgsVideoFit.ZOOM
                )
            )
            .withConfig(
                AgsProfileId.PERFORMANCE,
                AgsConfiguration(videoFit = AgsVideoFit.FIXED_WIDTH)
            )

        agsStore.save(edited)
        val loaded = agsStore.load()

        assertEquals(edited, loaded)
        assertEquals(AgsProfileId.SPATIAL, loaded.activeProfile)
        assertEquals(AgsVideoFit.ZOOM, loaded.configFor(AgsProfileId.CINEMATIC).videoFit)
        assertEquals(AgsAmbient.OFF, loaded.configFor(AgsProfileId.CINEMATIC).ambient)
        assertEquals(AgsVideoFit.FIXED_WIDTH, loaded.configFor(AgsProfileId.PERFORMANCE).videoFit)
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
                "ags.classic.video_fit" to "diagonal"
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
}
