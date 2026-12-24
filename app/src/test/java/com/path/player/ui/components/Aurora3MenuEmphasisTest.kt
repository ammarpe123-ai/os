package com.path.player.ui.components

import androidx.compose.ui.text.font.FontWeight
import com.path.player.designsystem.OsAccent
import com.path.player.designsystem.osColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the AURORA 3.0 menu vocabulary: one deterministic visual state per row and a colour
 * mapping where a destructive row never borrows the ordinary accent and a disabled row is faded.
 * Authored for Phase 7 slice 2; NOT executed in this pass.
 */
class Aurora3MenuEmphasisTest {

    @Test
    fun `disabled wins over every other flag`() {
        assertEquals(Aurora3MenuEmphasis.DISABLED, aurora3MenuEmphasis(enabled = false, destructive = true, selected = true))
        assertEquals(Aurora3MenuEmphasis.DISABLED, aurora3MenuEmphasis(enabled = false, destructive = false, selected = true))
    }

    @Test
    fun `destructive wins over selected but loses to disabled`() {
        assertEquals(Aurora3MenuEmphasis.DESTRUCTIVE, aurora3MenuEmphasis(enabled = true, destructive = true, selected = true))
        assertEquals(Aurora3MenuEmphasis.DESTRUCTIVE, aurora3MenuEmphasis(enabled = true, destructive = true, selected = false))
    }

    @Test
    fun `selected is used only when nothing stronger applies`() {
        assertEquals(Aurora3MenuEmphasis.SELECTED, aurora3MenuEmphasis(enabled = true, destructive = false, selected = true))
        assertEquals(Aurora3MenuEmphasis.NORMAL, aurora3MenuEmphasis(enabled = true, destructive = false, selected = false))
    }

    @Test
    fun `every emphasis state is reachable`() {
        val produced = setOf(
            aurora3MenuEmphasis(enabled = false, destructive = false, selected = false),
            aurora3MenuEmphasis(enabled = true, destructive = true, selected = false),
            aurora3MenuEmphasis(enabled = true, destructive = false, selected = true),
            aurora3MenuEmphasis(enabled = true, destructive = false, selected = false)
        )
        assertEquals(Aurora3MenuEmphasis.entries.toSet(), produced)
    }

    @Test
    fun `only the selected row is emphasised`() {
        assertEquals(FontWeight.SemiBold, aurora3MenuFontWeight(Aurora3MenuEmphasis.SELECTED))
        assertEquals(FontWeight.Normal, aurora3MenuFontWeight(Aurora3MenuEmphasis.NORMAL))
        assertEquals(FontWeight.Normal, aurora3MenuFontWeight(Aurora3MenuEmphasis.DESTRUCTIVE))
        assertEquals(FontWeight.Normal, aurora3MenuFontWeight(Aurora3MenuEmphasis.DISABLED))
    }

    @Test
    fun `destructive content uses the error role not the accent in both themes`() {
        OsAccent.entries.forEach { accent ->
            listOf(false, true).forEach { dark ->
                val colors = osColors(isDark = dark, accent = accent)
                val content = Aurora3MenuTones.contentColor(Aurora3MenuEmphasis.DESTRUCTIVE, colors)
                assertEquals("accent=$accent dark=$dark", colors.error, content)
                assertNotEquals("accent=$accent dark=$dark", colors.accent, content)
            }
        }
    }

    @Test
    fun `selected content uses the accent and normal uses the primary text`() {
        val colors = osColors(isDark = true, accent = OsAccent.VIOLET)
        assertEquals(colors.accent, Aurora3MenuTones.contentColor(Aurora3MenuEmphasis.SELECTED, colors))
        assertEquals(colors.textPrimary, Aurora3MenuTones.contentColor(Aurora3MenuEmphasis.NORMAL, colors))
    }

    @Test
    fun `disabled content is faded so it never reads as a live action`() {
        val colors = osColors(isDark = false, accent = OsAccent.VIOLET)
        val content = Aurora3MenuTones.contentColor(Aurora3MenuEmphasis.DISABLED, colors)
        assertTrue("disabled alpha ${content.alpha}", content.alpha < 1f)
    }
}
