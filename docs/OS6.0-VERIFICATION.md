# OS 6.0 — Verification Record

Date: 2026-12-23
Branch: `development/os-6.0-media-intelligence-20261223`
Base: `cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c` (OS 5.2)

## Environment

| Item | Value |
| --- | --- |
| OS | Linux container |
| JDK runtime | 21 (`/usr/lib/jvm/java-21-openjdk-amd64`) |
| Gradle Java toolchain | 17 (`/workspace/tools/jdk17`, passed via `-Porg.gradle.java.installations.paths`) |
| Android SDK | `/workspace/tools/android-sdk` (platform android-36, build-tools 36.0.0; 35.0.0 also installed) |
| Gradle user home | `/workspace/tools/gradle-home` |
| Emulator / KVM | **absent** — `/dev/kvm` does not exist; `adb`/`emulator` not installed |

All commands below were run from `/workspace/project/os` with:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
export PATH=$JAVA_HOME/bin:$PATH
```

The JDK is pinned to 17 because a pure JDK 21 toolchain fails `:core:common:compileJava` in this
project.

## Baseline (before changes)

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:testDebugUnitTest
→ 185 classes, 1323 tests, 0 failures, 0 errors, 0 skipped
```

## After the implementation

### 1. Compilation

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:compileDebugKotlin
→ BUILD SUCCESSFUL
```

Two pre-existing warnings remain in `MainActivity.kt` (deprecated `unappliedRotationDegrees`,
`UnstableApi` without `@RequiresOptIn`); neither is introduced by this increment.

### 2. Unit tests

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:testDebugUnitTest
→ BUILD SUCCESSFUL
→ 187 classes, 1334 tests, 0 failures, 0 errors, 0 skipped
```

Delta: +2 classes, +11 tests.

New tests:
- `com.path.player.ui.os6.MediaIntelligenceTest` — 9 tests at Phase 0 (12 after Phase 1): Arabic/Persian letter folding, cue timing,
  all-token requirement, missing media, blank-query summaries, result cap, vault exclusion, ranking,
  watched flag.
- `com.path.player.designsystem.OsIdentityTest` — 2 tests: product identity constants, unique Persian
  eyebrows.

One intermediate failure was caused by a wrong expected string in `OsIdentityTest`; the test was
corrected and the whole suite re-run green. No production code was changed to satisfy it.

### 3. Capability matrix snapshot

```
OS_MATRIX_WRITE=1 ./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 \
  :app:testDebugUnitTest --tests '*CapabilityMatrixSnapshotTest'
→ regenerated app/src/test/resources/os4-capability-matrix.json (+11 lines: assistant.library.intelligence)

./gradlew ... --tests '*CapabilityMatrixSnapshotTest'
→ BUILD SUCCESSFUL
```

If the write run is the only run, JUnit may execute the consistency test before the write test and
report a stale snapshot. The committed snapshot is regenerated and the follow-up run is green.

### 4. Lint

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:lintDebug
→ BUILD SUCCESSFUL
→ 0 errors, 94 warnings, 14 hints
```

No lint issue is located in any file created or modified by this increment (checked by filtering the
XML report by path).

### 5. Android test compilation

```
./gradlew ... :app:compileDebugAndroidTestKotlin
→ BUILD SUCCESSFUL
```

This compiles instrumented tests. It does **not** run them.

### 6. Debug APK

```
./gradlew ... :app:assembleDebug
→ BUILD SUCCESSFUL

app/build/outputs/apk/debug/app-debug.apk
size   179,385,362 bytes (~171 MiB)
sha256 7bb18efa6c278a1c670f556e2a232c46898c9bcb2624d93bf3361ddb49bf41d2
signing debug-signed (CN=Android Debug)
```

The size is dominated by native libraries for all ABIs (`libonnxruntime`, `libvosk`,
`libmlkit*`, `libjnidispatch`, `libandroidx.graphics.path`). No dependency was added in this increment.

## Phase 1 — Player and audio cohesion

Base HEAD for this slice: `7e2b92d33e983af6a51c3332f6c5ad99d5ed39d5` (Phase 0 documentation commit).

### 1. Compilation

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:compileDebugKotlin
→ BUILD SUCCESSFUL in 2m 4s
```

