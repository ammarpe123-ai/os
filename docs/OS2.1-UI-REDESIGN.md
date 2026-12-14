# OS 2.1 — UI/UX Redesign: Design, Implementation and Acceptance Record

**Branch:** `openhands/os-2.1-ui-redesign-20261214`
**Base:** `openhands/os-2.0-intelligent-media-platform-20261214` @ `6ee143c`
**App version:** `2.1.0 (3)` — deliberate bump from `2.0.0 (2)`; package `com.path.player`, `minSdk 26` unchanged.

This document is both the plan and the execution record. Every row in the acceptance matrix
states what shipped and how it was verified. Items that could not be verified in this
headless environment are called out in §7 instead of being marked as done.

## 1. Why OS 2.1 exists

OS 1.0/2.0 functionality is rated 9/10 by the user, but the interface was dark-only, with
ad-hoc card styling, six bottom-navigation items squeezed onto a phone, no persisted
appearance preferences, and a mostly static player chrome. OS 2.1 is a presentation-layer
redesign: it does not add media capabilities and does not touch `com.path.player`,
`minSdk 26`, storage layout, backup schema, ASR/translation, extraction, or the playback
engine.

**Research basis:** publicly observable interaction patterns of MX Player — folder-first
library, thumbnail density, multi-select, gesture player, track/subtitle shortcuts. No
proprietary assets, source, branding, colors or pixel copies are used. All visual decisions
below are original.

## 2. Design direction

**Identity: "quiet cinema".** Deep, slightly warm neutral surfaces; one accent for primary
intent; mint/amber/rose reserved for state. Large display type for library moments, small
caps labels for structure. Artwork leads; chrome recedes.

### 2.1 Token system

| Group | Tokens | Notes |
|---|---|---|
| Surface ladder | `background`, `backgroundGlow`, `surface`, `surfaceRaised`, `surfaceElevated`, `card` | 5 steps, dark and light variants |
| Content | `textPrimary`, `textSecondary`, `textMuted`, `border`, `divider`, `scrim` | WCAG-checked per mode (§7.2) |
| Accent | `accent`, `accentPressed`, `accentContainer`, `onAccent` | 4 selectable accents |
| State | `success`, `warning`, `error`, `onError` | never decorative |
| Shape | 10 / 16 / 24 dp + pill via `OsShapes` | replaced ad-hoc 18/20/26 dp radii |
| Spacing | 4/8/12/16/20/24/32 rhythm through `OsDimens` + density multiplier | compact 0.85, comfortable 1.0, spacious 1.2 |
| Elevation | flat / raised / overlay expressed by surface + 1 dp hairline | no heavy shadows |
| Type | display 30/black, headline 24/bold, title 18/17/15, body 15/13/12, label 12/11/10 | no negative tracking in RTL |
| Motion | 120 ms state, 220 ms enter, 320 ms shared-axis; 0 ms when reduced | `LocalOsMotion` |
| Icon | outlined 20/24 dp; text label for ambiguous actions | Material icons already present |

`OsPalette` is a `@Composable` façade over `LocalOsColors`. Every screen — including the
whole Studio suite — therefore adopts light/dark and accent changes without a palette copy.

### 2.2 Persisted appearance model

`OsAppearance` = `themeMode` (system/light/dark), `accent` (violet/ocean/ember/mint),
`density` (compact/comfortable/spacious), `libraryView` (grid/list), `reducedMotion`,
`showHiddenFolders`.

- Stored in `os_appearance` SharedPreferences through a pure `OsPreferenceStore` port, so
  parsing and fallback logic are JVM-testable (`SharedPreferencesOsPreferenceStore` is the
  Android adapter).
- Invalid or missing values fall back to defaults; OS 2.0 preferences are untouched.
- System animator scale `0` forces reduced motion even when the toggle is off.
- No decorative switch ships: each preference changes real layout, color, or motion.

### 2.3 Reusable components (`ui/components/OsComponents.kt`)

`OsTopBar`, `OsSectionHeader`, `OsSectionCard`, `OsSettingRow`, `OsSegmentedControl`,
`OsFilterChip`, `OsStatusPill`, `OsStatTile`, `OsSelectionBar`, `OsMediaGridCard`,
`OsMediaListRow`, `OsThumbnail` (real `MediaPreview` thumbnails), `OsProgressBar`,
`OsEmptyState`, `OsErrorCard`, `OsLoadingCard`, `OsConfirmDialog`, `OsMessageCard`.

Pure browse logic is extracted for tests: `ui/LibraryBrowseModel.kt` (search/filter/sort/
selection) and `ui/FolderBrowseModel.kt` (real-path grouping, hidden folders, sorting).

## 3. Navigation

- Phones: four primary tabs (Home, Library, Folders, Studio) + **More** sheet with
  Playlists, History and Settings. Four labels fit 360 dp without ellipsis.
- ≥ 600 dp: navigation rail with all destinations; content uses the remaining width.
- Back handling: More sheet closes first; folder detail returns to the folder list.
- `OsNavigationModel` is pure and unit-tested (every destination reachable exactly once).

## 4. Screen acceptance matrix

Status legend: **Done** = implemented and build/test verified; **Done (static)** = implemented
and statically verified, device visual QA still pending (§7).

