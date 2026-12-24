# OS 6.0 — Phase 7: AURORA 3.0 Interface Transformation

**status: PARTIAL — slice 1 and slice 2 delivered (shared foundation, dialogs/menus, player chrome,
accessibility, keyboard, and — slice 2 — full menu unification, one shared sheet body, per-item
menu descriptions). The transformation is not complete and is not verified.**

Date: 2026-12-24
Branch: `development/os-6.0-media-intelligence-20261223`
Author: OpenHands agent, on the user's explicit instruction
«مرحله بعدی رو توسعه بده @OpenHands» (Phase 7 implementation only; no release, merge, PR or tag).

---

## 1. Repository state

| Item | Value |
| --- | --- |
| Repository | `/workspace/project/os` (`https://github.com/ammarpe123-ai/os.git`) |
| Branch | `development/os-6.0-media-intelligence-20261223` |
| Starting HEAD | `b3df09ad7563bb9e60d31e35c326ca85f4add64d` (Phase 6 docs follow-up) |
| Starting worktree | clean, no untracked files |
| Remote HEAD before work | `b3df09ad7563bb9e60d31e35c326ca85f4add64d` — verified with `git ls-remote`, not only the local tracking ref |
| Local vs remote before work | 0 ahead / 0 behind |
| Clone depth | shallow (`grafted`); ancestry was not needed for this phase |
| Ending HEAD | `ce3dcd0d0cc43600f934e9e1183598f25d6b6170` (slice-1 commit), pushed fast-forward and re-verified with `git ls-remote` |

No stash, reset, clean, rebase, amend, force push or history rewrite was performed. `main`, the shared
OS 4.1 branch, the OS 5.1 integration branch, the OS 5.2 feature branch, PR #11, release branches, tags
and signing configuration were never touched. Package id, `applicationId`, `versionCode`,
`versionName`, permissions, dependencies, Gradle files and the capability catalog are unchanged.

---

## 2. Reconnaissance

### 2.1 What the UI architecture actually is

- `MainActivity.kt` (~3.2k lines) owns playback, library state, persistence and navigation. Screens are
  stateless and callback-driven.
- `ui/OsAppShell.kt` is the app shell: it renders either the navigation host (bottom bar under the
  breakpoint, rail above it, via `AuroraNavigationModel.layoutFor`) or a full-bleed surface (player,
  history, intelligence search).
- `designsystem/` holds the token layer: `OsTheme.kt` (`OsColors`, `OsPalette` façade, `OsContrast`,
  `OsSystemBars`), `OsTokens.kt` (`OsRadius`, `OsDepth`), `OsSpacing.kt`/`OsDimens`, `OsMotion.kt`
  (`LocalOsMotion`, reduced-motion aware), `OsLayoutMetrics.kt` (`MIN_TOUCH_TARGET_DP = 48`), and the
  AURORA surfaces (`AuroraSurfaces.kt`: `OsSpatialSurface`, `OsGlassPanel`, `auroraPressScale`).
- `ui/components/` is the shared component set (`OsComponents.kt`, `AuroraComponents.kt`,
  `Aurora2Components.kt`, `Os6Components.kt`, `MediaInfoCards.kt`).

### 2.2 Drift found (the real gap)

| Area | Finding |
| --- | --- |
| Page headers | **Three** competing implementations: `Os6PageHeader` (PRISM, used by 4 screens), `AuroraPageHeader` (used by Studio sub-pages and history/playlists), `OsAuroraToolbar` (Aurora 1.x). Different type scale, different divider, different back affordance. |
| Section headers | `OsSectionHeader` → `OsAuroraSectionHeader`, plus a fourth hand-rolled heading (`AuroraSectionHeading`) duplicating the rail + eyebrow + title. |
| Empty states | `OsEmptyState` and `AuroraEmptyState` both existed with different icon treatment and spacing. |
| Status pills | `OsStatusPill` (border + `labelMedium`) and `Os6StatusPill` (no border + `labelSmall`) rendered the same facts differently. |
| Notices | `OsMessageCard` and `AuroraNotice` were the same primitive twice. |
| Dialogs | **10** raw `AlertDialog` call sites across 10 files; each chose its own container colour, confirm emphasis and dismiss wording ("لغو" vs "انصراف"). Destructive confirms used a hand-built red `Surface`. |
| Menus | Player overflow used bare Material `DropdownMenu`/`DropdownMenuItem`, so its container/radius/elevation disagreed with every card in the app. |
| Player colours | Raw literals: `Color.White` ×11, `Color(0xCC000000)`, `Color(0xA11111A)`, `Color(0xFFF4F2FA)`, `Color(0xFFB9A5FF)`, audio-stage gradient stops — spread over `PlayerScreen.kt`, `AudioPlayerScreen.kt`, `PlaybackOverlayActions.kt`. Light mode had no policy for "chrome over video" at all. |
| Keyboard | No hardware-keyboard path anywhere, although `Phase 7` scope requires `/`, `Esc`, `Space`. |
| Bidi | 23 `OsBidiText` call sites existed, but Settings → About interpolated the raw version name and application id into a Persian sentence. |

