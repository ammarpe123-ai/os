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

        assertEquals(AgsAmbient.BALANCED, AgsProfiles.defaultConfig(AgsProfileId.AURORA).ambient)
        assertEquals(AgsMotion.FULL, AgsProfiles.defaultConfig(AgsProfileId.AURORA).motion)

        assertEquals(AgsAmbient.VIVID, AgsProfiles.defaultConfig(AgsProfileId.SPATIAL).ambient)
        assertEquals(AgsGlass.GLASS, AgsProfiles.defaultConfig(AgsProfileId.SPATIAL).glass)

        assertEquals(AgsMotion.REDUCED, AgsProfiles.defaultConfig(AgsProfileId.CINEMATIC).motion)

        assertEquals(AgsAmbient.OFF, AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE).ambient)
        assertEquals(AgsMotion.REDUCED, AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE).motion)
    }

    @Test
    fun `performance is the lightest and spatial the most vivid`() {
        val performance = AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE)
        val spatial = AgsProfiles.defaultConfig(AgsProfileId.SPATIAL)
        assertTrue(spatial.ambient.scale > performance.ambient.scale)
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
        AgsVideoFit.entries.forEach { assertTrue(it.label.isNotBlank()) }
        AgsProfileId.entries.forEach { assertTrue(it.label.isNotBlank()) }
    }

    @Test
    fun `storage parsing is null and empty safe`() {
        assertEquals(AgsMotion.FULL, AgsMotion.fromStorage(null))
        assertEquals(AgsAmbient.BALANCED, AgsAmbient.fromStorage(""))
        assertEquals(AgsGlass.BALANCED, AgsGlass.fromStorage(null))
        assertEquals(AgsVideoFit.FIT, AgsVideoFit.fromStorage(null))
        assertEquals(AgsProfileId.AURORA, AgsProfileId.fromStorage(null))
    }
}