| Area | What shipped | Acceptance | Status |
|---|---|---|---|
| Design system | tokens, typography, shapes, motion, bidi helpers, appearance store, shared components | one visual language; persisted choices | **Done** |
| Navigation | 4 tabs + More sheet, rail ≥ 600 dp, Back behavior | every destination reachable, correct selected state | **Done** |
| Home | brand header, library search entry, hero (playing / continue / onboarding), quick actions, stat tiles, continue-watching carousel, smart-collection explorer using real `SmartCollections`, recently added, folders preview, favorites, playlists | every card opens real content; empty/loading/error states; one-hand reach | **Done (static)** |
| Library | search, filter (all/movies/series/favorites), sort (newest/name/size + direction), grid/list, persisted view mode, multi-select bulk favorite + add-to-playlist, stable keys, paging | no fake controls; reversible selection; adaptive columns | **Done** |
| Folders | media-access status, SAF root card, folders derived from real `relativePath`, folder detail, sort, hidden-folder toggle, grid/list, bulk selection | grouping uses real data only; empty/error states | **Done** |
| Media cards | real thumbnails, title/metadata hierarchy, progress, favorite, selection overlay, episode badge | stable identity; 48 dp targets | **Done** |
| Player | refined windowed chrome, scrollable tool chips, transport, queue controls, speed, tracks, subtitle picker + appearance + timing, audio studio, preflight/details, fullscreen overlay, PiP | all OS 2.0 playback behavior preserved | **Done (static)** |
| Settings | Appearance studio (theme, accent, density, library view, reduced motion, hidden folders), player defaults (speed, resize, orientation), subtitle appearance, library/storage, history, online tools, diagnostics, about | changes apply instantly and persist | **Done** |
| Playlists | shared header/cards, bulk-safe dialogs, reorder/rename/delete preserved | existing actions unchanged | **Done** |
| History | grouped (today/yesterday/earlier), thumbnails, resume/remove/clear, missing-file warning | no dead actions | **Done** |
| Studio hub + 10 sub-pages | shared `StudioCard`/`StudioSubHeader`, themed surfaces, light/dark safe | every page still reachable | **Done (static)** |
| Dialogs | themed Material 3 dialogs; destructive actions use `error` role | confirmations describe affected data | **Done** |
| Accessibility | 48 dp targets, content descriptions on icon-only controls, text labels for ambiguous actions, scalable text, no color-only state | TalkBack-auditable tree | **Done (static)** |
| RTL | Persian strings preserved; `OsBidiText` isolates clocks/technical values; direction-neutral rows | no mirrored progress or clipped labels | **Done (static)** |

## 5. What intentionally did not change

- No dependency upgrades; Compose BOM `2025.10.01`, Material 3 stable, media3 `1.11.1`.
- No alpha/experimental APIs; custom overlay sheet instead of unstable `ModalBottomSheet`.
- No cloud, paid service, fake AI, placeholder control, or invented capability.
- Vosk/ASR, subtitle engines, extraction, playback engine, persistence formats and backup
  schema are untouched.
- Hidden-folder filtering only hides what the existing provider data exposes; it does not
  bypass Android storage restrictions.

## 6. Verification commands

Run from the repository root with JDK 17 and the Android SDK installed:

```bash
./gradlew --no-daemon clean test testDebugUnitTest \
  :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

CI (`.github/workflows/android-ci.yml`) runs the same JVM tests, lint, AndroidTest
compilation and both APK builds, then uploads `os-player-2.1.0-apks`.

## 7. Evidence and limitations

### 7.1 Results

See `docs/OS2.1-VERIFICATION.md` for the exact command output, test counts, lint warnings,
APK names, sizes, SHA-256 and CI run URLs from the final run.

### 7.2 Contrast (computed from the shipped palette)

| Pair | Ratio |
|---|---|
| dark primary text / background | 17.52:1 |
| dark secondary text / background | 8.62:1 |
| dark muted text / background | 5.36:1 |
| dark accent / background | 9.15:1 |
| light primary text / background | 17.13:1 |
| light secondary text / background | 7.94:1 |
| light muted text / background | 4.89:1 |
| light accent / background | 5.21:1 |
| light on-accent / accent | 5.64:1 |
| dark accent / accent container | 6.37:1 |
| light accent / accent container | 4.50:1 |

All pass WCAG AA for normal text (≥ 4.5:1).

### 7.3 Not verifiable here

- **No emulator or device**: `/dev/kvm` is absent, so screenshots, TalkBack traversal,
  gesture feel, real thumbnail decoding, and rotation/PiP behavior were **not** executed.
  No screenshots are included because none were captured; nothing is fabricated.
- Visual QA still required on a device: light/dark/accent combinations, font scale 200%,
  Persian RTL, long titles, empty library, large folder, player in portrait/landscape,
  PiP, and subtitle rendering.
- Release APK is **unsigned** (no release keystore in the repository); CI uploads it as
  `app-release-unsigned.apk`. Debug APK is signed with the standard debug key.

## 8. Rollback

The branch is isolated. Reverting to OS 2.0 is a branch switch; no data migration was
introduced, and OS 2.1 only adds a new `os_appearance` preference file.
