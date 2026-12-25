# OS 6.0 — Domain 4 static audit: UI, AURORA, navigation & accessibility

Date: 2026-12-25. Branch: `development/os-6.0-media-intelligence-20261223`.
Scope: domain 4 only — app-wide shell and Compose navigation, AURORA 3.0 presentation, screen
state (empty / loading / error), dialogs, sheets and menus, keyboard / D-pad / focus,
accessibility semantics, RTL and text overflow, responsive sizing, system insets, and UI
lifecycle/performance hazards. Domains 1–3 (playback engine, library/scanning,
subtitles/transcript) were **not** re-audited; a change was made there only where a UI
integration defect was directly evidenced.

Static reading only.

**Status: six confirmed defects fixed (all in Domain 4), one focused test method authored and
NOT run. Nothing was built, compiled, linted, tested, benchmarked or run on an emulator or a
device. This is not a bug-free claim and not a runtime-verified claim.**

## Preflight

| Check | Evidence |
| --- | --- |
| Repo root | `/workspace/project/os` → `https://github.com/ammarpe123-ai/os.git` (fetch/push) |
| Branch | `git rev-parse --abbrev-ref HEAD` → `development/os-6.0-media-intelligence-20261223` |
| Local HEAD | `git rev-parse HEAD` → `e5e35c96022af84d9e437f50ecfc84cb9ca3f16b` (the expected Domain 3 commit) |
| Remote HEAD | `git ls-remote origin …` → `e5e35c96022af84d9e437f50ecfc84cb9ca3f16b refs/heads/development/os-6.0-media-intelligence-20261223` |
| Ahead / behind | `git rev-list --left-right --count HEAD...origin/…` → `0  0` |
| Latest commit | `e5e35c9 fix(subtitles): keep the real subtitle format and WebVTT header metadata` |
| Worktree before edits | clean, no untracked files (`git status --porcelain` empty) |
| Clone | `git rev-parse --is-shallow-repository` → `true` (grafted); no history-dependent operation was needed, so no fetch/deepen was issued |

Preflight passed, so the audit proceeded. No reset, clean, stash, rebase, amend or force-push
was performed at any point, and nothing outside the authorized branch was touched. `main`, the
shared OS 4.1 branch, the OS 5.1 integration branch, PR #11, tags, signing, versions,
dependencies, the manifest and the schemas were not modified.

## Method

Read-only static inspection of the whole UI layer, then targeted verification of each
suspicion against the code that actually executes:

- Shell / navigation: `ui/OsAppShell.kt` (634 lines), `ui/OsNavigation.kt` (366),
  `ui/aurora2/AuroraNavigationModel.kt`, `MainActivity` navigation state.
- Pure UI models: `ui/aurora2/{AuroraHomeModel, EffortlessHomeModel, AuroraLibraryModel,
  AuroraSettingsModel, AuroraPlayerChromeModel}`, `ui/{LibraryBrowseModel, FolderBrowseModel}`.
- Screens: Home, LibraryHub/Library, Folders, History, Playlists, Settings, MediaIntelligence,
  AppLock and all `ui/studio/*` pages.
- Shared components: `ui/components/{OsComponents, AuroraComponents, Aurora2Components,
  Os6Components, Aurora3Dialog, Aurora3Sheet, AuroraSurfaceGlass}`,
  `designsystem/{OsTheme, AuroraSurfaces, OsAccessibility, OsKeyboardShortcut, OsIconography}`.
- Cross-cutting greps: `AlertDialog(`, `BackHandler`, `Aurora3Sheet(`, `navigationBarsPadding|
  statusBarsPadding|windowInsetsPadding|safeDrawing`, `focusRequester|focusable(|onFocusChanged`,
  `contains("`, `onKeyEvent|onPreviewKeyEvent`, `PlayerDpadPolicy`, `emptyAction`.

Every finding below is anchored in a code path that exists in this tree at the preflight HEAD;
nothing is inferred from documentation alone, and no finding is based on an unverified runtime
assumption except where explicitly labelled as a risk.

## Findings

