package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsMotionTest {
    @Test
    fun `full motion exposes non-zero durations`() {
        assertTrue(OsMotion.FULL.animated)
        assertTrue(OsMotion.FULL.enterMs > 0)
        assertTrue(OsMotion.FULL.stateMs > 0)
    }

    @Test
    fun `reduced motion collapses every duration to zero`() {
        val motion = OsMotion.REDUCED

        assertFalse(motion.animated)
        assertEquals(0, motion.enterMs)
        assertEquals(0, motion.exitMs)
        assertEquals(0, motion.stateMs)
        assertEquals(0, motion.staggerMs)
    }

    @Test
    fun `preference and system animator scale both force reduced motion`() {
        assertEquals(OsMotion.REDUCED, OsMotion.resolve(reducedMotion = true, systemAnimatorScale = 1f))
        assertEquals(OsMotion.REDUCED, OsMotion.resolve(reducedMotion = false, systemAnimatorScale = 0f))
        assertEquals(OsMotion.FULL, OsMotion.resolve(reducedMotion = false, systemAnimatorScale = 1f))
    }
}
