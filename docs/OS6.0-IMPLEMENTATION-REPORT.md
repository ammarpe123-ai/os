# OS 6.0 — Implementation Report (Phase 0)

Date: 2026-12-23
Branch: `development/os-6.0-media-intelligence-20261223`
Base SHA: `cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c`

## What this is

The first complete OS 6.0 slice: the PRISM visual identity and a real library-wide media intelligence
search. It is a working increment, not a mock and not only documentation. Playback, library, subtitle
and translation logic are untouched except for the new search entry points and the jump-to-cue action.

## Implemented behaviour

1. **PRISM identity.** Vector brand mark, shared Persian eyebrows, prism hairline and static accent
   sweep. No bitmap assets, no new animation.
2. **Home.** Header now uses the PRISM mark and Persian copy. A single command bar opens intelligence
   search; the header search icon does the same instead of jumping to the library.
3. **Library hub.** PRISM header with search and open-file actions.
4. **Settings.** PRISM header, and the About card shows the installed version separately from the OS
   generation identity.
5. **Intelligence search.** New screen that searches:
   - normalized library titles (Arabic/Persian letter folding, ZWNJ removal, digit folding),
   - stored transcript dialogue across the whole library.
   It reports how many videos actually have transcripts, shows cue time and media title for each
   dialogue hit, excludes vault media entirely, and marks transcripts whose media no longer exists as
   visible but unplayable.
6. **Jump to line.** Tapping a dialogue hit opens the video at the real cue time through the existing
   `startPlayback(resumeAtMs)` path.
7. **Honesty.** The screen states that search is lexical and does not understand synonyms. The
   capability catalog records `assistant.library.intelligence` as `IMPLEMENTED` with its limits, and
   the machine-readable snapshot is regenerated.
8. **Coherent secondary headers.** History, playlists and Studio no longer show English eyebrows.

## Changed files

New:
- `app/src/main/java/com/path/player/designsystem/OsIdentity.kt`
- `app/src/main/java/com/path/player/ui/os6/MediaIntelligence.kt`
- `app/src/main/java/com/path/player/ui/MediaIntelligenceScreen.kt`
- `app/src/main/java/com/path/player/ui/components/Os6Components.kt`
- `app/src/test/java/com/path/player/ui/os6/MediaIntelligenceTest.kt`
- `app/src/test/java/com/path/player/designsystem/OsIdentityTest.kt`
- `docs/OS6.0-PRODUCT-AND-DESIGN-SPEC.md`
- `docs/OS6.0-BASELINE-AUDIT.md`
- `docs/OS6.0-IMPLEMENTATION-ROADMAP.md`
- `docs/OS6.0-VERIFICATION.md`
- `docs/OS6.0-IMPLEMENTATION-REPORT.md`

Modified:
- `MainActivity.kt` — intelligence state, transcript load on open, back handling, jump-to-cue.
- `ui/OsAppShell.kt` — intelligence branch, callbacks, chrome suppression.
- `ui/HomeScreen.kt`, `ui/LibraryHubScreen.kt`, `ui/SettingsScreen.kt` — PRISM headers/actions.
- `ui/HistoryScreen.kt`, `ui/PlaylistsScreen.kt`, `ui/studio/StudioScreen.kt` — Persian eyebrows.
- `os4/OsFeatureCatalog.kt` — truthful capability entry.
- `app/src/test/resources/os4-capability-matrix.json` — regenerated snapshot.

## Verification

- `:app:compileDebugKotlin` — success.
- `:app:testDebugUnitTest` — 187 classes, **1334 tests, 0 failures**.
- `:app:lintDebug` — **0 errors**, 94 warnings, 14 hints; none in changed files.
- `:app:compileDebugAndroidTestKotlin` — success.
- `:app:assembleDebug` — success; APK
  `app/build/outputs/apk/debug/app-debug.apk`, SHA-256
  `7bb18efa6c278a1c670f556e2a232c46898c9bcb2624d93bf3361ddb49bf41d2`.

## Phase 1 update (2026-12-23)

- Added `feature/player/AudioSurfaceModel.kt`, `engine/playback/AudioRouteMonitor.kt` and
  `ui/AudioPlayerScreen.kt`; extended `PlaybackUiState`, `PlayerScreen`, `OsAppShell`, `MainActivity`.
- Player overlay now carries the Persian PRISM eyebrow and fact-only status pills; the info card
  leads with the mark, and audio-only media gets a stage with the large mark plus a real audio sheet
  (route/focus/app volume/effect availability).
- No route selector: Android exposes no supported in-app media-route selection. No new dependency,
  schema or version change.
- Also fixed Phase 0 URI-normalization defects in intelligence search/screen.
- Verification: 188 classes, **1353 tests, 0 failures**; lint **0 errors**; Android-test compile and
  debug assemble pass; APK SHA-256
  `97883043f57849cfe0f7bb6baa0dff2784dff0bfd69a1a7f4305365882ca911e`.
- Device QA for the audio stage/route/focus/volume and audio-only PiP is still pending.

## Not done / risks

- No emulator or device; `/dev/kvm` is absent. All UI claims are compile/logic verified only.
- Search is a linear scan per keystroke; fine for current libraries, indexed in Phase 2.
- Transcripts are loaded when the screen opens; newly created transcripts appear on the next open.
- Vault, app lock, PiP, HDR, sync and diarization remain device-unverified.
- Installed version still reports 4.1.0 by design. OS 6.0 is the program/design generation until a
  separate release step.

## Exact next steps

1. Phase 2: precomputed intelligence index; series/episode grouping; migration tests.
2. Phase 3: unified subtitle workspace with provider context windows and repair undo.
3. Phase 5: schedule device QA for vault, app lock and playback gating.
4. Schedule Phase 1 device QA: audio-only stage gestures, rotation, route plug/unplug, focus loss,
   app volume and audio-only PiP exclusion.
