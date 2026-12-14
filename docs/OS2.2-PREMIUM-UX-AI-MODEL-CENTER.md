# OS 2.2 — Premium UX and AI Model Center

**Branch:** `openhands/os-2.2-premium-ux-ai-model-center-20261214`
**Base:** `openhands/os-2.1-ui-redesign-20261214` @ `69426ed4b4aba5b54e2c253f4a7438b248960203`
**App version:** `2.2.0` (version code `4`)
**Package:** `com.path.player` (unchanged) · **minSdk:** 26 (unchanged)

This document separates what is implemented, what was verified by build/tests, and what
still requires a physical device. It is not a claim of device QA.

## 1. Mission A — premium, native, non-web-page UX

### Shared design layer
- `designsystem/OsTokens.kt` adds an explicit elevation scale, component-state tokens and
  motion/spacing aliases on top of the existing `OsPalette`/typography/shape system.
- `designsystem/OsLayoutMetrics.kt` adds `isExpandedWidth()` (≥600 dp), `contentWidthDp()`
  and `CONTENT_MAX_WIDTH_DP` so large screens use a centred reading column instead of
  stretching edge-to-edge.
- `ui/OsAppShell.kt` wraps destination content in a centred max-width frame on wide screens.
  Navigation (bottom bar / navigation rail / More sheet) stays pinned and never scrolls.

### Home
- Converted from a long single-column page into a compact dashboard: header, one compact
  continue-watching card, four quick actions (scan, folder, Studio, history), an
  active-processing banner (only while a real transcription runs), recent media row and two
  shortcuts.
- Removed the 16:9 hero, stat tiles and smart-collection block from Home; those capabilities
  remain in Library/Studio. Home no longer scrolls through redundant stacks.

### Player
- Video-first layout: the video owns the width; in landscape it fills the screen.
- Media3's transient controller still handles play/seek and the existing gestures. A Compose
  overlay mirrors the controller's visibility, so the top bar and compact control row hide
  automatically with it (lifecycle-safe, no custom timer fighting Media3).
- Compact control row: play/pause, ±10 s, speed, tracks, subtitles.
- Speed, tracks, subtitle, audio and technical panels now open in bottom sheets instead of a
  permanent card stack under the video.
- PiP, fullscreen, orientation, resize mode, track selection, subtitle rendering, subtitle
  appearance and timing offset are preserved. No inert controls were added.

### Studio
- `StudioScreen` is now a focused tool hub: four primary tools (Subtitle Studio, AI Model
  Center, Transcript Editor, Processing Queue) are visible without scrolling; secondary
  tools are compact two-up rows; deferred capabilities stay explicitly labelled.
- New `ProcessingQueueScreen` reflects the real foreground transcription service and the
  real installed model set. It never invents queue items.
- No Translation Studio is shown because no real local translation engine exists.

### Library, Folders, Playlists, History, Settings
- Already compact and state-preserving; 2.2 keeps their search/filter/sort, grid/list,
  multi-select and `rememberSaveable` navigation state unchanged. Settings legitimately
  scrolls because it is a long configuration surface.

## 2. Mission B — Vosk / automatic subtitles end-to-end

### User flow (one deliberate path)
1. Bottom navigation → **Studio**.
2. **Subtitle Studio** (or **AI Model Center**).
3. Pick the working video (Subtitle Studio already requires this).
4. In *ساخت زیرنویس خودکار (آفلاین)*, choose Persian or English.
5. If the model is absent, tap **دانلود و نصب مدل (یک ضربه)**. The app downloads, validates
   and installs, then immediately starts transcription for the same selected video.
6. If the model is installed, tap **ساخت زیرنویس خودکار** (or **ادامهٔ رونویسی** when a
   checkpoint exists). Progress and cancel live in the same card and in Processing Queue.
7. On completion the subtitle cues reload in Subtitle Studio for review/export.

### Model catalog (verified 2026-12-14)
Both entries are official small Vosk models, Apache-2.0, HTTPS, and return `200` with
`Accept-Ranges: bytes` (range request returned `206`):

