# AURORA UI 2.0 — Refined Spatial Design

Date: 2026-12-18
Branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
Base commit: `5cc87780746ae34e60245ff3977121460e3df2e0`
App identity: `com.path.player`, version `4.1.0` (code 9), `minSdk 26`

## Intent

AURORA UI 2.0 is a presentation pass over the existing OS 4.1 product. It does not add a
new media engine, model, permission, or storage schema. The goal is a calmer cinematic
surface with icy-blue and soft-violet accents, clearer hierarchy, honest empty states, and
first-class Persian RTL behaviour. Every control that existed before still exists and still
calls the same real callback.

## Design system additions

- `OsColors` gained `auroraIce` and `auroraViolet` for both light and dark palettes.
  Existing `accent`, `accentSecondary`, surfaces and text tokens are unchanged.
- `AuroraSurfaces.kt` gained `auroraIceVioletBrush()`, `auroraHeroBrush()`,
  `auroraMediaScrimBrush()` and a third ambient glow plus a vignette in the app background.
  The background remains static; there is no per-frame animation.
- `ui/components/Aurora2Components.kt` adds the shared AURORA vocabulary:
  `AuroraPageHeader`, `AuroraStatStrip`, `AuroraHeroCard`, `AuroraProgressLine`,
  `AuroraActionTile`, `AuroraCollectionCard`, `AuroraNotice`, `AuroraCountBadge`,
  `AuroraEmptyState` and `AuroraSectionHeading`.
- Existing `OsFilterChip` and `OsProgressBar` now use the icy-to-violet material and a
  quieter track. `OsSpatialSurface` keeps its existing depth model.

## Pure models (unit-tested)

`com.path.player.ui.aurora2` contains only deterministic state derivation:

- `AuroraHomeModel`: hero selection (`NOW_PLAYING` > `RESUME` > `EMPTY`), real stat
  values with Persian digits, section presence, and smart collections derived from real
  media (resume, recent, series, unseen). Collections never invent URIs.
- `AuroraLibraryModel`: responsive column count, filter chips with real counts,
  movie/episode counts, result summary, selection summary, and truthful empty states for
  permission, scanning, folder, and no-result cases.
- `AuroraPlayerChromeModel`: overlay visibility (locked, sheet-open, fullscreen), real
  tool availability and hints, transport/queue summary, PiP gating.
- `AuroraSettingsModel`: normalized Persian search across settings sections.
- `AuroraNavigationModel`: bottom bar vs rail breakpoint, primary tabs, overflow rows and
  the optional history row.

## Screen changes

### Home
- Page header with real library subtitle, search and settings actions.
- Real stat strip: videos, folders, favorites, playlists.
- Scanning notice, recovery/error notice, and the existing onboarding card.
- Cinematic hero: active playback wins, otherwise the latest resumable item, otherwise an
  actionable empty hero. A real thumbnail is used when one exists.
- Quick actions: scan, choose folder, Studio, history. The scan tile is disabled while a
  scan is running.
- Continue watching, smart collections, recently added, folders, favorites, playlists and
  a footer. Each section appears only when its data exists.
- Empty library, scanning, error and no-data states are explicit and actionable.

### Library and folders
- `LibraryHubScreen` owns one page header and a segmented control for folders/all videos.
- `LibraryScreen` keeps search, filter chips with counts, sort and direction, grid/list
  layout, multi-selection, bulk favorite/playlist actions, duplicate summary, and the
  folder-first empty state.
- `FoldersScreen` keeps real relative-path/volume semantics. Folder detail uses the shared
  header with back, count, size, location, selection and view controls.

### Player
- One authoritative overlay model now drives the top bar, transport, timeline, info card
  and tools chevron. Locked controls hide everything; an open sheet keeps only the tools
  entry.
- Tools sheet reports real availability: audio tracks, subtitles, smart timeline,
  queue length, audio studio and technical details. Unavailable tools are visibly
  disabled with a reason instead of failing silently.
- Playback, PiP, orientation, lifecycle, gestures, subtitle generation and track
  selection callbacks are unchanged.

### Studio and secondary screens
- Studio hub and every Studio sub-page use `AuroraPageHeader`; all existing management
  destinations remain reachable.
- Playlists and History use the same header and keep their existing actions.
- Advanced engines, capability matrix, vault, app lock, export, learning and quality
  screens keep their existing truthful copy; no unavailable capability is presented as
  working.

### Settings and navigation
- Settings has a Persian search field and section filtering for experience, appearance,
  subtitle appearance, playback, library, online services, diagnostics, security and
  about. Every existing setting remains in its original section.
- Navigation switches between bottom bar and rail at the shared breakpoint. The rail has
  a brand mark. The “more” sheet lists destinations from the shared model and includes
  history only when history exists.

## Accessibility and RTL

- Persian copy stays inline and RTL; technical values continue to use `OsBidiText`.
- Touch targets use `OsLayoutMetrics.MIN_TOUCH_TARGET_DP` (48 dp) for interactive rows,
  pills, tiles and icon actions.
- Icon-only actions carry Persian content descriptions.
- Disabled player tools expose a disabled semantics state and a reason.
- Text uses `maxLines` plus ellipsis where space is bounded; long titles do not push
  controls off-screen.
- No new main-thread IO was added. Models are pure and cheap; `remember` keys bound
  recomputation to real inputs.

## Verification

Commands run from `/workspace/project/os` with JDK 17 and Android SDK 35:

```bash
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

Results (2026-12-18):

- `:app:testDebugUnitTest`: **1047 tests, 0 failures, 0 errors, 0 skipped**.
- `:app:lintDebug`: **BUILD SUCCESSFUL**, 0 errors, 86 warnings, 15 hints. No new
  warning was reported in the AURORA 2.0 files; the only touched-file hint is the
  pre-existing `AutoboxingStateCreation` hint in `PlayerScreen.kt`.
- `:app:assembleDebug`: **BUILD SUCCESSFUL**.
- `:app:assembleDebugAndroidTest`: **BUILD SUCCESSFUL** (device tests compiled, not run).

Device/emulator QA is **not run**: the environment has no `/dev/kvm` and no emulator.
Vault playback, app lock, PiP, gestures, TV D-pad focus and real large-screen layout
remain device QA items.

## Debug APK

- Path: `app/build/outputs/apk/debug/app-debug.apk`
- Delivery copy: `artifacts/os-player-4.1.0-aurora2-debug.apk`
- Package: `com.path.player`; version `4.1.0` (code 9); minSdk 26; target/compile 36
- ABIs: `arm64-v8a`, `armeabi-v7a`
- Signature: debug (`CN=Android Debug`), signer SHA-256
  `ec9a16b3523f9738b09b76939af703d36bd1f1a930c33acff05fe88d9e8042b7`
- APK SHA-256: `b348a779f652d282a201e1ae5940ccd96d65521bb144e46c9042733a3ad2d23b`
- Size: `179804253` bytes (171.5 MiB)
- Metadata: `artifacts/apk-metadata.txt`
- Download (while the sandbox HTTP server is running):
  `https://work-1-tjztbqlvnfvzhghv.prod-runtime.all-hands.dev/os-player-4.1.0-aurora2-debug.apk`

## Limitations

- No generative AI or unsupported capability was added. Smart collections and stats are
  deterministic derivations of local library data.
- Hero thumbnail loading uses the existing thumbnail pipeline; a missing thumbnail falls
  back to the accent hero surface.
- The redesign changes presentation only. Persistence schemas, playback engine, media
  formats, package id, backup schema and user data are untouched.
