package com.path.player.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgsProfilesTest {

    @Test
    fun `there are exactly six profiles with unique storage keys`() {
        assertEquals(6, AgsProfiles.all.size)
        val keys = AgsProfiles.all.map { it.storageValue }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `profile defaults match their documented intent`() {
        assertEquals(AgsAmbient.SUBTLE, AgsProfiles.defaultConfig(AgsProfileId.CLASSIC).ambient)
        assertEquals(AgsGlass.MATTE, AgsProfiles.defaultConfig(AgsProfileId.CLASSIC).glass)
        assertEquals(AgsVignette.NONE, AgsProfiles.defaultConfig(AgsProfileId.CLASSIC).vignette)

        assertEquals(AgsAmbient.BALANCED, AgsProfiles.defaultConfig(AgsProfileId.AURORA).ambient)
        assertEquals(AgsMotion.FULL, AgsProfiles.defaultConfig(AgsProfileId.AURORA).motion)
        assertEquals(AgsDepth.RAISED, AgsProfiles.defaultConfig(AgsProfileId.AURORA).depth)

        assertEquals(AgsAmbient.VIVID, AgsProfiles.defaultConfig(AgsProfileId.SPATIAL).ambient)
        assertEquals(AgsGlass.GLASS, AgsProfiles.defaultConfig(AgsProfileId.SPATIAL).glass)
        assertEquals(AgsDepth.DEEP, AgsProfiles.defaultConfig(AgsProfileId.SPATIAL).depth)
        assertEquals(AgsVignette.SOFT, AgsProfiles.defaultConfig(AgsProfileId.SPATIAL).vignette)

        assertEquals(AgsMotion.REDUCED, AgsProfiles.defaultConfig(AgsProfileId.CINEMATIC).motion)
        assertEquals(AgsVignette.STRONG, AgsProfiles.defaultConfig(AgsProfileId.CINEMATIC).vignette)

        assertEquals(AgsAmbient.OFF, AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE).ambient)
        assertEquals(AgsMotion.REDUCED, AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE).motion)
        assertEquals(AgsDepth.FLAT, AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE).depth)

        // Custom starts neutral so the user builds their own look from the shipped appearance.
        assertEquals(AgsConfiguration.DEFAULT, AgsProfiles.defaultConfig(AgsProfileId.CUSTOM))
    }

    @Test
    fun `the five presets are visually distinct from each other`() {
        val presets = AgsProfiles.all.filter { it != AgsProfileId.CUSTOM }
        val signatures = presets.map { profile ->
            val tuning = AgsTuning.toGraphicsTuning(AgsProfiles.defaultConfig(profile))
            listOf(
                tuning.ambientScale,
                tuning.glassScale,
                tuning.depthScale,
                tuning.vignetteScale,
                if (tuning.reduceMotion) 1f else 0f
            )
        }
        assertEquals(
            "every preset must have a unique effect signature",
            signatures.size,
            signatures.toSet().size
        )
    }

    @Test
    fun `Aurora and the neutral Custom default are identity so a first run looks unchanged`() {
        AgsProfiles.all.forEach { profile ->
            val identity = AgsTuning.isIdentity(AgsProfiles.defaultConfig(profile))
            val expected = profile == AgsProfileId.AURORA || profile == AgsProfileId.CUSTOM
            assertEquals("identity mismatch for $profile", expected, identity)
        }
    }

    @Test
    fun `performance is the lightest and spatial the most vivid`() {
        val performance = AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE)
        val spatial = AgsProfiles.defaultConfig(AgsProfileId.SPATIAL)
        assertTrue(spatial.ambient.scale > performance.ambient.scale)
        assertTrue(spatial.depth.scale > performance.depth.scale)
        assertNotEquals(performance.motion, spatial.motion)
    }

    @Test
    fun `all profile labels and descriptions are non-blank`() {
        AgsProfiles.all.forEach { profile ->
            assertTrue(profile.label.isNotBlank())
            assertTrue(profile.description.isNotBlank())
        }
    }

    @Test
    fun `enum labels are non-blank for every option`() {
        AgsMotion.entries.forEach { assertTrue(it.label.isNotBlank()) }
        AgsAmbient.entries.forEach { assertTrue(it.label.isNotBlank()) }
        AgsGlass.entries.forEach { assertTrue(it.label.isNotBlank()) }
        AgsDepth.entries.forEach { assertTrue(it.label.isNotBlank()) }
        AgsVignette.entries.forEach { assertTrue(it.label.isNotBlank()) }
        AgsProfileId.entries.forEach { assertTrue(it.label.isNotBlank()) }
    }

    @Test
    fun `storage parsing is null and empty safe`() {
        assertEquals(AgsMotion.FULL, AgsMotion.fromStorage(null))
        assertEquals(AgsAmbient.BALANCED, AgsAmbient.fromStorage(""))
        assertEquals(AgsGlass.BALANCED, AgsGlass.fromStorage(null))
        assertEquals(AgsDepth.RAISED, AgsDepth.fromStorage(null))
        assertEquals(AgsVignette.NONE, AgsVignette.fromStorage(""))
        assertEquals(AgsProfileId.AURORA, AgsProfileId.fromStorage(null))
    }

    @Test
    fun `scales are ordered so the labels mean what they say`() {
        assertTrue(AgsAmbient.OFF.scale < AgsAmbient.SUBTLE.scale)
        assertTrue(AgsAmbient.SUBTLE.scale < AgsAmbient.BALANCED.scale)
        assertTrue(AgsAmbient.BALANCED.scale < AgsAmbient.VIVID.scale)
        assertTrue(AgsDepth.FLAT.scale < AgsDepth.RAISED.scale)
        assertTrue(AgsDepth.RAISED.scale < AgsDepth.DEEP.scale)
        assertTrue(AgsVignette.NONE.scale < AgsVignette.SOFT.scale)
        assertTrue(AgsVignette.SOFT.scale < AgsVignette.STRONG.scale)
        // Lower glass scale means more translucent.
        assertTrue(AgsGlass.GLASS.scale < AgsGlass.BALANCED.scale)
        assertTrue(AgsGlass.BALANCED.scale < AgsGlass.MATTE.scale)
    }
}