### 2.3 Screen / component inventory (Phase 7 view)

| Surface | Header | Foundation state after this slice |
| --- | --- | --- |
| Home | `Os6PageHeader` | shared; hero/sections on shared components |
| Library hub / Library / Folder detail / Series | `Os6PageHeader` + `OsSectionHeader` | shared |
| Media intelligence search | `Os6PageHeader` + `OsSectionHeader` | shared |
| Player (portrait + fullscreen) | none (overlay) | **migrated to `OsPlayerChrome` + `Aurora3Menu` + `Aurora3Dialog` hosts** |
| Player sheets (tools/speed/subtitles/audio/sleep/queue) | `Os6PageHeader` inside sheet | shared |
| History | `AuroraPageHeader` → now the same body as `Os6PageHeader` | shared |
| Playlists | `AuroraPageHeader`, 3 raw dialogs | **migrated** to shared dialogs |
| Settings | `Os6PageHeader`, searchable sections, advanced disclosure | shared; About now isolates Latin runs |
| Studio hub and every Studio sub-page | `Os6PageHeader`/`AuroraPageHeader` + `OsSectionHeader` | shared header body |
| Vault / Backup / Health / Analytics / Chapters | Studio header | **dialogs migrated**; headers now one body |
| App lock | `AuroraPageHeader` | shared |

---

## 3. What was implemented in this slice

### 3.1 New foundation files

| File | Purpose |
| --- | --- |
| `designsystem/OsPlayerChrome.kt` | Tokens for chrome painted over media: `content`, `contentMuted`, `scrimTop`, `scrimBottom`, `pillContainer`, `accentOnMedia`, audio-stage gradient stops, `backdrop`, `stageGlowPrimary/Secondary`, `stageHairline`. Pure `osPlayerChromeFor(isDark)` plus `OsPlayerChromeContrast` (ratio helpers and an alpha `composite`). |
| `designsystem/OsAccessibility.kt` | `OsActionId` (28 actions) → canonical Persian label, `OsA11y.label/allLabels`, `Modifier.osIconAction(id)`, `Modifier.osActionSemantics(text)`, `MIN_TOUCH_TARGET_DP`. |
| `designsystem/OsKeyboardShortcut.kt` | Pure keyboard policy: `OsShortcutInput`, `OsShortcutIntent`, `OsShortcutContext`, `OsKeyboardShortcuts.intent/hints`. Text entry, PiP and locked controls always win over a shortcut. |
| `ui/components/Aurora3Dialog.kt` | `Aurora3Dialog` with `OsDialogTone` (confirm / warning / destructive) and pure `OsDialogTones.spec/icon`. Destructive confirm is filled with the **error** role, never the accent; every tone has its own icon so colour is never the only signal. |
| `ui/components/Aurora3Menu.kt` | `Aurora3Menu`, `Aurora3MenuItem`, `Aurora3DestructiveMenuItem`: one container, one radius, one border, 48 dp rows, disabled items announced as disabled. |

### 3.2 Duplicates collapsed (one implementation per primitive)

- `AuroraPageHeader` and `OsAuroraToolbar` now **delegate** to `Os6PageHeader`. `Os6PageHeader` gained a
  nullable `eyebrow` (a compact toolbar has no room for one) and uses the shared back label.
- `AuroraSectionHeading` now renders through `OsSectionHeader` (rail, eyebrow and title typography live
  in one place; the count badge and action sit in the action slot).
