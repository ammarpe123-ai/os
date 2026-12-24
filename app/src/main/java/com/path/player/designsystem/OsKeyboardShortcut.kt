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
 * - Text entry always wins. The shell listens in the bubble phase ([onKeyEvent]), so a focused
 *   text field consumes a typed character before the shell ever sees the event; typing "/" in
 *   Settings search can therefore not open another screen. [OsShortcutContext.textFieldFocused]
 *   covers hosts that cannot rely on dispatch order.
 * - "/" opens media-intelligence search from a browsing surface only: never inside the player,
 *   never on top of an already-open search or history surface.
 * - Space toggles playback only while the player is open and no sheet is covering it.
 * - Escape closes the topmost dismissible surface (search, history, more sheet, player sheet)
 *   and otherwise does nothing; it never exits the player, because Back (and the on-screen back
 *   button) own that.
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
    val playbackControlsLocked: Boolean = false,
    /** Full-bleed watch-history surface is on top of the navigation host. */
    val historyOpen: Boolean = false,
    /** The shell "more" sheet (Studio/Settings overflow) is open. */
    val moreSheetOpen: Boolean = false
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
            OsShortcutInput.SLASH -> when {
                context.playerOpen -> null
                context.searchOpen -> null
                context.historyOpen -> null
                context.moreSheetOpen -> null
                else -> OsShortcutIntent.OPEN_SEARCH
            }

            OsShortcutInput.ESCAPE -> when {
                context.searchOpen -> OsShortcutIntent.CLOSE_SURFACE
                context.historyOpen -> OsShortcutIntent.CLOSE_SURFACE
                context.moreSheetOpen -> OsShortcutIntent.CLOSE_SURFACE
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
        if (context.searchOpen || context.sheetOpen || context.historyOpen || context.moreSheetOpen) {
            add("Esc بستن")
        }
        if (OsKeyboardShortcuts.intent(OsShortcutInput.SLASH, context) == OsShortcutIntent.OPEN_SEARCH) {
            add("/ جست‌وجوی هوشمند")
        }
        if (context.playerOpen && context.hasMedia && !context.sheetOpen && !context.playbackControlsLocked) {
            add("Space پخش/توقف")
            add("F تمام‌صفحه")
        }
    }
}
