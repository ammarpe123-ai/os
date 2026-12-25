package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The keyboard policy is pure, so every branch is asserted here instead of on a device.
 * Authored for Phase 7; not executed in the Phase 7 authoring pass.
 */
class OsKeyboardShortcutTest {

    private val playing = OsShortcutContext(
        playerOpen = true,
        hasMedia = true
    )

    @Test
    fun `space toggles playback only inside an uncovered player`() {
        assertEquals(
            OsShortcutIntent.TOGGLE_PLAYBACK,
            OsKeyboardShortcuts.intent(OsShortcutInput.SPACE, playing)
        )
        assertNull(
            "space must do nothing on a browsing screen",
            OsKeyboardShortcuts.intent(OsShortcutInput.SPACE, playing.copy(playerOpen = false))
        )
        assertNull(
            "space must not scroll a list behind the player while a sheet is open",
            OsKeyboardShortcuts.intent(OsShortcutInput.SPACE, playing.copy(sheetOpen = true))
        )
        assertNull(
            "locked controls must not be bypassed from a keyboard",
            OsKeyboardShortcuts.intent(OsShortcutInput.SPACE, playing.copy(playbackControlsLocked = true))
        )
        assertNull(
            "no media means nothing to toggle",
            OsKeyboardShortcuts.intent(OsShortcutInput.SPACE, playing.copy(hasMedia = false))
        )
    }

    @Test
    fun `escape closes the topmost surface and nothing else`() {
        assertEquals(
            OsShortcutIntent.CLOSE_SURFACE,
            OsKeyboardShortcuts.intent(
                OsShortcutInput.ESCAPE,
                OsShortcutContext(playerOpen = true, sheetOpen = true, hasMedia = true)
            )
        )
        assertEquals(
            OsShortcutIntent.CLOSE_SURFACE,
            OsKeyboardShortcuts.intent(OsShortcutInput.ESCAPE, OsShortcutContext(searchOpen = true))
        )
        assertNull(
            "escape must never be a second back button",
            OsKeyboardShortcuts.intent(OsShortcutInput.ESCAPE, playing)
        )
    }

    @Test
    fun `f toggles fullscreen only from an uncovered player`() {
        assertEquals(
            OsShortcutIntent.TOGGLE_FULLSCREEN,
            OsKeyboardShortcuts.intent(OsShortcutInput.KEY_F, playing)
        )
        assertNull(OsKeyboardShortcuts.intent(OsShortcutInput.KEY_F, playing.copy(sheetOpen = true)))
        assertNull(OsKeyboardShortcuts.intent(OsShortcutInput.KEY_F, playing.copy(playerOpen = false)))
    }

    @Test
    fun `text entry always wins over a shortcut`() {
        OsShortcutInput.entries.forEach { input ->
            assertNull(
                "$input must reach the focused text field",
                OsKeyboardShortcuts.intent(
                    input,
                    playing.copy(textFieldFocused = true, searchOpen = true)
                )
            )
        }
    }

    @Test
    fun `picture in picture ignores shortcuts`() {
        OsShortcutInput.entries.forEach { input ->
            assertNull(
                "$input must be inert in a PiP window",
                OsKeyboardShortcuts.intent(input, playing.copy(inPictureInPicture = true))
            )
        }
    }

    @Test
    fun `hints list only bindings that are wired`() {
        val playerHints = OsKeyboardShortcuts.hints(playing)
        assertTrue(playerHints.any { it.contains("Space") })
        assertTrue(playerHints.any { it.contains("F ") || it.endsWith("F تمام‌صفحه") })
        assertTrue(
            "search is not a player binding",
            playerHints.none { it.startsWith("/") }
        )
        val browsing = OsKeyboardShortcuts.hints(OsShortcutContext())
        assertEquals(1, browsing.size)
        assertTrue("browsing advertises the wired search shortcut", browsing.single().startsWith("/"))
        val surfaceHints = OsKeyboardShortcuts.hints(OsShortcutContext(searchOpen = true))
        assertTrue(
            "Esc is advertised only while a surface is open",
            surfaceHints.any { it.startsWith("Esc ") && it.contains("بستن") }
        )
        assertTrue(
            "Esc must not be advertised on an idle browsing screen",
            browsing.none { it.startsWith("Esc") }
        )
    }

    @Test
    fun `slash opens search only from a clean browsing surface`() {
        assertEquals(
            OsShortcutIntent.OPEN_SEARCH,
            OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, OsShortcutContext())
        )
        assertNull(
            "search must not stack on itself",
            OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, OsShortcutContext(searchOpen = true))
        )
        assertNull(
            "history is a full-bleed surface; slash must not open search behind it",
            OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, OsShortcutContext(historyOpen = true))
        )
        assertNull(
            "the more sheet owns the input",
            OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, OsShortcutContext(moreSheetOpen = true))
        )
        assertNull(
            "the player owns its own keys",
            OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, playing)
        )
        assertNull(
            "picture in picture is inert",
            OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, OsShortcutContext(inPictureInPicture = true))
        )
    }

    @Test
    fun `escape closes history and the more sheet, but nothing when idle`() {
        assertEquals(
            OsShortcutIntent.CLOSE_SURFACE,
            OsKeyboardShortcuts.intent(OsShortcutInput.ESCAPE, OsShortcutContext(historyOpen = true))
        )
        assertEquals(
            OsShortcutIntent.CLOSE_SURFACE,
            OsKeyboardShortcuts.intent(OsShortcutInput.ESCAPE, OsShortcutContext(moreSheetOpen = true))
        )
        assertNull(
            "escape on an idle browsing screen is not a shortcut",
            OsKeyboardShortcuts.intent(OsShortcutInput.ESCAPE, OsShortcutContext())
        )
    }

    @Test
    fun `a focused text field keeps slash and escape`() {
        assertNull(
            OsKeyboardShortcuts.intent(
                OsShortcutInput.SLASH,
                OsShortcutContext(textFieldFocused = true)
            )
        )
        assertNull(
            OsKeyboardShortcuts.intent(
                OsShortcutInput.ESCAPE,
                OsShortcutContext(textFieldFocused = true, searchOpen = true)
            )
        )
    }
}