- `OsEmptyState` → `AuroraEmptyState`; `OsStatusPill` → `Os6StatusPill` (with a new `WARNING` tone so the
  `positive = false` case maps to a real tone instead of a private palette); `OsMessageCard` →
  `AuroraNotice`; `OsConfirmDialog` → `Aurora3Dialog`.
- `OsSelectableRow` gained an optional `trailing` slot (used by the playlist picker instead of a
  hand-built `TextButton` list).

All of these keep their original names and parameter lists, so **no call site outside this change set had
to be touched** and the previously large surface (48 `OsStatusPill`, 4 `OsEmptyState` and 4
`AuroraEmptyState` call sites) inherits the unified body automatically.

### 3.3 Call-site migrations

- **Dialogs (10 → 0 raw `AlertDialog`).** History (clear history), Analytics (clear stats), Backup
  (replace-all import), Vault (delete item), Health (cache cleanup), Playlists (rename / delete /
  add-videos picker), Chapters (rename), auto-subtitle translation consent, and the shell playlist picker
  all render through `Aurora3Dialog` with an explicit tone. Wording and behaviour are unchanged; only
  the surface, icon and confirm emphasis are shared. `AlertDialog` imports that became dead were removed.
- **Player chrome.** `PlayerScreen.kt` (portrait overlay, transport buttons, quick chips, tools chevron,
  fullscreen overlay, seek feedback, scrims), `AudioPlayerScreen.kt` (audio stage) and
  `PlaybackOverlayActions.kt` now read `osPlayerChrome()` instead of literal colours. The player has
  **zero** remaining raw colour literals.
- **Menus.** The player overflow menu uses `Aurora3Menu`/`Aurora3MenuItem` with the same five actions in
  the same order and the same `onDismiss` behaviour.
- **Bidi.** Settings → About isolates the installed version name and application id with
  `OsBidiText.isolateLtr`, so a Latin run inside a Persian sentence can no longer reorder.

### 3.4 Keyboard wiring (real, not decorative)

`PlayerScreen` installs `Modifier.onPreviewKeyEvent` on both its fullscreen and portrait roots:

- `Space` → `onTogglePlay()` — only with media, no sheet open, controls unlocked.
- `F` → `onToggleFullscreen()`.
- `Esc` → closes the open sheet and the overflow menu; it never exits the player.
- Held keys are ignored (`nativeKeyEvent.repeatCount > 0`) so a repeat cannot spam play/pause.

The `/` → open search intent is defined in the pure policy but **deliberately not wired**: a shell-wide
preview handler cannot know whether a text field has focus before the key is delivered, and typing `/`
into Settings search must not open another screen. It is not advertised in `hints()` and is documented
as reserved.

---

## 4. Feature preservation — evidence from source tracing

| Feature | Why it still works |
| --- | --- |
| Playback transport, seek, speed, tracks | Only colours changed in `PlayerTransportButton`, `PlayerQuickChip`, `PlaybackProgressPanel`; every callback (`onTogglePlay`, `onSeek`, `onSpeed`, `onSelectAudio`, `onSelectSubtitle`) is untouched. |
| Overlay reveal / auto-hide / lock | `PlayerControlsVisibility`, `chrome.showTopBar/showTransport`, `markInteraction()` calls are unchanged; the new key handler calls the same `markInteraction()`. |
| Subtitle sheet, appearance, offset, tracks | `PlayerSheetHost`/`SubtitleSheet` untouched apart from inherited dialog/menu components; all sheet callbacks forwarded verbatim. |
| Audio-only surface | `AudioStage` still renders the same content; the gradient stops now come from `chrome.stageTop/Middle/Bottom` with identical values (`#14141F`, `#090910`, `#050508`) — pixel-identical. |
| PiP | The `pipMode` early return is untouched; `chrome.backdrop` replaces `Color.Black` (`0xFF000000`). |
| Backup replace-all | Same `applyBackup(pending, replace = true)` call, same guard `pendingImport != null`; only the dialog body moved. |
| Vault delete / cache cleanup / history clear / stats clear | Identical `repository.delete(target.id)`, `CacheCleanupPolicy.eligibleFiles(...)`, `onClear()` calls and identical user-visible outcomes. |
| Subtitles consent (ML Kit download) | Same `launch(pending, consent = true)` and same consent text; only the dialog surface changed. |
| Chapter rename | Same `ChapterEditor.rename(...)` result handling, including `ChapterEditResult.Rejected` notice. |
| Playlist add/rename/delete | Same `onAddToPlaylist`, `onRenamePlaylist`, `onDeletePlaylist`, same `LocalPlaylistPolicy.MAX_NAME_LENGTH` clamp. |
| Settings | Only the About subtitle string changed; every toggle and persisted key untouched. |
| Navigation, deep links, back | No route, `BackHandler` or destination code was modified. The player's existing `BackHandler`s still run before the new key handler matters (`Esc` ≠ Back). |

