package com.path.player.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenBrightnessPolicyTest {

    @Test
    fun `an app override wins over the system setting`() {
        assertEquals(
            0.8f,
            ScreenBrightnessPolicy.startLevel(windowOverride = 0.8f, systemBrightness = 51),
            0.0001f
        )
    }

    @Test
    fun `the system level is used when the window has no override`() {
        assertEquals(
            51f / 255f,
            ScreenBrightnessPolicy.startLevel(windowOverride = -1f, systemBrightness = 51),
            0.0001f
        )
    }

    @Test
    fun `an unreadable system setting falls back to the midpoint`() {
        assertEquals(
            ScreenBrightnessPolicy.FALLBACK_LEVEL,
            ScreenBrightnessPolicy.startLevel(windowOverride = -1f, systemBrightness = -1),
            0.0001f
        )
    }

    @Test
    fun `an out of range system setting is not trusted`() {
        assertNull(ScreenBrightnessPolicy.normalizedSystemBrightness(-1))
        assertNull(ScreenBrightnessPolicy.normalizedSystemBrightness(1023))
        assertEquals(1f, ScreenBrightnessPolicy.normalizedSystemBrightness(255) ?: -1f, 0.0001f)
        assertEquals(0f, ScreenBrightnessPolicy.normalizedSystemBrightness(0) ?: -1f, 0.0001f)
    }

    @Test
    fun `an override outside the range is clamped`() {
        assertEquals(1f, ScreenBrightnessPolicy.startLevel(windowOverride = 4f, systemBrightness = 0), 0.0001f)
        assertEquals(0f, ScreenBrightnessPolicy.startLevel(windowOverride = 0f, systemBrightness = 200), 0.0001f)
    }
}