The final gate emitted one pre-existing compiler warning:
`PlayerScreen.kt:223` uses the deprecated `LocalLifecycleOwner` (moved to
`lifecycle-runtime-compose`). No warning originates in the new audio files. The
`VolumeUp`/`VolumeOff` deprecation seen in an intermediate run was fixed by using the
auto-mirrored icons.

### 2. Unit tests

```
./gradlew ... :app:testDebugUnitTest
→ BUILD SUCCESSFUL
→ 188 classes, 1353 tests, 0 failures, 0 errors, 0 skipped
```

Delta from Phase 0 (187 / 1334): +1 class, +19 tests.

New and extended tests:
- `feature/player/AudioSurfaceModelTest` — 10 tests: device-type mapping, external-route priority,
  unknown device filtering, focus from suppression, volume clamp/Persian percent, per-effect
  availability with reasons, no in-app route change, status pills only for true facts, transient
  focus notice, audio-only transport stays usable.
- `ui/aurora2/AuroraPlayerChromeModelTest` — +2 tests: status pill order/values, no pills for a
  single-item queue and no external route.
- `feature/player/PlayerQuickControlsTest` — +4 tests: non-finite speed falls back to 1× and is not
  highlighted, negative speed label clamps, zero seek step announced as zero, speed/subtitle
  highlights require media.
- `ui/os6/MediaIntelligenceTest` — +3 regression tests: URI normalization (2) and RTL size-label isolation (1).

One intermediate failure: `non finite speed ...` failed because the model derived `defaultSpeed`
from the raw NaN value while the label used the clamped value. The model now computes both from a
safe speed. No test was weakened.

### 3. Lint

```
./gradlew ... :app:lintDebug
→ BUILD SUCCESSFUL
→ 0 errors, 94 warnings, 14 hints
```

An intermediate lint run failed with one `SuspiciousIndentation` error on the `routeSnapshot`
device-type chain in `AudioSurfaceModel.kt`; the chain was reformatted to an explicit
`.map/.filter/.distinct` chain. The final run is 0 errors.

Filtering the XML report by the touched files shows only pre-existing `MainActivity.kt` hints
(`mutable*StateOf`) and `UseKtx` warnings. No issue is located in `AudioPlayerScreen.kt`,
`AudioSurfaceModel.kt`, `AudioRouteMonitor.kt`, `PlayerScreen.kt` (new lines), `Os6Components.kt`
or the new tests.

### 4. Android test compilation

```
./gradlew ... :app:compileDebugAndroidTestKotlin
→ BUILD SUCCESSFUL
```

Only the pre-existing `VaultDataSourceTest` `UnstableApi` warning. Instrumented tests were **not**
executed.

### 5. Debug APK

```
./gradlew ... :app:assembleDebug
→ BUILD SUCCESSFUL

app/build/outputs/apk/debug/app-debug.apk
size   180,211,166 bytes (~172 MiB)
sha256 97883043f57849cfe0f7bb6baa0dff2784dff0bfd69a1a7f4305365882ca911e
signing debug-signed
```

No dependency, version, schema or signing change. The APK grew slightly from Phase 0 because of the
new Compose code only.

### 6. Capability catalog

`playback.audio.surface` added to `OsFeatureCatalog` as IMPLEMENTED with a description that states
what is real (route read, app volume, focus status, effect availability) and what is not offered
(in-app route selection). `app/src/test/resources/os4-capability-matrix.json` was regenerated with
`OS_MATRIX_WRITE=1`; the follow-up consistency run is green. The write run itself failed the
consistency test, as documented for Phase 0; the committed snapshot is the regenerated one.

### 7. Phase 0 defects fixed

- Video lookup in `MediaIntelligenceScreen` now normalizes URIs on both sides, so a fragment or
  scheme-case difference no longer hides the title or disables the play action.
- Watched-URI comparison is normalized.
- Dialogue list keys include `endMs`.
- Covered by two new regression tests; no data migration needed.

## Phase 2 — Library resilience and scale

Starting HEAD for this slice: `3870f9537288bf1553d692cfeb8f30dd2a713e1e`.

The environment is the same container used for Phase 1 (JDK 17 toolchain, Android SDK at
`/workspace/tools/android-sdk`, Gradle user home `/workspace/tools/gradle-home`, no `/dev/kvm`).
The Phase 2 commands were run with `JAVA_HOME=/usr/lib/jvm/jdk-17.0.21.1+2`.

### 1. Focused tests