| ID | Severity | Location (post-fix line numbers) | Finding | Disposition |
| --- | --- | --- | --- | --- |
| D4-01 | medium | `ui/OsNavigation.kt:303-310` | The «بیشتر» sheet is a full-window overlay outside the `Scaffold` and consumed no navigation-bar inset, so its last row sits under the system navigation bar on edge-to-edge devices | **fixed** |
| D4-02 | low (latent, medium blast radius) | `ui/LibraryScreen.kt:241-247`, `ui/aurora2/AuroraLibraryModel.kt:28,47,151` | The library empty-state button chose its action by substring-matching the Persian label (`emptyAction?.contains("پوشه")`) instead of a typed intent | **fixed** |
| D4-03 | medium (accessibility) | `ui/SettingsScreen.kt:652-690`, `:276-279` | Accent-colour picker: 40 dp colour circle with `.clickable`, no name, no role, no selection state — TalkBack announced an unlabelled clickable | **fixed** |
| D4-04 | low (accessibility + state) | `ui/SettingsScreen.kt:465-467`, `:714-723` | The «پیشرفته» disclosure row had no expanded/collapsed state in semantics, and its toggle was derived from the stored flag rather than the rendered state, so it could flip the stored value without changing the visible group | **fixed** |
| D4-05 | low | `ui/MediaIntelligenceScreen.kt:129-141`, `:188-211` | While the first transcript read was still running, the status pill claimed "no transcript stored" and a typed query was answered with "nothing found" | **fixed** |
| D4-06 | low (contrast) | `ui/components/Aurora2Components.kt:189-201` | Home hero progress used a white 22 % track even on the light hero gradient (Home passes no `media`), so the unseen part of the bar was invisible in light theme | **fixed** |
| D4-07 | medium (presentation convergence) | `ui/studio/AdvancedEnginesScreen.kt:104-114` | The «موتورهای پیشرفتهٔ OS 4.1» Studio page was the only page with a hand-rolled header: a raw `OutlinedButton("بازگشت")` in a `Row`, no `Os6PageHeader`, no page title | **fixed** |
| R-01 | risk, medium | `ui/OsAppShell.kt:175,211`, `ui/PlayerScreen.kt:338` | App-wide keyboard shortcuts are attached to non-focusable containers; no `FocusRequester`/`focusable()` exists anywhere in `app/src/main/java` | not fixed (risk) |
| R-02 | risk, medium | `feature/player/PlayerDpad.kt`, `ui/studio/*`, `ui/OsNavigation.kt` | D-pad/remote support is player-only; there is no TV focus graph outside the player | not fixed (risk) |
| R-03 | risk, medium | `ui/studio/StudioScreen.kt:143-148`, `studio/StudioStore.kt:89-97` | The Studio hub reads and parses every transcript file synchronously during composition | not fixed (risk) |
| R-04 | debt, low | `ui/OsAppShell.kt` destination switch, `ui/aurora2/AuroraNavigationModel.kt` | `OsMainDestination.FOLDERS` resolves to Library in the model but the content switch still renders `FoldersScreen` — an unreachable branch that reads as a second path | not fixed (debt) |
| R-05 | debt, low | `ui/LibraryScreen.kt` filter chips | Filter chips use `Role.Tab` without a tablist container | not fixed (debt) |
| R-06 | risk, low | `ui/SettingsScreen.kt` advanced group | While a settings search auto-expands «پیشرفته», the group cannot be collapsed (the model deliberately lets a matching search win) | not fixed (documented limitation) |

## Fixed defects — detail

### D4-01 — The «بیشتر» sheet content sat under the navigation bar

Severity: medium (the last sheet row is partly or fully under the system bar on Android 15+).

Evidence:

1. `app/build.gradle.kts` uses `targetSdk` from `gradle/libs.versions.toml` where
   `target-sdk = "36"`; the manifest theme is the platform
   `@android:style/Theme.Material.NoActionBar` (`app/src/main/AndroidManifest.xml:24`) and the
   app never calls `enableEdgeToEdge()`, `setDecorFitsSystemWindows(...)` or sets
   `windowOptOutEdgeToEdgeEnforcement`. Apps targeting SDK 35+ therefore draw edge-to-edge on
   Android 15+.
