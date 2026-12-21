# OS 4.5 — device-feedback polish (2026-12-21)

Scope: one cohesive increment for three defects reported after real-device testing of the
OS 4.1.0 debug APK. No package, version, schema, permission, dependency, engine or network
change. PR #11 remains draft, open and unmerged. This is **not** completion of Effortless
Experience 2.0.

## 1. Player controls did not reappear after auto-hide

### Root cause

`OsGesturePlayerView` extends Media3 `PlayerView`. The app disables Media3's native
controller (`useController = false`), and `PlayerView.setUseController(false)` makes the view
non-clickable. `OsGesturePlayerView.onTouchEvent` forwarded every event to
`super.onTouchEvent(event)`, which returned `false` for `ACTION_DOWN`. Android therefore
stopped delivering `MOVE`/`UP` to the view, so the `GestureDetector` never reached
`onSingleTapConfirmed` and the Compose overlay was never revealed. The old
`ACTION_UP -> performClick()` call was also unreachable because `UP` was never delivered.

### Fix

- `OsGesturePlayerView` consumes its own touch stream while still forwarding every event to
  the existing `GestureDetector` and horizontal/vertical gesture handlers.
- A confirmed blank-area tap goes through `performClick()`; the override invokes
  `onSurfaceTap` only when interaction is unlocked. Locked controls and open sheets consume
  the tap without changing visibility.
- `feature/player/PlayerControlsVisibility.kt` is now a small state machine
  (`PlayerControlsState`) with one rule: a valid surface tap or control interaction always
  reveals, never hides. Every interaction increments `interactionNonce`, which restarts the
  hide timer.
- Default timeout is **7 seconds** (`DEFAULT_AUTO_HIDE_DELAY_MS`). The existing playback
  behaviour preferences now persist a choice of 4, 7 or 10 seconds
  (`auto_hide_seconds`), exposed in Settings only while auto-hide is enabled.
- Auto-hide remains disabled while paused, locked, under a sheet or menu, while an
  accessibility service is enabled, and while the host is not resumed. Entering/leaving
  fullscreen, PiP or a new media item reveals the overlay.

### Regression tests

`PlayerControlsVisibilityTest` covers visible -> timeout -> tap -> visible, repeated taps
resetting the timer, sheet/menu blocking, locked controls, lifecycle pause, deterministic
clamping and idempotent timeout. `PlayerBehaviorPreferencesTest` covers the new delay
round-trip and fallback. View-level touch delivery is fixed in
`OsGesturePlayerView.onTouchEvent`; it has no JVM test because the project has no Robolectric
or emulator in this environment.

## 2. Light and dark theme quality

### Scope

- `designsystem/OsTheme.kt`: tuned the light palette as a deliberately designed pearl
  hierarchy (background, raised, elevated, sunken, card, borders, muted text, disabled
  states) instead of a white inversion; tuned dark surfaces and borders for the same
  hierarchy. Added `OsSystemBars` so both themes paint status/navigation bars with the app
  background and flip icon polarity; light mode no longer inherits the platform's dark
  `Theme.Material` status bar. API 29+ navigation-bar contrast scrim is disabled and the
  window background matches the theme during startup/recreation.
- `designsystem/OsTokens.kt`: raised/elevated/floating depth elevations increased slightly
  (2/4/10 dp) so light cards have a visible but quiet lift.
- `designsystem/AuroraSurfaces.kt`: light-mode spatial surfaces get a subtle vertical
  gradient, stronger border and softer shadow; glass panels get a light-only 8 dp lift and
  a slightly stronger border.
- Shared components: setting/switch icon containers and selected segmented controls now use
  `accentContainer`; selected labels use `textPrimary` on the container (Ember's accent on
  its container was below 4.5:1), selected chips keep `onAccent` on the accent brush.
- `OsPaletteTest` now checks `textPrimary` on `accentContainer`, `textMuted` on surface,
  raised and elevated surfaces, and verifies both themes' system-bar color and icon
  polarity. All accent families and both themes keep at least 4.5:1 for body text roles.

No theme selection, dynamic-color or accent behavior changed. No screen was redesigned.

## 3. Subtitle presentation

### Scope

- `SubtitleAppearance` defaults are now a 10 % bottom inset, 62 % black background, bold
  text and an outline edge. The base fractional text size is 0.058 (Media3's default is
  0.0533), with the existing 0.75–1.50 user scale clamped to 0.045–0.085.
- New persisted settings: edge style (outline / shadow / none) and bold. They are exposed
  in Settings next to the existing size, color, background and position controls.
- `SubtitleAppearance.styleSpec()` is a pure, unit-tested mapping to
  `CaptionStyleCompat` values; `PlayerView.applySubtitleAppearance()` is the single
  renderer path used by the player for embedded tracks and external SRT/WebVTT/ASS/SSA
  tracks.
- Track selection, cue timing, sync, persistence and user overrides are untouched. User
  appearance intentionally overrides embedded ASS/SSA styling (`setApplyEmbeddedStyles(false)`),
  which is the existing behavior and now documented in the settings copy.

### Regression tests

`SubtitleStyleSpecTest` covers default readability values, edge-style mapping, bold/normal
mapping and clamping of scale/background. Existing Persian formatter and bidi tests remain
unchanged.

## Verification (automated only)

- `:app:testDebugUnitTest` — 0 failures.
- `:app:lintDebug` — 0 errors (warnings reported in the final task summary).
- `:app:compileDebugAndroidTestKotlin` — successful.
- `:app:assembleDebug` — successful; APK path and SHA-256 reported in the task summary.
- `git diff --check` — clean.

## Limitations

- **NOT DEVICE-VERIFIED.** There is no emulator or `/dev/kvm` in this environment. The user
  will verify tap-to-reveal, timer reset, lock/sheet/lifecycle behavior, both themes and
  subtitle appearance on a real phone.
- No physical-device QA was performed for ASS/SSA external subtitles or mixed-direction
  Persian/Latin cues; the renderer path is shared and timing/track code is unchanged.
- View-level touch delivery has no automated test; the pure visibility state machine and
  preference round-trips are covered.