No capability was added, upgraded or removed. `app/src/test/resources/os4-capability-matrix.json` was
not regenerated because the catalog did not change.

---

## 5. Design decisions

- **Chrome over media is theme-independent.** Video is dark in both themes, so a light-mode variant
  would reduce contrast. Only the accent step changes (`#B9A7FF` dark, `#C8BAFF` light) because the
  lighter step is what reads on a black frame in light mode.
- **Tone, not colour, at the call site.** A screen states `CONFIRM`/`WARNING`/`DESTRUCTIVE`; the shared
  surface decides colour and emphasis. That is what stops the "red but not really red" drift.
- **Destructive ≠ accent.** A delete confirmation is filled with `error`; the ordinary accent stays
  reserved for "the thing you came here to do".
- **Dialogs keep the platform implementation.** TalkBack focus trap, Back handling and window-level
  dismissal come from `AlertDialog`; hand-rolling a `Dialog` would have been a regression in exactly the
  behaviours Phase 7 asks for.
- **Motion.** New components animate nothing: `auroraPressScale` collapses to identity under reduced
  motion, dialog windows follow the system animator scale, and the prism/glow gradients are static.
- **Accessibility.** Every icon-only action in the migrated surfaces uses `OsA11y.label(...)` (Persian,
  unique per action) and keeps the 48 dp floor; menu items and dialog buttons are ≥ 48 dp; status pills
  gained an explicit `WARNING` tone so meaning is not carried by colour alone (the tone also selects a
  different label in the calling screen).
- **Bidi.** Latin runs go through `OsBidiText`; the About row is the last place that interpolated one raw.
- **Performance.** The new components add no state, no allocation in layout, and no extra recomposition:
  `osPlayerChrome()` reads `LocalOsColors` once per composable and returns a small immutable data class.
  No blur, no shader, no per-frame work was introduced.

---

## 6. Tests authored — NOT RUN

Authored as source only. Nothing below was executed; per the user's explicit instruction **no Gradle
task, unit test, instrumentation test, compile, lint, assemble, emulator or device QA was run in this
phase.**

| Test | What it pins |
| --- | --- |
| `designsystem/OsKeyboardShortcutTest` | Space/Esc/F gating (no sheet, unlocked, has media), text-field precedence, PiP inertness, hints never advertise the unwired `/` binding |
| `designsystem/OsAccessibilityLabelsTest` | no blank/duplicate labels, Persian text, 48 dp floor, total lookup |
| `designsystem/OsPlayerChromeContrastTest` | chrome text ≥ 7:1, muted ≥ 4.5:1, accent ≥ 3:1 on black, theme independence, stage gradient monotonicity, alpha flattening |
| `ui/components/OsDialogToneTest` | destructive uses `error` (never `accent`) for every accent/theme pair, warning+destructive require an explicit press, body contrast ≥ 4.5, one icon per tone |

These are pure JVM tests with no Compose test rule and no device dependency.

---

## 7. Remaining gaps (why this is PARTIAL)

The Phase 7 acceptance list requires **every** screen on the shared foundation and device QA across
phone/tablet/TV. That is not what this pass delivered. Still open:

1. **Raw `.dp`/`.sp` literals.** `.sp` literals outside the theme are already zero, but roughly 900
   `.dp` literals remain across screens. `OsSpacing`/`OsDimens` exist; migrating every literal is a
   screen-by-screen pass with real visual risk and no compiler feedback in this environment.
2. **Header adoption on the remaining Studio sub-pages.** They already resolve to one header body
   through `AuroraPageHeader`, but the internal `StudioSubHeader` wrapper still exists and should be
   removed in the next slice.