2. Every other full-bleed surface consumes its own insets: the player
   (`ui/PlayerScreen.kt:490,702`), the shared sheet (`ui/components/Aurora3Sheet.kt:111`) and
   every non-player screen (`ui/OsAppShell.kt:219,250` → `windowInsetsPadding(safeDrawing)`),
   and Material 3 `NavigationBar` applies its own navigation-bar insets.
3. `OsMoreSheet` was the single exception: it is rendered as a sibling of the `Scaffold` inside
   `BoxWithConstraints(modifier = shellKeyModifier.fillMaxSize())` (`ui/OsAppShell.kt:211`), so
   it is outside the `Scaffold` insets, and its column modifier was only
   `Modifier.fillMaxWidth().padding(14.dp)`.

User impact: on a gesture-navigation or 3-button device running Android 15+, the bottom of the
sheet (history / settings rows) is drawn over — and its touch target overlapped by — the system
navigation bar.

Fix: the sheet column consumes `navigationBarsPadding()` before its own padding, exactly like
`Aurora3Sheet` does, so the glass panel still extends behind the bar while the rows stay
reachable. Where insets are already consumed by the system (older Android versions) the padding
is zero, so the change is inert there.

### D4-02 — The empty-state button picked its action by matching Persian display text

Severity: low today, medium blast radius (silent behaviour change with no compile error).

Evidence: `ui/LibraryScreen.kt` decided between two real actions with

```kotlin
if (presentation.emptyAction?.contains("پوشه") == true) onChooseFolder() else onScanDevice()
```

The routing depended on the exact Persian wording produced by
`AuroraLibraryModel.presentation` (four `EmptyCopy` branches). Every branch happens to route
correctly today, but any copy edit ("انتخاب پوشهٔ دیگر" → "پوشهٔ دیگری بده") silently turns the
folder action into a device scan, and the fallback for an unexpected value is "scan", which
requests a permission instead of opening the picker.

Fix: `AuroraLibraryEmptyAction { NONE, SCAN_DEVICE, CHOOSE_FOLDER }` is now part of the pure
presentation model (`ui/aurora2/AuroraLibraryModel.kt:28,47,116-134,151,177`), and
`LibraryScreen` routes on that value with an exhaustive `when`. Copy and behaviour are now
decoupled, and a future branch cannot compile without declaring its action.

Test authored: `AuroraLibraryModelTest.empty state names its action with a typed kind instead of
its label` (asserts `NONE` while scanning, `SCAN_DEVICE` for the empty library and for the
missing-permission branch, `CHOOSE_FOLDER` for an empty selected folder). The test helper gained
`deviceAccessGranted` / `hasFolderSelected` parameters; existing call sites are unaffected.

### D4-03 — The accent-colour picker had no accessible name, role or state

Severity: medium (accessibility blocker for the appearance setting).

Evidence: `ui/SettingsScreen.kt` `AccentSwatch` drew a 40 dp `Box` filled with the accent, put
`.clickable(onClick = onClick)` on that `Box`, and placed only a `"✓"` glyph inside it when
selected. The visible accent name (`accent.label`) sat *outside* the clickable node. A screen
reader therefore announced an unlabelled clickable ("✓" at best), with no
selected/not-selected state and no radio semantics, next to a separate static label that was not
part of the control. The hit target was also below the 48 dp floor.

Fix: the whole swatch cell is the control —
`selectable(selected, role = Role.RadioButton)` + `semantics(mergeDescendants = true)
{ contentDescription = "رنگ تأکیدی <label>" }` + `defaultMinSize(minWidth = 48.dp)`, and the
surrounding row is a `Modifier.selectableGroup()`. TalkBack now reads a named radio option with
its real selection state, and the touch target meets the documented floor
(`OsLayoutMetrics.MIN_TOUCH_TARGET_DP`).

### D4-04 — The «پیشرفته» disclosure had no state in semantics and could desync

Severity: low (accessibility state missing; one-tap-no-effect case).

Evidence:

1. `ExpandableHeader` applied `.clickable(onClick = onToggle)` and showed a chevron
   `IconButton`; the row carried no `stateDescription`, so the only expanded/collapsed signal was
   the glyph.
