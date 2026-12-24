package com.path.player.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the AURORA 3.0 token layer. These checks are pure JVM (no Compose host) so a token
 * regression fails fast even though the visual result can only be judged on a device.
 */
class OsFoundationTokensTest {

    private val spacing = listOf(
        OsSpacing.xxs, OsSpacing.xs, OsSpacing.sm, OsSpacing.md, OsSpacing.lg,
        OsSpacing.xl, OsSpacing.xxl, OsSpacing.xxxl, OsSpacing.huge
    )

    @Test
    fun `spacing scale is strictly ascending and starts at a hairline`() {
        assertEquals(2.dp, spacing.first())
        spacing.zipWithNext().forEach { (a, b) ->
            assertTrue("spacing $a must be smaller than $b", a < b)
        }
        assertEquals(OsSpacing.md, OsSpacing.rowHorizontal)
        assertEquals(OsSpacing.sm, OsSpacing.rowVertical)
    }

    @Test
    fun `radius scale is ascending and the sheet keeps its shipped corner`() {
        val radii = listOf(OsRadius.xs, OsRadius.sm, OsRadius.md, OsRadius.lg, OsRadius.xl)
        radii.zipWithNext().forEach { (a, b) -> assertTrue("radius $a must be smaller than $b", a < b) }
        assertTrue(OsRadius.pill > OsRadius.xl)
        assertEquals(28.dp, OsRadius.sheet)
        assertTrue("a sheet corner is larger than a control corner", OsRadius.sheet > OsRadius.lg)
    }

    @Test
    fun `strokes stay hairlines and the focus ring is thicker than a seam`() {
        assertEquals(1.dp, OsStroke.hairline)
        assertTrue(OsStroke.focus > OsStroke.hairline)
        assertEquals(OsStroke.focus, OsStroke.rail)
    }

    @Test
    fun `icon sizes are ordered and the control floor meets the accessibility minimum`() {
        val icons = listOf(
            OsSizing.iconXSmall, OsSizing.iconCompact, OsSizing.iconSmall,
            OsSizing.iconMedium, OsSizing.iconLarge, OsSizing.iconHero
        )
        icons.zipWithNext().forEach { (a, b) -> assertTrue("icon $a must be smaller than $b", a < b) }
        assertTrue(OsSizing.controlButton.value >= OsLayoutMetrics.MIN_TOUCH_TARGET_DP)
        assertTrue(OsSizing.thumbnailHeight > 0.dp)
    }

    @Test
    fun `focus ring colour is distinct from accent and error in both themes`() {
        OsAccent.entries.forEach { accent ->
            listOf(false, true).forEach { dark ->
                val colors = osColors(isDark = dark, accent = accent)
                assertNotEquals("focus must not be the accent, accent=$accent dark=$dark", colors.focus, colors.accent)
                assertNotEquals("focus must not be the error role, accent=$accent dark=$dark", colors.focus, colors.error)
            }
        }
    }

    @Test
    fun `overlay pill stays light on its scrim in both themes`() {
        listOf(false, true).forEach { dark ->
            val chrome = osPlayerChromeFor(dark)
            val ratio = OsContrast.ratio(
                OsPlayerChromeContrast.composite(
                    chrome.overlayPillContent,
                    chrome.overlayPillContent,
                    ChromeBackdrop.BLACK
                ),
                ChromeBackdrop.BLACK
            )
            assertTrue("overlay pill content must stay readable, dark=$dark", ratio >= 7.0)
            assertEquals(chrome.content, chrome.overlayPillContent)
            assertTrue("pill scrim must carry alpha", chrome.overlayPillContainer.alpha in 0.2f..0.9f)
        }
    }

    private object ChromeBackdrop {
        val BLACK = androidx.compose.ui.graphics.Color(0xFF000000)
    }
}