3. **Menus.** Only the player overflow uses `Aurora3Menu`; other `DropdownMenu` sites (Studio overflow,
   library sort/more) are unconverted.
4. **Sheets.** `ModalBottomSheet` styling still relies on `OsTheme` defaults; a shared
   `Aurora3Sheet` (drag handle, corner radius, scrim, reduced-motion enter/exit) is not written yet.
5. **`/` search shortcut** is defined but not wired (see §3.4), and no shell-level `Esc` handler exists.
6. **D-pad / TV focus maps**, keyboard focus order audits and screen-reader walkthroughs are untouched.
7. **Iconography** is still a mix of Material outlined/filled; a single icon set was not enforced.
8. **Performance measurement** (frame time on a mid-range device) was not attempted — it requires a
   device, which this environment does not have.
9. **Nothing is verified.** No compile evidence exists for these edits. The four gates
   (`:app:testDebugUnitTest`, `:app:lintDebug`, `:app:compileDebugAndroidTestKotlin`,
   `:app:assembleDebug`) must run before any of this is called working, and the six-round independent
   bug audit comes after Phase 7.

Known risks introduced by this slice, to be checked at the first build:

- `Aurora3Dialog`'s `content` parameter is nullable and every call site passes it by name; the trailing
  lambda form was deliberately avoided.
- `Os6PageHeader`'s parameter order changed (`title` first). All four call sites use named arguments;
  this was verified by grep, not by the compiler.
- `Aurora3Menu` relies on the Material3 `DropdownMenu` overload that accepts `shape`, `containerColor`,
  `tonalElevation` and `border`. That overload exists in the Material3 version pinned by the Compose BOM
  in `libs.versions.toml`, but this is a static reading, not a compile.
- The player key handler depends on something in the subtree holding focus for key events to arrive;
  a touch-only session will not exercise it.

---

## 8. Honest status

Phase 7 = **PARTIAL, slice 1 of N**. The shared foundation, the dialog/menu vocabulary, the player
chrome token layer, the accessibility label registry and the keyboard policy are implemented and wired
at the call sites listed above. The application-wide transformation described in
`docs/OS6.0-IMPLEMENTATION-ROADMAP.md` §Phase 7 is **not** complete, **not** verified, and **not**
device-checked. OS 6.0 remains incomplete.

---

## 9. Slice 2 (2026-12-24)

### 9.1 Starting state and reconnaissance (verified, not assumed)

| Item | Value |
| --- | --- |
| Repository | `/workspace/project/os` (`https://github.com/ammarpe123-ai/os.git`) |
| Branch | `development/os-6.0-media-intelligence-20261223` |
| Starting HEAD | `11fe13bcb490b2930777dfa719940bc00b0eff3c` (slice-1 docs follow-up) |
| Remote HEAD before work | `11fe13bcb490b2930777dfa719940bc00b0eff3c` — verified with `git ls-remote`, not only the local tracking ref |
| Slice-1 implementation commit | `ce3dcd0d0cc43600f934e9e1183598f25d6b6170` — proven an ancestor of HEAD after `git fetch --deepen=100` |
| Worktree before work | clean, no untracked files |
| Local vs remote before work | 0 ahead / 0 behind |
| Ending HEAD | `84c99d0a5ffcac32540281acf4eac619d275b053` (slice-2 commit), pushed fast-forward and re-verified with `git ls-remote` |

Reconnaissance corrected two claims in the slice-1 report and found the real remaining gaps:

- **There is no `ModalBottomSheet` anywhere.** The slice-1 report referred to "ModalBottomSheet hosts"
  that do not exist. Sheets are a custom `OsBottomSheet` in `AuroraComponents.kt` **and** a private
  `PlayerSheet` in `PlayerScreen.kt` — two hand-built bodies. Worse, `OsBottomSheet` had **zero call
  sites** (dead code), so the "shared" sheet was never used; the player was the only live host.
- **`OsSpacing` had zero references** in `app/src/main/java`; the spacing token scale exists but was
  never adopted. `OsDimens` is used (66 refs). 781 raw `.dp` literals remain.
- **Seven raw `DropdownMenu` sites remained** despite the slice-1 claim that the menu vocabulary was
  done: `OsComponents.kt` (two media "more" menus), `LibraryScreen` (sort), `FoldersScreen` (sort),
  `AiStudioScreen` (model picker), `StudioScreen` (`VideoSelector`), and `PlaybackOverlayActions`
  (player orientation menu — still a player surface, still raw).
