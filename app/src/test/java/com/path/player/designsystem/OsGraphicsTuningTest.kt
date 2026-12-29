package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsGraphicsTuningTest {

    @Test
    fun `the default is the shipped interface`() {
        val tuning = OsGraphicsTuning.DEFAULT
        assertEquals(1f, tuning.ambientScale, 0f)
        assertEquals(1f, tuning.glassScale, 0f)
        assertEquals(1f, tuning.depthScale, 0f)
        assertEquals(0f, tuning.vignetteScale, 0f)
        assertFalse(tuning.reduceMotion)
    }

    @Test
    fun `hand-edited values are clamped instead of blanking the interface`() {
        val extreme = OsGraphicsTuning(
            ambientScale = 40f,
            glassScale = 0.01f,
            depthScale = 40f,
            vignetteScale = 40f
        )
        assertEquals(1.6f, extreme.normalizedAmbient, 0f)
        assertEquals(0.35f, extreme.normalizedGlass, 0f)
        assertEquals(1.4f, extreme.normalizedDepth, 0f)
        assertEquals(0.45f, extreme.normalizedVignette, 0f)
        assertTrue(extreme.normalizedGlass > 0f)
    }

    @Test
    fun `negative and non-finite values are rejected at construction`() {
        val rejected = listOf<() -> Unit>(
            { OsGraphicsTuning(ambientScale = -1f) },
            { OsGraphicsTuning(glassScale = 0f) },
            { OsGraphicsTuning(depthScale = -0.1f) },
            { OsGraphicsTuning(vignetteScale = -1f) },
            { OsGraphicsTuning(ambientScale = Float.NaN) },
            { OsGraphicsTuning(glassScale = Float.POSITIVE_INFINITY) },
            { OsGraphicsTuning(depthScale = Float.NaN) },
            { OsGraphicsTuning(vignetteScale = Float.NaN) }
        )
        rejected.forEach { construct ->
            val failed = runCatching(construct).isFailure
            assertTrue("an invalid tuning value was accepted", failed)
        }
    }

    @Test
    fun `zero depth and zero vignette are valid flattened values`() {
        val flat = OsGraphicsTuning(depthScale = 0f, vignetteScale = 0f)
        assertEquals(0f, flat.normalizedDepth, 0f)
        assertEquals(0f, flat.normalizedVignette, 0f)
    }

    @Test
    fun `a profile can only ever reduce motion`() {
        // AGS reduced motion ORs with the appearance preference; it can never re-enable motion.
        val systemReduced = OsMotion.resolve(reducedMotion = true, systemAnimatorScale = 1f)
        assertFalse(systemReduced.animated)

        val agsReduced = OsMotion.resolve(
            reducedMotion = false || OsGraphicsTuning(reduceMotion = true).reduceMotion,
            systemAnimatorScale = 1f
        )
        assertFalse(agsReduced.animated)

        val neither = OsMotion.resolve(
            reducedMotion = false || OsGraphicsTuning(reduceMotion = false).reduceMotion,
            systemAnimatorScale = 1f
        )
        assertTrue(neither.animated)
    }
}