```
./gradlew --no-daemon :app:testDebugUnitTest \
  --tests '*MediaIntelligenceIndexTest' --tests '*SeriesModelTest' \
  --tests '*LibraryMigrationTest' --tests '*MediaIntelligenceIndexBenchmarkTest'
→ BUILD SUCCESSFUL
→ MediaIntelligenceIndexTest 18, SeriesModelTest 19, LibraryMigrationTest 7,
  MediaIntelligenceIndexBenchmarkTest 1 — 0 failures
```

One intermediate failure occurred: the Persian-digit grouping test asserted `parsed.episode` on an
entry that had not been run through `refine`, so `groupSeries` returned the original movie parse.
The fix was in production code (grouping now returns a corrected `ParsedMediaTitle` for upgraded
episodes); the test was not weakened.

### 2. Full debug gate (tests + lint + androidTest compile + assemble)

```
./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug \
  :app:compileDebugAndroidTestKotlin :app:assembleDebug
→ BUILD SUCCESSFUL (full run 4m 37s; re-run on the final tree after an import-order-only
  change 2m 43s, same results)
```

- `:app:testDebugUnitTest` → 192 classes, 1398 tests, 0 failures, 0 errors, 0 skipped.
  Delta from Phase 1 (188 / 1353): +4 classes, +45 tests (18 + 19 + 7 + 1).
- `:app:lintDebug` → 0 errors, 94 warnings, 14 hints. Filtering the XML report by the touched
  files (`MediaIntelligenceIndex.kt`, `SeriesModel.kt`, `MediaIntelligence.kt`,
  `MediaIntelligenceScreen.kt`, `LibraryScreen.kt`, `LibraryHubScreen.kt`, and the new tests) shows
  no issue in any of them.