- **`StudioSubHeader`** is a thin delegate to `AuroraPageHeader` (which delegates to `Os6PageHeader`).
  The single header *body* already exists; the wrapper is only indirection, used by ~20 studio pages
  with an optional trailing action.
- **Keyboard/TV.** The only key handling is the player's `onPreviewKeyEvent` (Space/F/Esc). There is no
  `focusRequester`, `focusProperties`, or `tv-material`/leanback dependency; `NavigationBar`/
  `NavigationRail` items are Material focusable, but there is no explicit D-pad map. The manifest still
  declares optional leanback + `LEANBACK_LAUNCHER`, so TV runs the same Compose UI with default focus.

### 9.2 What slice 2 implemented

1. **Every menu in the app now uses `Aurora3Menu`.** The seven raw `DropdownMenu` sites were migrated;
   `grep` confirms **zero** raw `DropdownMenu`/`DropdownMenuItem` remain outside `Aurora3Menu.kt`.
   The migrated surfaces are: library sort, folder sort, AI model picker, studio `VideoSelector`,
   the two media "more" menus (grid + list), and the player orientation menu. Behaviour is unchanged:
   same items, same order, same `onClick`/`onDismiss` calls; only the container/row style is shared.
   The orientation menu keeps its "✓" marker and now also marks the current row via `selected`.
2. **`Aurora3MenuItem` gained a pure, tested visual-state vocabulary.** `Aurora3MenuEmphasis`
   (`DISABLED`/`DESTRUCTIVE`/`SELECTED`/`NORMAL`) with deliberate precedence, `aurora3MenuFontWeight`,
   and `Aurora3MenuTones.contentColor`. New, backward-compatible parameters `selected`, `textMaxLines`
   and `textOverflow` (default `Ellipsis`) preserve the previous `VideoSelector` single-line ellipsis.
   A destructive row still uses `error`, never the accent.
3. **One shared sheet body: `Aurora3Sheet`.** New `ui/components/Aurora3Sheet.kt` consolidates the
   scrim + glass + reduced-motion slide + drag handle + labelled close + optional scroll/height.
   - `PlayerSheet` (the only live host) now **delegates** to it with identical geometry: 28 dp top
     corners (new token `OsRadius.sheet = 28.dp`), 16 dp padding (`OsSpacing.lg`), 10 dp row spacing,
     560 dp scroll ceiling, `navigationBarsPadding`, 48 dp close target.
   - The dead `OsBottomSheet` now **delegates** to `Aurora3Sheet` too, so there is exactly one sheet
     implementation in the app (the old duplicate body was removed).
4. **Accessibility for menus.** The media grid/list "more" triggers now announce the item:
   «گزینههای بیشتر برای <name>» instead of an identical generic label on every card, so TalkBack can
   distinguish rows. Menu rows keep their Material button semantics and the 48 dp floor.
5. **Header indirection reduced.** `StudioSubHeader` now calls the single header body
   (`Os6PageHeader`) directly instead of routing through the `AuroraPageHeader` alias. The thin wrapper
   is intentionally kept (see 9.5) because ~20 call sites pass an optional trailing action and inlining
   them by hand without a compiler would add churn and risk without removing real duplication.
6. **Token adoption in new shared code.** `Aurora3Sheet` reads `OsSpacing.lg` and `OsRadius.sheet`;
   `Aurora3Menu` already read `OsRadius.md`. Broad literal migration is deliberately deferred (9.5).

### 9.3 Files touched in slice 2

Modified:
- `app/src/main/java/com/path/player/designsystem/OsTokens.kt` (`OsRadius.sheet`)
- `app/src/main/java/com/path/player/ui/components/Aurora3Menu.kt` (emphasis/tone spec, params)
- `app/src/main/java/com/path/player/ui/components/AuroraComponents.kt` (`OsBottomSheet` delegates)
- `app/src/main/java/com/path/player/ui/components/OsComponents.kt` (two media menus + descriptions)
- `app/src/main/java/com/path/player/ui/LibraryScreen.kt` (sort menu)
- `app/src/main/java/com/path/player/ui/FoldersScreen.kt` (sort menu)
- `app/src/main/java/com/path/player/ui/studio/AiStudioScreen.kt` (model picker menu)
- `app/src/main/java/com/path/player/ui/studio/StudioScreen.kt` (`VideoSelector`, `StudioSubHeader`)
- `app/src/main/java/com/path/player/ui/PlayerScreen.kt` (`PlayerSheet` delegates)
- `app/src/main/java/com/path/player/feature/player/PlaybackOverlayActions.kt` (orientation menu)

