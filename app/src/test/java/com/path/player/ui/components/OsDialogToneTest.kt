package com.path.player.ui.components

import com.path.player.designsystem.OsAccent
import com.path.player.designsystem.OsContrast
import com.path.player.designsystem.osColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Proves the dialog vocabulary keeps a destructive confirm visually distinct from an ordinary
 * one and readable in both themes. Authored for Phase 7; not executed in this pass.
 */
class OsDialogToneTest {

    @Test
    fun `destructive confirm uses the error role not the accent`() {
        OsAccent.entries.forEach { accent ->
            listOf(false, true).forEach { dark ->
                val colors = osColors(isDark = dark, accent = accent)
                val spec = OsDialogTones.spec(OsDialogTone.DESTRUCTIVE, colors)
                assertEquals("accent=$accent dark=$dark", colors.error, spec.accent)
                assertNotEquals("accent=$accent dark=$dark", colors.accent, spec.accent)
            }
        }
    }

    @Test
    fun `warning and destructive tones require an explicit confirm press`() {
        val colors = osColors(isDark = true, accent = OsAccent.VIOLET)
        assertTrue(OsDialogTones.spec(OsDialogTone.DESTRUCTIVE, colors).requiresExplicitAck)
        assertTrue(OsDialogTones.spec(OsDialogTone.WARNING, colors).requiresExplicitAck)
        assertFalse(OsDialogTones.spec(OsDialogTone.CONFIRM, colors).requiresExplicitAck)
    }

    @Test
    fun `dialog body text stays readable on the dialog container`() {
        listOf(false, true).forEach { dark ->
            val colors = osColors(isDark = dark, accent = OsAccent.VIOLET)
            OsDialogTone.entries.forEach { tone ->
                val spec = OsDialogTones.spec(tone, colors)
                val ratio = OsContrast.ratio(spec.content, spec.container)
                assertTrue("tone=$tone dark=$dark contrast $ratio", ratio >= 4.5)
            }
        }
    }

    @Test
    fun `each tone has its own icon so colour is never the only signal`() {
        val icons = OsDialogTone.entries.map { OsDialogTones.icon(it) }
        assertEquals(OsDialogTone.entries.size, icons.toSet().size)
    }
}