2. The call site used `onToggle = { advancedExpanded = !advancedExpanded }` while the rendered
   state is `disclosure.advancedExpanded`, which
   `ui/aurora2/AuroraSettingsModel.disclosure(...)` also sets to `true` when the settings search
   matches advanced content. A tap while the search had auto-expanded the group flipped the
   stored flag while the group stayed open; after clearing the search, the group then appeared
   collapsed although the user's last action was "expand".

Fix: the toggle is derived from the effective state
(`advancedExpanded = !disclosure.advancedExpanded`) so the stored flag can no longer diverge from
what is on screen, and the header row now reports
`stateDescription = "بازشده" / "بسته"` together with `Role.Button` (non-merging, following the
existing `OsSelectionCheck` pattern, so the inner chevron keeps its own target).

Residual (R-06): while a search auto-expands the group, a tap still cannot collapse it — that is
the model's documented rule ("a matching search auto-expands it"), and the pure model is
unit-tested for it. A tri-state override (`Boolean?`: auto / expanded / collapsed) is the
correct long-term fix; it was not taken here because it would change a tested model contract
inside an audit pass.

### D4-05 — Media intelligence stated "no transcript" while the first read was running

Severity: low (misleading state; the user is told something false about their own data).

Evidence: `ui/MediaIntelligenceScreen.kt` already guards the no-query path with an explicit
comment — "Never claim 'no transcripts' while the first disk read is still running" — and shows a
reading notice in that case. Two other paths ignored `loadingTranscripts`:

1. the coverage pill rendered `"هنوز متنی ذخیره نشده؛ فقط نامها جستوجو میشوند"` whenever
   `result.canSearchDialogue` was false, including during the first read;
2. a query typed during that read fell into the `result.isEmpty` branch and was answered with
   `"چیزی پیدا نشد"` plus advice to create a transcript.

Fix: both paths now consult `loadingTranscripts` and state the real condition
(`"در حال خواندن متنهای ذخیرهشده…"` pill, "در حال خواندن متنها" notice). Empty, loading and
"nothing matched" stay visually and textually distinct, as the design system requires.

### D4-06 — The Home hero progress track was invisible in light theme

Severity: low (contrast / affordance).

Evidence: `AuroraHeroCard` picks its text colours with
`if (media != null || OsPalette.isDark) textOnMedia else textPrimary`, but the progress line used
a hard-coded `Color.White.copy(alpha = 0.22f)` track. `ui/HomeScreen.kt:219` calls
`AuroraHeroCard` **without** `media`, so in light theme the hero background is the light
`auroraHeroBrush()` (`designsystem/AuroraSurfaces.kt:99-110`: `accentContainer → surface →
surfaceRaised`) and a 22 % white track is effectively invisible; only the filled part of the bar
was visible, so the resume progress bar looked like a floating fragment.

Fix: the track now follows the same light/dark decision as the hero text
(`OsPalette.surfaceSunken` on a light hero, 22 % white over media or in dark theme).

### D4-07 — «موتورهای پیشرفتهٔ OS 4.1» was the only Studio page without the shared header

Severity: medium (Phase 7 convergence claim; user-visible inconsistency on a management page).

