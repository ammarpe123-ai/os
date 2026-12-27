package com.path.player.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgsTuningTest {

    @Test
    fun `ambient and glass scales and reduced motion map from the config`() {
        val config = AgsConfiguration(
            motion = AgsMotion.REDUCED,
            ambient = AgsAmbient.VIVID,
            glass = AgsGlass.GLASS
        )

        val tuning = AgsTuning.toGraphicsTuning(config)

        assertEquals(AgsAmbient.VIVID.scale, tuning.ambientScale, 0.0001f)
        assertEquals(AgsGlass.GLASS.scale, tuning.glassScale, 0.0001f)
        assertTrue(tuning.reduceMotion)
    }

    @Test
    fun `full motion never reduces motion`() {
        val tuning = AgsTuning.toGraphicsTuning(AgsConfiguration(motion = AgsMotion.FULL))
        assertFalse(tuning.reduceMotion)
    }

    @Test
    fun `video fit maps to the Media3 resize mode constants`() {
        // These integer values mirror androidx.media3.ui.AspectRatioFrameLayout.
        assertEquals(0, AgsTuning.resizeMode(AgsConfiguration(videoFit = AgsVideoFit.FIT)))
        assertEquals(1, AgsTuning.resizeMode(AgsConfiguration(videoFit = AgsVideoFit.FIXED_WIDTH)))
        assertEquals(2, AgsTuning.resizeMode(AgsConfiguration(videoFit = AgsVideoFit.FIXED_HEIGHT)))
        assertEquals(3, AgsTuning.resizeMode(AgsConfiguration(videoFit = AgsVideoFit.FILL)))
        assertEquals(4, AgsTuning.resizeMode(AgsConfiguration(videoFit = AgsVideoFit.ZOOM)))
    }

    @Test
    fun `video fit round-trips through resize mode`() {
        AgsVideoFit.entries.forEach { fit ->
            assertEquals(fit, AgsVideoFit.fromResizeMode(fit.resizeMode))
        }
        // An unknown mode is reported as FIT rather than inventing a mode.
        assertEquals(AgsVideoFit.FIT, AgsVideoFit.fromResizeMode(99))
    }

    @Test
    fun `identity is true only for the balanced full-motion config`() {
        assertTrue(AgsTuning.isIdentity(AgsConfiguration.DEFAULT))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(ambient = AgsAmbient.OFF)))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(glass = AgsGlass.GLASS)))
        assertFalse(AgsTuning.isIdentity(AgsConfiguration(motion = AgsMotion.REDUCED)))
    }

    @Test
    fun `every profile default maps to a valid tuning`() {
        AgsProfiles.all.forEach { profile ->
            val tuning = AgsTuning.toGraphicsTuning(AgsProfiles.defaultConfig(profile))
            assertTrue(tuning.ambientScale >= 0f)
            assertTrue(tuning.glassScale > 0f)
        }
    }
}