Added:
- `app/src/main/java/com/path/player/ui/components/Aurora3Sheet.kt`

### 9.4 Tests authored — NOT RUN

Authored as source only. Per the user's explicit instruction, **no Gradle task, unit test,
instrumentation test, compile, lint, assemble, emulator or device QA was run.**

| Test | What it pins |
| --- | --- |
| `ui/components/Aurora3MenuEmphasisTest` | emphasis precedence (disabled > destructive > selected > normal), every state reachable, only selected is emphasised, destructive uses `error` not `accent` in both themes, selected uses `accent`, disabled is faded |
| `ui/components/Aurora3SheetGeometryTest` | `OsRadius.sheet == 28 dp` and `OsSpacing.lg == 16 dp`, so the shared sheet cannot silently change the previous player-sheet geometry |

These are pure JVM tests with no Compose test rule and no device dependency.

### 9.5 Remaining gaps (why Phase 7 is still PARTIAL)

1. **Raw `.dp` literals** (~781) and **`OsSpacing` is still unadopted outside the new sheet.** A blanket
   rewrite is explicitly avoided (visual-regression risk with no compiler); it needs a screen-by-screen
   pass with build feedback.
2. **`StudioSubHeader` wrapper remains** (thin delegate). Inlining 20 call sites by hand without a
   compiler is deferred; the header *body* is already single.
3. **`/` search shortcut is still unwired**, and there is still no shell-level `Esc`. A shell-wide
   preview handler cannot reliably know whether a text field holds focus before the key is consumed, so
   wiring it now could steal `/` from Settings search. It stays defined and unit-tested but unadvertised.
4. **D-pad / TV focus maps are not implemented.** Exact blocker: no `androidx.tv`/`tv-material`/
   leanback library is on the classpath, there is no `focusRequester`/`focusProperties` anywhere, and
   the player surface is a Media3 `PlayerView` (`AndroidView`, `useController = false`) whose D-pad
   handling is not wired. Basic traversal relies only on Compose default focusability of `clickable`
   surfaces; a partial map without device QA would risk trapping focus. Documented, not guessed.
5. **Sheet migration is complete for the live host, but no screen besides the player uses a sheet**;
   there is nothing else to migrate. This is now a closed item, not a gap.
6. **Icon-set unification, performance measurement and all device/emulator QA remain**, as in slice 1.
7. **Nothing is verified.** No compile evidence exists for these edits; the four gates
   (`:app:testDebugUnitTest`, `:app:lintDebug`, `:app:compileDebugAndroidTestKotlin`,
   `:app:assembleDebug`) and the six-round independent bug audit remain outstanding.

### 9.6 Known risks introduced by slice 2 (to check at the first build)

- `Aurora3Sheet` nests two `AnimatedVisibility` nodes keyed on `visible`, mirroring the previous
  `PlayerSheet`; this is a static reading, not a compile. `OsBottomSheet` now fades instead of using a
  `tween(0)` under reduced motion — acceptable because it has no live caller.
- `Aurora3MenuItem` added parameters with defaults; every existing call site uses named arguments, so
  the additions are source-compatible. Verified by grep, not by the compiler.
- `StudioScreen.VideoSelector` now marks the current row with `selected = video == selected`; if
  `LibraryVideo` is not value-equal this only affects the bold state, never selection behaviour.
- Unused imports may remain in files whose inline bodies were removed (`PlayerScreen`,
  `AuroraComponents`, and the migrated menu files). Kotlin does not fail on unused imports; lint was
  not run to confirm.

### 9.7 Status

Phase 7 remains **PARTIAL**. Slice 2 closes the menu-unification and shared-sheet gaps and advances
menu accessibility, but raw-`.dp` adoption, the `/` shortcut, D-pad/TV focus, icon unification,
performance measurement, the four build gates and all device QA remain. OS 6.0 is **not complete**.
