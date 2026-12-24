package com.path.player.designsystem

/**
 * AURORA 3.0 keyboard model.
 *
 * OS is a touch-first app, but a hardware keyboard (tablet with a folio, TV remote with a
 * key-mapped remote app, ChromeOS, DeX) is a real input device and the previous releases had
 * no keyboard path at all. This object is the whole policy, in pure Kotlin, so the rules are
 * testable without a device and a screen cannot invent its own competing binding.
 *
 * Safety rules encoded here:
 * - Text entry always wins. While a text field has focus, no shortcut fires, so typing "/" or
 *   a space never triggers navigation or playback.
 * - "/" opens search only from a browsing surface, never from inside the player. (The rule is
 *   defined and unit-tested; it is not wired to a host yet — see the Phase 7 report.)
 * - Space toggles playback only while the player is open and no sheet is covering it.
 * - Escape closes the topmost dismissible surface and otherwise does nothing; it never exits the
 *   player, because Back (and the on-screen back button) own that.
 */
enum class OsShortcutInput {
    SLASH,
    ESCAPE,
    SPACE,
    KEY_F
}

enum class OsShortcutIntent {
    OPEN_SEARCH,
    CLOSE_SURFACE,
    TOGGLE_PLAYBACK,
    TOGGLE_FULLSCREEN
}

/**
 * The minimum state a shortcut decision needs. Kept flat and primitive so it can be built from
 * any host (shell, player, test) without pulling Compose or Media3 into the policy.
 */
data class OsShortcutContext(
    val playerOpen: Boolean = false,
    val inPictureInPicture: Boolean = false,
    val sheetOpen: Boolean = false,
    val searchOpen: Boolean = false,
    val textFieldFocused: Boolean = false,
    val hasMedia: Boolean = false,
    val playbackControlsLocked: Boolean = false
)

object OsKeyboardShortcuts {

    /**
     * Resolves one key press to at most one intent. Returning null means "not handled", so the
     * host lets the event continue to the focused control (a text field, a slider, a list).
     */
    fun intent(input: OsShortcutInput, context: OsShortcutContext): OsShortcutIntent? {
        if (context.textFieldFocused) return null
        if (context.inPictureInPicture) return null
        return when (input) {
            // Reserved: opening the intelligence screen from "/" is defined here but not yet
            // wired to a host, because a shell-wide key handler cannot know whether a text
            // field has focus before the key is consumed. It is not advertised in [hints].
            OsShortcutInput.SLASH ->
                if (!context.playerOpen && !context.searchOpen) OsShortcutIntent.OPEN_SEARCH else null

            OsShortcutInput.ESCAPE -> when {
                context.searchOpen -> OsShortcutIntent.CLOSE_SURFACE
                context.sheetOpen -> OsShortcutIntent.CLOSE_SURFACE
                else -> null
            }

            OsShortcutInput.SPACE -> when {
                !context.playerOpen -> null
                !context.hasMedia -> null
                context.sheetOpen -> null
                context.playbackControlsLocked -> null
                else -> OsShortcutIntent.TOGGLE_PLAYBACK
            }

            OsShortcutInput.KEY_F -> when {
                !context.playerOpen -> null
                context.sheetOpen -> null
                else -> OsShortcutIntent.TOGGLE_FULLSCREEN
            }
        }
    }

    /**
     * Human-readable hint list for a keyboard cheat-sheet. Only bindings that are actually
     * wired into a host appear here.
     */
    fun hints(context: OsShortcutContext): List<String> = buildList {
        if (context.textFieldFocused || context.inPictureInPicture) return@buildList
        if (context.searchOpen || context.sheetOpen) add("Esc بستن")
        if (context.playerOpen && context.hasMedia && !context.sheetOpen && !context.playbackControlsLocked) {
            add("Space پخش/توقف")
            add("F تمام‌صفحه")
        }
    }
}