- `:app:compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL. Instrumented tests were **not** executed.
- `:app:assembleDebug` → BUILD SUCCESSFUL.

```
app/build/outputs/apk/debug/app-debug.apk
size   179,434,514 bytes (~171 MiB)
sha256 e611659843ade0df4242fd328a259fec8657503b21f9088b033bfa08472fb46e
signing debug-signed (CN=Android Debug)
```

### 3. Release gate

```
./gradlew --no-daemon :app:testReleaseUnitTest :app:assembleRelease
→ BUILD SUCCESSFUL (full run 3m 41s; re-run on the final tree 1m 22s, same results)
```

- `:app:testReleaseUnitTest` → 192 classes, 1398 tests, 0 failures, 0 errors, 0 skipped.
- `:app:assembleRelease` → BUILD SUCCESSFUL.

```
app/build/outputs/apk/release/app-release-unsigned.apk
size   170,558,115 bytes
sha256 c1cab788a8ca934b34ef9c61eb2d5e82aa1279f09b7dad3fb490653d6425cce3
signing unsigned (no signing key in repo)
```

No dependency, version, package, schema, permission or signing-configuration change was made.

### 4. Benchmark (5,000 cues)

`MediaIntelligenceIndexBenchmarkTest` (50 transcripts × 100 cues) prints and asserts only
correctness:

```
MediaIntelligenceIndex 5k-cue benchmark:
build=27.70ms warmup=100 samples=200 median=0.363ms p95=0.561ms max=0.669ms
```

Median per-keystroke query ~0.36 ms, well under the 16 ms target. Index build is a one-time ~28 ms
per snapshot. These are host-specific JVM numbers, not a device guarantee; the timing is deliberately
not asserted so shared CI hardware cannot make it flaky.

### 5. Capability matrix

Phase 2 changes no `OsFeatureCatalog` entry, so `os4-capability-matrix.json` was not regenerated and
the snapshot test stays green as part of `testDebugUnitTest`.

### 6. GitHub CI evidence

**None for this branch.** `.github/workflows/android-ci.yml` triggers on push only to `main`,
`redesign/**` and `openhands/**`, plus `workflow_dispatch`. The Phase 2 branch
`development/os-6.0-media-intelligence-20261223` matches none of those, and the Actions API reports
`total_count = 0` for it. Every result above is an **agent-reported local run** in this container,
not independently reproduced GitHub CI. No PR or manual dispatch was created.

## What was not run

- No emulator or physical device. Layout, RTL wrapping, IME, back handling and jump-to-cue playback are
  not device-verified.
- **Phase 1 device QA is pending**: audio-only stage over the gesture host (tap-to-reveal and swipe
  seek must still reach Media3), rotation, route plug/unplug while playing, transient focus loss and
  ducking, app-volume slider, audio-only PiP exclusion, and system sound-settings intent.
- **Phase 2 device QA is pending**: on-device typing latency with the index, RTL rendering and D-pad
  focus of the series pill, and series grouping on real provider file names. Compilation, JVM tests
  and lint do not satisfy this gate.
- No instrumented tests (vault, app lock, playback session gate).
- No performance profiling on a device. The 5k-cue benchmark is a JVM micro-benchmark, not a device
  measurement.

## Honest status

Phase 0, Phase 1 and Phase 2 of OS 6.0 are implemented and verified at the compile/unit/lint level
(debug and release). They are **not** a complete OS 6.0 product and they are **not** device-verified.
The audio surface reports the platform route and the real app volume; it does not and cannot select a
route in-app, and it does not add effects the device did not grant. Search remains lexical (all-token
substring), not semantic. See `docs/OS6.0-IMPLEMENTATION-ROADMAP.md` for the next phases and
`docs/OS6.0-PHASE2-LIBRARY-REPORT.md` for the Phase 2 detail.

## Phase 2 addendum — folder grouping, browse index, series tab (2026-12-23)

A later pass completed three mission items on top of the Phase 2 commits. Nothing from the earlier
pass was removed.

### Changes
- `library/SeriesModel.kt`: folder-assisted `detect(fileName, relativePath)` / `refine(...)` and
  `ambiguousEntries` / `looksEpisodic`. Requires exactly one season segment, an explicit episode
  marker and a parent title; ambiguous inputs stay ungrouped and are counted.
- `ui/LibraryBrowseModel.kt` + `ui/LibraryScreen.kt`: `LibraryBrowseIndex` precomputes normalized
  search text and narrows with character 3-gram postings; the screen applies it per keystroke.
- `ui/LibraryHubScreen.kt` + `ui/LibraryScreen.kt`: `SERIES` tab and `SeriesOverviewScreen`.

### Tests
```
./gradlew --no-daemon :app:testDebugUnitTest
→ BUILD SUCCESSFUL
→ 194 classes, 1408 tests, 0 failures, 0 errors, 0 skipped
```
New: `SeriesModelFolderTest` (7), `LibraryBrowseIndexTest` (3). Existing `SeriesModelTest` (19),
`MediaIntelligenceIndexTest` (18), `MediaIntelligenceTest` (12) and `LibraryBrowseModelTest` (10)
still pass.

### Lint / Android-test compile / APK
```
:app:lintDebug → BUILD SUCCESSFUL, 0 errors, 94 warnings
:app:compileDebugAndroidTestKotlin → BUILD SUCCESSFUL
:app:assembleDebug → BUILD SUCCESSFUL
app-debug.apk size 179,467,282 bytes
sha256 39c6447ac609b77d5229a29e396664b62afcb2e14ef9b0178656c22646b17196
```
No lint issue is located in `LibraryBrowseModel.kt`, `SeriesModel.kt`, `LibraryScreen.kt`,
`LibraryHubScreen.kt` or the new tests.

### Benchmark
Existing 5k-cue harness, local run:
`build=30.07ms warmup=100 samples=200 median=0.247ms p95=0.498ms max=0.604ms`.
Target is 16 ms; recorded, not asserted.

### Device QA
Still **not performed** (no emulator/device). The series tab, expandable rows, ambiguous notice and
real-device typing latency are compile/logic verified only.

## Phase 3 addendum — subtitle workspace (2026-12-23)

Branch `development/os-6.0-media-intelligence-20261223`, base `9a3024b9b4636cc6b02ca34b6e4f61c24f096d67`.

### Commands and results

```
./gradlew --no-daemon :app:compileDebugKotlin
→ BUILD SUCCESSFUL

./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug
→ BUILD SUCCESSFUL in 2m 54s
```

- `:app:testDebugUnitTest`: **199 test classes, 1,438 tests, 0 failures, 0 errors, 0 skipped**.
  New classes: `TranslationContextPolicyTest` (6), `TranslationContextWindowEngineTest` (5),
  `SubtitleTranslationPipelineRejectedCueTest` (2), `SubtitleRepairRevisionsTest` (6),
  `SubtitleWorkspaceModelTest` (11). The previous 194 classes / 1,408 tests still pass.
- `:app:lintDebug`: **0 errors**, 94 warnings, 15 hints. No error is located in the new workspace,
  export, revision or context-policy files.
- `:app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL. This **compiles** the instrumentation
  sources; no instrumentation test was executed (there is no emulator or device here).
- `:app:assembleDebug`: BUILD SUCCESSFUL. APK `app/build/outputs/apk/debug/app-debug.apk`,
  180,339,354 bytes, SHA-256
  `f9983a408bfa1331a89a79b148d9d59b51a19bdf99f32111e9220231f9998b7f`, debug-signed.

### What is and is not proven

- Proven at JVM/compile level: provider capability clamping, adjacent-cue grouping and
  reassembly bounds, source-line preservation for rejected cues, the attachment revision
  round-trip, and the workspace state model.
- Not proven here: Compose rendering, RTL layout, file-picker flows, persistence on a real device,
  and the actual ML Kit download/translation path. Device QA is **not performed**.
- ML Kit and the OS server both still report `contextWindowCues = 1`; no neural translation model
  is integrated or downloaded in this phase.

## Phase 6 — Integration & Completion (2026-12-24)

Branch `development/os-6.0-media-intelligence-20261223`, base `815e181a95635fa7e281e327e4580d178e418b1c`
(Phase 5). Phase 5 descends from Phase 4 (`290a292`), which was verified by `git merge-base
--is-ancestor` after deepening the shallow clone.

### What was run

**Nothing executable.** By explicit user decision, no Gradle task, compilation, unit test, lint,
instrumentation test, emulator or device check was run for this phase. The earlier phase results in
this document are unchanged and remain the last executed evidence in the repository; they do **not**
cover the Phase 6 edits.

### What changed (compile/logic reasoning only)

- `MainActivity.kt`: intelligence transcripts reload on `showIntelligence` through a `LaunchedEffect`;
  a `intelligenceLoading` flag was added. This removes the rotation-time loss of transcript data that
  previously left an empty result set while the search surface was still open.
- `ui/OsAppShell.kt`, `ui/MediaIntelligenceScreen.kt`: `intelligenceLoading` is threaded to the search
  screen, which now shows a "reading transcripts" notice instead of a false "no dialogue" state during
  the first disk read.
- `os4/OsFeatureCatalog.kt`: added `library.series`, `subtitles.workspace`, `ux.prism.identity`
  (all `IMPLEMENTED`, each citing the real module and tests).
- `app/src/test/resources/os4-capability-matrix.json`: regenerated to 57 features. The generator used
  here was first proven to reproduce the committed 54-feature file byte-for-byte before editing.
- `ui/studio/StudioCapabilityInventory.kt`: removed the false `settings.backup` row; backup is
  Studio-only (`studio.backup`).

### Tests authored, not executed

- `app/src/test/java/com/path/player/os4/OsFeatureCatalogIntegrationTest.kt` (new, 4 tests).
- `app/src/test/java/com/path/player/ui/studio/OsCapabilityInventoryTest.kt` (one added test:
  backup has a single Studio home).

### Status

Phase 6 is **not verified**. There is no compile, test, lint or device evidence for these edits. The
capability snapshot was regenerated with a validated generator, but `CapabilityMatrixSnapshotTest`
itself was not run. OS 6.0 is **not complete**: Phase 7 (AURORA 3.0) and the final six-round bug audit
remain.

## Phase 7 — AURORA 3.0 transformation, slice 1 (2026-12-24)

Branch `development/os-6.0-media-intelligence-20261223`, base
`b3df09ad7563bb9e60d31e35c326ca85f4add64d` (Phase 6 docs follow-up; remote `ls-remote` confirmed the
same SHA before any edit). Report: `docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md`.

### What was run

**Nothing executable.** By the user's explicit standing instruction, no Gradle task, compilation, unit
test, lint, assemble, instrumentation test, emulator or device check was run for this phase. The results
recorded above for Phases 0–5 are the last executed evidence in this repository and do **not** cover the
Phase 7 edits. `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:compileDebugAndroidTestKotlin` and
`:app:assembleDebug` remain outstanding gates for this work, and the user context records them as
required before any completion claim.

### What changed (static source inspection only)

- New foundation: `designsystem/OsPlayerChrome.kt`, `designsystem/OsAccessibility.kt`,
  `designsystem/OsKeyboardShortcut.kt`, `ui/components/Aurora3Dialog.kt`, `ui/components/Aurora3Menu.kt`.
- Duplicates collapsed: `AuroraPageHeader`/`OsAuroraToolbar` → `Os6PageHeader`;
  `AuroraSectionHeading` → `OsSectionHeader`; `OsEmptyState` → `AuroraEmptyState`;
  `OsStatusPill(Boolean)` → `Os6StatusPill` (+ `WARNING` tone); `OsMessageCard` → `AuroraNotice`;
  `OsConfirmDialog` → `Aurora3Dialog`.
- Dialogs: 10 raw `AlertDialog` call sites migrated to `Aurora3Dialog`; zero raw dialogs remain in
  `app/src/main/java`. Dead `AlertDialog`/`TextButton`/`OutlinedTextField` imports removed.
- Player: `PlayerScreen.kt`, `AudioPlayerScreen.kt`, `PlaybackOverlayActions.kt` read `osPlayerChrome()`;
  player overflow uses `Aurora3Menu`; hardware-keyboard handler (Space / F / Esc) added.
- Settings → About isolates the version name and application id with `OsBidiText.isolateLtr`.
- No change to package id, version code/name, permissions, dependencies, Gradle files, schemas or
  `app/src/test/resources/os4-capability-matrix.json`.

### Tests authored, not executed

- `app/src/test/java/com/path/player/designsystem/OsKeyboardShortcutTest.kt` (6 tests)
- `app/src/test/java/com/path/player/designsystem/OsAccessibilityLabelsTest.kt` (4 tests)
- `app/src/test/java/com/path/player/designsystem/OsPlayerChromeContrastTest.kt` (6 tests)
- `app/src/test/java/com/path/player/ui/components/OsDialogToneTest.kt` (4 tests)

### Status

Phase 7 is **PARTIAL** and **unverified**. Slice 1 covers the shared foundation, the dialog/menu
vocabulary, the player chrome tokens, the accessibility label registry and the keyboard policy. Raw
`.dp` migration, the shared sheet component, non-player menus, D-pad/TV focus, the `/` shortcut,
icon-set unification, performance measurement and all device QA remain. OS 6.0 is **not complete**; the
six-round independent bug audit starts only after Phase 7.

---

## Phase 7 — slice 2 (2026-12-24)

Branch `development/os-6.0-media-intelligence-20261223`. Start HEAD
`11fe13bcb490b2930777dfa719940bc00b0eff3c`; slice-1 implementation `ce3dcd0d0cc43600f934e9e1183598f25d6b6170`
proven an ancestor after `git fetch --deepen=100`. Worktree clean; 0 ahead / 0 behind the remote before
work. Slice-2 commit `84c99d0a5ffcac32540281acf4eac619d275b053`, pushed fast-forward and re-verified
with `git ls-remote`.

### What was run

**Nothing executable.** By the user's explicit standing instruction, no Gradle task, compilation, unit
test, lint, assemble, instrumentation test, emulator or device check was run for slice 2. The four gates
(`:app:testDebugUnitTest`, `:app:lintDebug`, `:app:compileDebugAndroidTestKotlin`, `:app:assembleDebug`)
remain outstanding, and the six-round audit is deferred until Phase 7 and all OS 6.0 work are complete.

### What changed (static source inspection only)

- Menus: all seven remaining raw `DropdownMenu` sites migrated to `Aurora3Menu`/`Aurora3MenuItem`
  (`LibraryScreen` sort, `FoldersScreen` sort, `AiStudioScreen` model picker, `StudioScreen`
  `VideoSelector`, `OsComponents` grid + list "more" menus, `PlaybackOverlayActions` orientation menu).
  `grep` shows zero raw `DropdownMenu`/`DropdownMenuItem` outside `Aurora3Menu.kt`.
- `Aurora3MenuItem`: new pure `Aurora3MenuEmphasis`, `aurora3MenuFontWeight`, `Aurora3MenuTones`, plus
  `selected`/`textMaxLines`/`textOverflow` parameters (defaults keep existing call sites source
  compatible).
- Sheet: new `ui/components/Aurora3Sheet.kt`; `PlayerSheet` (live) and `OsBottomSheet` (previously dead)
  both delegate to it. New token `OsRadius.sheet = 28.dp` preserves the player-sheet corner; padding uses
  `OsSpacing.lg`.
- Accessibility: media "more" triggers announce the item name (per-row, not a generic label).
- `StudioSubHeader` now calls `Os6PageHeader` directly (thin wrapper retained; 20-call-site inlining
  deferred without a compiler).
- No change to package id, version code/name, permissions, dependencies, Gradle files, schemas or
  `app/src/test/resources/os4-capability-matrix.json`.

### Tests authored, not executed

- `app/src/test/java/com/path/player/ui/components/Aurora3MenuEmphasisTest.kt` (8 tests)
- `app/src/test/java/com/path/player/ui/components/Aurora3SheetGeometryTest.kt` (2 tests)

### Status

Phase 7 is **PARTIAL** and **unverified**. Slice 2 closes the menu-unification and shared-sheet gaps and
advances menu accessibility. Raw `.dp`/`OsSpacing` adoption, the `StudioSubHeader` inlining, the `/`
shell shortcut and shell-level `Esc`, D-pad/TV focus maps, icon-set unification, performance measurement,
the four Gradle gates and all device QA remain. OS 6.0 is **not complete**.

---

## Phase 7 slices 3–8 — verification status (2026-12-24)

Branch `development/os-6.0-media-intelligence-20261223`, start `04148bea38e911007c8ae4dbc2218f15675fa798`,
commits `74a24b6` (tokens), `89ab61a` (wrapper collapse), `4c46314` (keyboard/D-pad), `5ecb569`
(iconography/progress semantics), `d02b5e6` (content states/spacing), plus the documentation commit.
Ledger: `docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md` §10–§22.

### Gates — every one NOT RUN

| Gate | Result | Reason |
| --- | --- | --- |
| `:app:testDebugUnitTest` | **NOT RUN** | Phase 7 policy: verification deferred until implementation is finished and gates are authorised |
| `:app:lintDebug` | **NOT RUN** | same |
| `:app:compileDebugAndroidTestKotlin` | **NOT RUN** | same |
| `:app:assembleDebug` | **NOT RUN** | same |
| Instrumentation (`connectedAndroidTest`) | **NOT RUN** | no emulator (`/dev/kvm` absent), no device |
| Emulator / physical-device QA | **NOT RUN** | same |
| Performance measurement | **NOT RUN** | protocol written in `docs/OS6.0-PERFORMANCE-PROTOCOL.md`; nothing measured |

The earlier gate results recorded at the top of this file (185 classes / 1323 tests, lint, assemble)
belong to the **pre-Phase-7 base** and do not cover any Phase 7 slice.

### Static checks actually performed (not a substitute for a compile)

- `git status --porcelain` clean after every commit; each push was fast-forward and re-verified with
  `git ls-remote` (remote HEAD equals the local HEAD).
- Brace/paren balance of every changed `.kt` file.
- No import or call of a deleted symbol (`OsTopBar`, `OsScreenHeader`, `OsAuroraToolbar`,
  `AuroraPageHeader`, `OsMessageCard`, `OsConfirmDialog`, `OsBottomSheet`, `StudioSubHeader`) — verified
  by `grep`; the only remaining mention is documentation prose.
- Every `Icons.*` reference resolves to an imported icon symbol; `OsSpacing`/`OsIconography` imports
  present in every file that references them.
- Grep counts for the coverage matrix (dp literals 793 → 621, `OsSpacing` refs 59 → 231, 27
  `Os6PageHeader(` call sites, 0 raw `AlertDialog` outside `Aurora3Dialog.kt`).

### Tests authored in this pass — 0 executed

- `app/src/test/java/com/path/player/designsystem/OsFoundationTokensTest.kt` (tokens)
- `app/src/test/java/com/path/player/designsystem/OsKeyboardShortcutTest.kt` (extended: `/`, `Esc`,
  hints)
- `app/src/test/java/com/path/player/designsystem/OsIconographyTest.kt` (new)
- `app/src/test/java/com/path/player/feature/player/PlayerDpadPolicyTest.kt` (new)
- `app/src/test/java/com/path/player/designsystem/OsTouchTargetAuditTest.kt` (new: 48 dp floor)

### Static audit finds (fixed before hand-off)

- `OsSizing.iconSm` did not exist and `OsComponents` used `OsSizing.iconSmall` without importing
  `OsSizing`; both would have failed compilation. Fixed in `b34dbad` after a member-by-member audit of
  every `OsX.member` reference against its declaration.

### Status

Phase 7: **implementation scope complete — verification pending**. OS 6.0: **not complete**. The six-round
independent bug audit has **not** been started.
