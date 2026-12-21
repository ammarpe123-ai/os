package com.path.player.designsystem

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsPaletteTest {

    @Test
    fun `both themes keep readable text and accent contrast`() {
        OsAccent.entries.forEach { accent ->
            listOf(false, true).forEach { dark ->
                val colors = osColors(isDark = dark, accent = accent)
                val label = "accent=$accent dark=$dark"
                assertAtLeast(4.5, colors.textPrimary, colors.background, "textPrimary $label")
                assertAtLeast(4.5, colors.textSecondary, colors.background, "textSecondary $label")
                assertAtLeast(4.5, colors.textMuted, colors.background, "textMuted $label")
                assertAtLeast(4.5, colors.textPrimary, colors.card, "card text $label")
                assertAtLeast(4.5, colors.textPrimary, colors.accentContainer, "accent container text $label")
                assertAtLeast(4.5, colors.textMuted, colors.surface, "muted on surface $label")
                assertAtLeast(4.5, colors.textMuted, colors.surfaceRaised, "muted on raised $label")
                assertAtLeast(4.5, colors.textMuted, colors.surfaceElevated, "muted on elevated $label")
                assertAtLeast(4.5, colors.onAccent, colors.accent, "onAccent $label")
                assertAtLeast(4.5, colors.error, colors.background, "error $label")
                assertAtLeast(4.5, colors.success, colors.background, "success $label")
                assertAtLeast(4.5, colors.warning, colors.background, "warning $label")
            }
        }
    }

    @Test
    fun `light theme is a tuned pearl surface not a dark inversion`() {
        val dark = osColors(isDark = true, accent = OsAccent.VIOLET)
        val light = osColors(isDark = false, accent = OsAccent.VIOLET)
        assertNotEquals(dark.background, light.background)
        assertNotEquals(dark.card, light.card)
        assertTrue(OsContrast.relativeLuminance(light.background) > 0.7)
        assertTrue(OsContrast.relativeLuminance(dark.background) < 0.02)
    }

    @Test
    fun `surface hierarchy has distinct steps in both themes`() {
        listOf(false, true).forEach { dark ->
            val colors = osColors(isDark = dark, accent = OsAccent.VIOLET)
            val surfaces = listOf(
                colors.background,
                colors.surface,
                colors.surfaceRaised,
                colors.surfaceElevated,
                colors.card
            )
            assertTrue("surface roles must not collapse: $surfaces", surfaces.toSet().size >= 4)
        }
    }

    @Test
    fun `system bars follow theme background and icon polarity`() {
        val light = osColors(isDark = false, accent = OsAccent.VIOLET)
        val dark = osColors(isDark = true, accent = OsAccent.VIOLET)

        val lightBars = OsSystemBars.style(light)
        val darkBars = OsSystemBars.style(dark)

        assertEquals(light.background.toArgb(), lightBars.colorArgb)
        assertEquals(dark.background.toArgb(), darkBars.colorArgb)
        assertTrue(lightBars.useDarkIcons)
        assertFalse(darkBars.useDarkIcons)
    }

    private fun assertAtLeast(minimum: Double, foreground: androidx.compose.ui.graphics.Color, background: androidx.compose.ui.graphics.Color, label: String) {
        val ratio = OsContrast.ratio(foreground, background)
        assertTrue("$label contrast $ratio < $minimum", ratio >= minimum)
    }
}