| Model | URL | Archive bytes | Installed estimate | Runtime |
|---|---|---|---|---|
| Persian small | `https://alphacephei.com/vosk/models/vosk-model-small-fa-0.42.zip` | 53,431,220 | ~101.2 MB (catalog estimate) | Vosk `0.3.75`, `arm64-v8a` + `armeabi-v7a` |
| English small (US) | `https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip` | 41,205,931 | ~70.9 MB (catalog estimate) | Vosk `0.3.75`, `arm64-v8a` + `armeabi-v7a` |

Sizes are the verified HTTP `Content-Length` values. "Installed estimate" is the catalog's
planning value; the true extracted size is reported by the installer after extraction.

### Download, resume and installation safety
- `studio/ModelDownload.kt` is a pure state machine (`PREPARING → DOWNLOADING → VERIFYING →
  EXTRACTING → INSTALLED`, plus `FAILED`/`CANCELLED`) with a resume policy.
- `studio/ModelInstaller.kt` orchestrates download → archive validation → free-space check →
  extraction/install. The network is behind `ModelArchiveSource`, storage behind
  `ModelInstallSink`, so both are testable with fakes.
- Downloads stream to app-private storage. Resume uses an HTTP `Range` request only when the
  server answers `206`; if it ignores the range the partial file is truncated and restarted.
  A `416` restarts cleanly.
- Redirects are followed manually (max 3) and **must stay HTTPS**; a downgrade is rejected.
- `studio/asr/VoskModelArchive.kt` rejects path traversal, absolute paths, entry-count and
  extracted-size abuse, then validates real model structure: `am/final.mdl`,
  `conf/model.conf`, and a `graph/*.fst`. A partial or corrupt archive fails validation and
  is deleted; a previously installed working model is never removed automatically.
- Free space is checked before extraction. Extraction and installation happen only after the
  archive is fully downloaded and validated.
- Cancel/retry are explicit. Cancelling keeps the partial archive for a later resume; retry
  starts from the same state machine.

### Honesty constraints
- Vosk performs speech-to-text only. The UI states that it does **not** translate and does
  not offer Persian↔English translation controls.
- The model is not bundled in the APK; download is opt-in with a mobile-data/storage warning.
- No API keys, accounts, paid services or media uploads are used. Audio is processed on the
  device.

## 3. Verification performed in this workspace

Commands (JDK 17, Android SDK 36, Gradle 8.13):

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon test testDebugUnitTest :app:lintDebug \
  :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

Results are recorded in the PR / final report with exact test counts. This environment has
no emulator (`/dev/kvm` absent), so UI behaviour is verified by compilation, JVM unit tests
and lint only.

Final local run (2026-12-14):

```bash
./gradlew --no-daemon :app:compileDebugKotlin :app:compileDebugUnitTestKotlin \
  :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease \
  :app:assembleDebugAndroidTest
# BUILD SUCCESSFUL
```

- `:app:testDebugUnitTest`: **348 tests, 0 failures, 0 errors, 0 skipped** (59 result files).
- Module JVM tests (`:core:*`, `:platform:execution`): **35 tests, 0 failures**.
- `:app:lintDebug`: **0 errors, 63 warnings** (existing deprecation/style warnings).
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (debug-signed).
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` (unsigned; no release keystore in this environment).
- AndroidTest APK: assembled by `:app:assembleDebugAndroidTest`.
- No emulator/device was available, so AndroidTest was compiled but not executed.

New tests added in 2.2: `ModelInstallTest` (state machine, resume policy, orchestration,
cancel/retry, corrupt-archive recovery) and an extra `OsLayoutMetricsTest` case for the
content max-width. Existing `VoskModelArchiveTest` continues to cover traversal/size/entry
rejection.

## 4. Not verified (requires a physical device)

- Real on-device Vosk downloads over Wi-Fi/mobile data, pause/resume across process death and
  storage-pressure behaviour.
- Actual Persian and English recognition accuracy, latency and battery use.
- Touch-feel of transient player controls, TalkBack traversal order, font scaling at 200%,
  tablet/landscape layouts and reduced-motion behaviour.
- PiP, orientation and OEM-specific Media3/audio-effect behaviour after the redesign.

## 5. Preserved

- `com.path.player`, `minSdk 26`, backup schema, storage layout, existing model directories,
  subtitle preferences, playback history, playlists, favorites and the Media3 playback engine.
- Existing user data is not migrated or deleted. Only app-private model downloads/archives are
  managed by the new installer.
