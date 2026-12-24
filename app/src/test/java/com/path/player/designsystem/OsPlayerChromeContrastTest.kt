package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The player overlay sits on video, not on an app surface, so its contrast cannot be covered by
 * the palette test. These assertions pin the chrome policy. Authored for Phase 7; not executed
 * in this pass.
 */
class OsPlayerChromeContrastTest {

    private val dark = osPlayerChromeFor(isDark = true)
    private val light = osPlayerChromeFor(isDark = false)

    @Test
    fun `primary chrome text clears AA on a black backdrop in both themes`() {
        assertTrue(OsPlayerChromeContrast.primaryTextRatio(dark) >= 7.0)
        assertTrue(OsPlayerChromeContrast.primaryTextRatio(light) >= 7.0)
    }

    @Test
    fun `secondary chrome text still clears AA`() {
        assertTrue(OsPlayerChromeContrast.mutedTextRatio(dark) >= 4.5)
        assertTrue(OsPlayerChromeContrast.mutedTextRatio(light) >= 4.5)
    }

    @Test
    fun `accent on media clears the non-text contrast floor`() {
        assertTrue(OsPlayerChromeContrast.accentRatio(dark) >= 3.0)
        assertTrue(OsPlayerChromeContrast.accentRatio(light) >= 3.0)
    }

    @Test
    fun `chrome never inverts with the theme except for the accent step`() {
        assertEquals(dark.content, light.content)
        assertEquals(dark.contentMuted, light.contentMuted)
        assertEquals(dark.scrimBottom, light.scrimBottom)
        assertEquals(dark.backdrop, light.backdrop)
        assertNotEquals(
            "the accent needs a slightly lighter step in light mode",
            dark.accentOnMedia,
            light.accentOnMedia
        )
    }

    @Test
    fun `stage gradient runs dark to darker`() {
        val top = OsContrast.relativeLuminance(dark.stageTop)
        val middle = OsContrast.relativeLuminance(dark.stageMiddle)
        val bottom = OsContrast.relativeLuminance(dark.stageBottom)
        assertTrue("stage must darken downwards", top > middle && middle > bottom)
        assertTrue("stage bottom must stay near black", bottom < 0.01)
    }

    @Test
    fun `composite resolves alpha against the backdrop`() {
        val resolved = OsPlayerChromeContrast.composite(
            foreground = dark.content,
            foregroundWithAlpha = dark.contentMuted,
            backdrop = dark.backdrop
        )
        assertEquals(1f, resolved.alpha, 0f)
        assertTrue(
            "flattened muted content stays grey, not pure white",
            resolved.red < dark.content.red
        )
    }
}