Evidence: `docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md` states that `Os6PageHeader` is the
single header body and that the earlier header wrappers were deleted. A grep across
`ui/studio/*Screen.kt` shows every page calls `Os6PageHeader` **except**
`AdvancedEnginesScreen.kt`, which opened with

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
    OutlinedButton(onClick = onBack) { Text("بازگشت", color = OsPalette.textPrimary) }
    OsStatusPill("موتورهای پیشرفتهٔ OS 4.1")
}
```

Consequences: no page title, no brand/eyebrow header, a text-button "back" in place of the shared
48 dp back affordance (`OsIconography.back` + `OsA11y.label(OsActionId.BACK)`), and a page whose
chrome differs from the twelve sibling pages it sits next to in the same hub.

Fix: the page now opens with
`Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, title = "موتورهای پیشرفتهٔ OS 4.1",
subtitle = …, onBack = onBack)`; the existing status pill stays below it. The page is reachable
from the Studio hub (`StudioScreen.kt:418`) and its `BackHandler`
(`StudioScreen.kt:173`) is unchanged.

Verified claims (no defect found): `AlertDialog(` has exactly one call site
(`components/Aurora3Dialog.kt:121`); `PlayerScreen`, `AudioPlayerScreen` and
`PlaybackOverlayActions` contain no raw `Color(...)` literals; `Aurora3Sheet` has one call site
inside the player, where a `BackHandler` already closes the sheet; every Studio page and every
non-root screen has a back affordance.

## Risks and design debt — not fixed

### R-01 — Keyboard shortcuts are attached to non-focusable containers (medium)

`ui/OsAppShell.kt:175` builds `modifier.onKeyEvent { … }`, and `:211` mounts it on
`BoxWithConstraints(modifier = shellKeyModifier.fillMaxSize())`; `ui/PlayerScreen.kt:338` does the
same with `modifier.onPreviewKeyEvent { … }` on the player root `Box`. Neither is `focusable()`,
and a grep for `focusRequester|FocusRequester|\.focusable\(|focusTarget|onFocusChanged` across
`app/src/main/java` returns only `designsystem/OsAccessibility.kt:130` (the visual focus ring).
Compose dispatches key events along the focus chain, so these handlers only run when some
descendant already holds focus. With nothing focused — first launch, or any screen without a
focused control — Space/F/Esc and `/` are unlikely to reach the handlers at all, which means the
Phase 7 statement "the shell listens in the bubble phase" (a *dispatch-phase* detail) describes
the wrong half of the requirement.

Not fixed: making this true needs a focus graph decision (root `focusable()` + explicit
`requestFocus()`, or a `FocusManager`-based entry point) that changes focus behaviour on touch,
keyboard and TV; it cannot be validated in this environment, and the repository already records
"there is no app-wide focus graph" as open. Recommended next step (needs device QA): make the
shell root focusable and request focus when no editable field is focused, then re-check that a
text field still wins `Space`/`/`.

### R-02 — D-pad/remote support is player-only (medium)

`feature/player/PlayerDpad.kt` is consumed only by `ui/PlayerScreen.kt:354`. No Studio page, no
sheet, no dialog and no rail declares a focus order, and there is no `tv-material`/leanback
dependency (correctly, per the repo rules). On a TV/remote the navigation surfaces therefore rely
on Compose's default focus search, which is untested. This matches the Phase 7 report's own open
item; it stays open.

### R-03 — The Studio hub parses every transcript on the main thread (medium)

`ui/studio/StudioScreen.kt:143-148` calls `store.metadata()`, `store.transcripts()`,
`store.watchEvents()`, `modelStore.installed()`, `store.userCollections()` and `store.settings()`
inside `remember(dataVersion) { … }`, i.e. during composition on the main thread.
`StudioStore.transcripts()` (`studio/StudioStore.kt:89-97`) lists the transcript directory and
parses up to 5 000 JSON files (25 MiB serialized cap on backup), and `dataVersion++` re-runs the
whole block after every transcript/metadata write. Entering Studio after a subtitle job can
therefore jank or stall.

Not fixed: the minimal safe fix is not a `LaunchedEffect` swap, because an empty map during the
first read would make "no transcript" and "still reading" look identical for every Studio
sub-page — exactly the state confusion D4-05 is about. A correct fix adds an explicit loading
state to the hub and passes it to the pages; that is a design change, not an audit repair.

### R-04 — `FOLDERS` is a live-looking route that only redirects (low)

`AuroraNavigationModel.effectiveDestination` maps `OsMainDestination.FOLDERS` to `LIBRARY`, but
the content switch in `OsAppShell` still contains a `FOLDERS -> FoldersScreen(...)` branch that no
state can reach. It is unreachable code that suggests a second, unsupported path.

### R-05 — Filter chips use `Role.Tab` without a tablist (low)

`LibraryScreen` chips announce themselves as tabs but are not inside a tablist, so a screen reader
cannot report "1 of 5". `Role.RadioButton` + `selectableGroup()` (as now used for the accent
picker) would be the truthful semantics.

### R-06 — «پیشرفته» cannot be collapsed while a search auto-expands it (low)

See D4-04 residual.

## Phase 7 claim verification (AURORA 3.0)

| Claim | Verified | Evidence |
| --- | --- | --- |
| `Os6PageHeader` is the only header; wrappers deleted | **not fully true before this audit** → fixed (D4-07) | grep over `ui/studio/*Screen.kt` and `ui/*Screen.kt`; only `AdvancedEnginesScreen` bypassed it |
| Zero raw `AlertDialog` call sites | true | single call site in `components/Aurora3Dialog.kt:121` |
| One dialog / menu / sheet body | true | `Aurora3Sheet(` has one call site (player); dialogs go through `Aurora3Dialog` |
| No raw colour literals in player chrome | true | grep over `PlayerScreen`, `AudioPlayerScreen`, `PlaybackOverlayActions` returned nothing |
| Shell keyboard shortcuts, bubble phase, `/` from a clean surface | **partial** (R-01) | handler mounted on a non-focusable container; no `FocusRequester` in the tree |
| D-pad policy is the only TV/remote policy | true, and player-only (R-02) | `PlayerDpadPolicy` consumed at `PlayerScreen.kt:354` only |
| Empty / loading / error are distinguishable | true after D4-05 | `OsInlineState`/`AuroraNotice`/`OsLoadingCard`; the media-intelligence gap is closed |
| RTL: Persian strings, `OsBidiText` for technical runs | true, no defect found | `Os6PageHeader`, `AuroraHeroCard`, `OsMediaGridCard` all clip with `TextOverflow.Ellipsis`; `OsBidiText.clock` used in Home/library/studio |
| Responsive: shared breakpoint, rail above `OsLayoutMetrics` | true, no defect found | `AuroraNavigationModel` rail breakpoint consumed by the shell; `LibraryScreen` delegates columns to `AuroraLibraryModel.columns` |

## Tests authored (NOT executed)

| Test | Purpose |
| --- | --- |
| `app/src/test/java/com/path/player/ui/aurora2/AuroraLibraryModelTest.kt` — `empty state names its action with a typed kind instead of its label` | Pins the `AuroraLibraryEmptyAction` mapping for all four presentation branches so a copy change can never move the action again |

No test can cover D4-01 (insets), D4-03/D4-04 (semantics) or D4-07 (header composition) on the
JVM; those need instrumentation or device inspection. D4-05 and D4-06 are Compose-state/colour
decisions and were deliberately not turned into model tests to avoid inventing a parallel model.

## Explicit verification limitations

- **No build, compile, lint, test, instrumentation, emulator or device run was performed** for
  this change set, as required by the current task rules. The edits were reviewed by reading the
  resulting files.
- D4-01 (inset overlap), D4-03/D4-04 (TalkBack output), D4-06 (contrast) and D4-07 (visual
  convergence) are **code-confirmed, device-unconfirmed**.
- R-01 and R-02 could not be tested at all — they need a hardware keyboard / TV remote.
- Nothing here is evidence of zero defects, runtime correctness or release readiness, and this
  report does not advance the OS 6.0 verification gate.

## Changed files

Production:

- `app/src/main/java/com/path/player/ui/OsNavigation.kt` (D4-01)
- `app/src/main/java/com/path/player/ui/aurora2/AuroraLibraryModel.kt` (D4-02)
- `app/src/main/java/com/path/player/ui/LibraryScreen.kt` (D4-02)
- `app/src/main/java/com/path/player/ui/SettingsScreen.kt` (D4-03, D4-04)
- `app/src/main/java/com/path/player/ui/MediaIntelligenceScreen.kt` (D4-05)
- `app/src/main/java/com/path/player/ui/components/Aurora2Components.kt` (D4-06)
- `app/src/main/java/com/path/player/ui/studio/AdvancedEnginesScreen.kt` (D4-07)

Tests (authored, not run):

- `app/src/test/java/com/path/player/ui/aurora2/AuroraLibraryModelTest.kt`

Documentation:

- `docs/OS6.0-DOMAIN4-UI-AURORA-NAV-A11Y-AUDIT-2026-12-25.md` (this report)
- `AGENTS.md` (Domain 4 summary block)

No version, package, schema, permission, dependency, manifest, signing or release-setting change.
