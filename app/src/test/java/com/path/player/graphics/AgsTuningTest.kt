package com.path.player.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgsTuningTest {

    @Test
    fun `ambient glass depth vignette and reduced motion map from the config`() {
        val config = AgsConfiguration(
            motion = AgsMotion.REDUCED,
            ambient = AgsAmbient.VIVID,
            glass = AgsGlass.GLASS,
            depth = AgsDepth.DEEP,
            vignette = AgsVignette.STRONG
        )

        val tuning = AgsTuning.toGraphicsTuning(config)

        assertEquals(AgsAmbient.VIVID.scale, tuning.ambientScale, 0.0001f)
        assertEquals(AgsGlass.GLASS.scale, tuning.glassScale, 0.0001f)
        assertEquals(AgsDepth.DEEP.scale, tuning.depthScale, 0.0001f)
        assertEquals(AgsVignette.STRONG.scale, tuning.vignetteScale, 0.0001f)
        assertTrue(tuning.reduceMotion)
    }

    @Test
    fun `full motion never reduces motion`() {
        val tuning = AgsTuning.toGraphicsTuning(AgsConfiguration(motion = AgsMotion.FULL))
        assertFalse(tuning.reduceMotion)
    }

    @Test
    fun `the tuning carries interface values only`() {
        // Structural guarantee: the AGS effect surface has no video member at all, so no
        // profile can express a resize mode, crop, decoder or colour change.
        val names = com.path.player.designsystem.OsGraphicsTuning::class.java
            .declaredFields
            .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) && !it.isSynthetic }
            .map { it.name }
            .toSet()
        assertEquals(
            setOf("ambientScale", "glassScale", "depthScale", "vignetteScale", "reduceMotion"),
            names
        )
    }

    @Test
    fun `identity is true only for the balanced raised full-motion config`() {
        assertTrue(AgsTuning.isIdentity(AgsConfiguration.DEFAULT))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(ambient = AgsAmbient.OFF)))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(glass = AgsGlass.GLASS)))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(depth = AgsDepth.FLAT)))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(vignette = AgsVignette.SOFT)))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(motion = AgsMotion.REDUCED)))
    }

    @Test
    fun `every profile default maps to a valid, in-range tuning`() {
        AgsProfiles.all.forEach { profile ->
            val tuning = AgsTuning.toGraphicsTuning(AgsProfiles.defaultConfig(profile))
            assertTrue(tuning.ambientScale >= 0f)
            assertTrue(tuning.glassScale > 0f)
            assertTrue(tuning.depthScale >= 0f)
            assertTrue(tuning.vignetteScale >= 0f)
            assertEquals(tuning.ambientScale, tuning.normalizedAmbient, 0.0001f)
            assertEquals(tuning.glassScale, tuning.normalizedGlass, 0.0001f)
            assertEquals(tuning.depthScale, tuning.normalizedDepth, 0.0001f)
            assertEquals(tuning.vignetteScale, tuning.normalizedVignette, 0.0001f)
        }
    }

    @Test
    fun `performance flattens the interface and spatial deepens it`() {
        val performance = AgsTuning.toGraphicsTuning(AgsProfiles.defaultConfig(AgsProfileId.PERFORMANCE))
        val spatial = AgsTuning.toGraphicsTuning(AgsProfiles.defaultConfig(AgsProfileId.SPATIAL))

        assertEquals(0f, performance.ambientScale, 0.0001f)
        assertEquals(0f, performance.depthScale, 0.0001f)
        assertEquals(0f, performance.vignetteScale, 0.0001f)
        assertTrue(performance.reduceMotion)

        assertTrue(spatial.depthScale > performance.depthScale)
        assertTrue(spatial.ambientScale > performance.ambientScale)
    }
}
