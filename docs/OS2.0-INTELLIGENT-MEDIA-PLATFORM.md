# OS 2.0 — Intelligent Media Platform (Phase 1)

## 1. Status and scope

OS 2.0 Phase 1 is a local-first, offline-capable extension of the completed OS 1.0 player.
The application ID remains `com.path.player`; the package/application identity was not changed.
The version is bumped to `2.0.0` (`versionCode` 2).

This phase prioritizes a reliable vertical slice:

- real subtitle/transcript import, editing, validation, SRT/VTT export and playback attachment;
- real transcript search and timestamp jumping;
- real local metadata and smart collections;
- real storage, duplicate-fingerprint and media-integrity diagnostics (read-only);
- real local watch-time analytics;
- real JSON backup/restore with schema validation and merge/replace choices;
- Picture-in-Picture and approximate frame stepping;
- an honest model-manager/readiness UI for future on-device ASR and translation.

No paid API, account, cloud credential or network connection is required for the implemented
library, playback, subtitle, search, metadata, storage, analytics or backup flows.

## 2. Architecture

```
app/src/main/java/com/path/player/
├── studio/                     # pure local domain + persistence
│   ├── LocalMetadata.kt        # user metadata, filename recognition, smart collections
│   ├── StorageAnalysis.kt      # folder sizes, duplicate candidates, integrity checks
│   ├── WatchAnalytics.kt       # watch events, summaries, accumulator
│   ├── ModelCatalog.kt         # model definitions, readiness, storage estimates
│   ├── AiProviders.kt          # ASR/translation provider contracts (none registered)
│   ├── BackupModels.kt         # versioned JSON backup/restore + merge
│   ├── StudioStore.kt          # SharedPreferences/files persistence
│   └── MediaTools.kt           # model package store, subtitle import/export, fingerprints
├── ui/studio/                  # Compose screens, no business logic duplication
│   ├── StudioScreen.kt         # hub + navigation + shared components
│   ├── AiStudioScreen.kt       # model manager, transcript import, readiness
│   ├── SubtitleStudioScreen.kt # editor, validation, export, attach
│   ├── SearchAndChapters.kt    # transcript search + interval chapters
│   ├── MetadataScreen.kt
│   ├── CollectionsScreen.kt
│   ├── StorageScreen.kt
│   ├── AnalyticsScreen.kt
│   ├── BackupScreen.kt
│   └── HealthScreen.kt
└── MainActivity.kt             # player wiring, PiP lifecycle, watch-time sampling
```

Persistence:

- `StudioStore` uses a private `SharedPreferences` file plus private files for transcripts.
- Metadata, transcripts, collections, settings and watch events are bounded and validated on read.
- Backup schema is versioned (`schemaVersion = 1`) and capped at 25 MB serialized.
- Restore validates the payload before writing; merge is the default and full replacement requires
  an explicit confirmation dialog. If a write fails after validation, the app attempts a best-effort
  rollback to the pre-restore snapshot.
- No media file is copied or deleted by backup/restore or storage diagnostics.

## 3. Feature matrix (implemented vs deferred)

| # | Product area | Status | Notes |
|---|---|---|---|
| A1 | Speech-to-text | Deferred runtime, implemented foundation | Model catalog, manual model import with SHA-256, storage estimate, delete, readiness, and `SpeechToTextProvider` contract. `LocalAiProviders.speechToText()` returns null; the UI says the native ASR runtime is absent. No transcript is ever generated or faked. |
| A1 | Subtitle/transcript import | Implemented | SRT/VTT parsing with timing, strict UTF-8/UTF-16 BOM decoding, per-video persistence, editor and SRT/VTT export. |
| A1 | Model manager | Implemented | Manual file import with byte progress and cancel, 2 GB size guard, SHA-256, per-kind readiness, delete. Models are not bundled or auto-downloaded; a cancelled/partial import is deleted. |
| A2 | Subtitle translation | Deferred runtime, implemented architecture | Timing-preserving `SubtitleTranslationProvider` contract and readiness UI. `LocalAiProviders.translation()` returns null; translation stays disabled until a real local provider is installed. |
| A3 | Search inside videos | Implemented | Indexed in-memory search over saved transcripts, Persian/Arabic character normalization, jump-to-timestamp. |
| A4 | Chapters/scenes | Implemented basic, semantic deferred | Interval detection from subtitle gaps and duration; clearly labelled as time-based, not AI semantic chaptering. |
| A5 | Media recognition | Implemented local only | Filename parsing (movie/series/season/episode/year/educational), user corrections, no online metadata. |
| B6 | Playback controls | Implemented / partly approximate | Existing precise seek, speed, gestures, brightness/volume, rotation/aspect. Frame step is approximate 33 ms because Media3 does not expose frame-accurate stepping. |
| B7 | Subtitle Studio | Implemented | Editing, merge/split, validation, delay/sync, SRT/VTT export, per-video persistence, attach to current player. Text size/colour/background/vertical position are available through the existing player subtitle-appearance panel. ASS export is not implemented. |
| B8 | Audio Studio | Existing engine capabilities only | Equalizer/bass/loudness use real device audio effects and expose availability flags. Noise reduction/voice enhancement are not claimed. |
| B9 | PiP / background | Implemented | `supportsPictureInPicture`, auto-enter on home when playing, explicit PiP button, compact PiP surface; playback remains in the existing MediaSession foreground service. |
| B10 | Cinematic/accessibility | Existing + extended | Dark palette preserved, RTL manifest support, system text scaling, auto-hide/lock controls from OS 1.0. |
| C11 | Rich library/posters | Partial | Local thumbnails/library from OS 1.0; metadata fields are user-entered and labelled. No fabricated posters or online cast. |
| C12 | Smart collections | Implemented | Unfinished, favorites, recently added, educational, series, movies, large files. Rules are evaluated locally. |
| C13 | Storage tools | Implemented read-only | Folder sizes, large-file sort, same-size duplicate candidates, content fingerprint verification, missing/corrupt diagnostics. No destructive action. |
| C14 | Watch analytics | Implemented | Locally sampled watch time, today/7-day/30-day summaries, top media; clear action. |
| C15 | Private Vault | Deferred | Real encryption/biometric lifecycle not implemented. The UI explicitly says files are not hidden or encrypted. |
| D16 | Casting/TV | Deferred | No fake Cast/DLNA button. Documented next step is a real open DLNA/UPnP integration. |
| D17 | Format diagnostics | Existing + extended | Media3/device track and format information; integrity checker samples up to 50 files. |
| D18 | Backup/restore | Implemented | JSON schema 1, size limits, validation, merge/replace confirmation, no media copying. |
| D19 | Personalization/accessibility | Partial | RTL, text scaling, themes from OS 1.0; a full light/AMOLED theme engine is not part of Phase 1. |
| D20 | Performance/health | Implemented diagnostics | Cache size, private-storage usage, bounded checks, safe cache clearing with confirmation. Crash-safe state uses existing saved state; no claim of a new crash reporter. |

## 4. Privacy and data handling

- All OS 2.0 data stays in the app's private storage.
- No analytics, telemetry, account, advertising or network call is added.
- Model files are imported only by explicit user action. The app does not download models.
  Large imports show byte progress, can be cancelled, and delete the partial private copy on cancel/failure.
- Backup files contain media URIs/paths and user text, not media bytes. The export dialog states this.
- Storage and integrity tools are read-only. Duplicate detection uses size grouping plus a
  beginning/end content fingerprint; it does not delete or move files.
- Clearing watch analytics only removes the local watch-event list.
- Private Vault is not advertised as working because encryption and biometric lifecycle are not done.

## 5. Model/provider setup

1. Obtain a compatible open model file from its official project page (for example a
   `whisper.cpp` GGML file or an OPUS-MT model directory).
2. Save it on the phone.
3. Open **Studio → AI Studio → Model manager → Import model file**.
4. Select the file. OS copies it into private storage and records size and SHA-256.
5. Read the readiness pill. In Phase 1 it reports **Runtime missing** even when a model exists,
   because no native inference engine is bundled.

Do not expect transcription or translation to run until a native runtime is added and the
`runtimeAvailable` flag is wired to a real engine.

## 6. Build and install

Requirements: JDK 17, Android SDK with API 36, and a device on Android 8.0+ (minSdk 26;
the user's Android 12 phone is within range).

```bash
export ANDROID_HOME=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk17
./gradlew :app:testDebugUnitTest :app:assembleDebug \
  -Dorg.gradle.java.installations.paths="$JAVA_HOME"
```

APK (debug, only if the build produced it):
`app/build/outputs/apk/debug/app-debug.apk`

Install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or copy the APK to the
phone and open it. A release APK is not claimed by this document; release signing is a separate
step.

## 7. QA checklist

- [ ] Fresh install and upgrade from OS 1.0 keep library/history/favorites.
- [ ] Studio tab opens; all hub cards navigate and back returns to the hub.
- [ ] Import an SRT/VTT, edit a cue, merge/split, validate, export SRT/VTT, attach to player.
- [ ] Search a Persian and an English phrase; tapping a result seeks to the timestamp.
- [ ] Create user metadata, verify it survives process death and appears in collections.
- [ ] Run duplicate verification on a small folder; confirm no file changes.
- [ ] Run integrity check; confirm unreadable files are reported without modification.
- [ ] Watch a video, stop, reopen Analytics; verify today/7/30-day values increase.
- [ ] Export backup, change data, merge backup, then test replace with confirmation.
- [ ] Start playback, press Home; verify PiP opens and the compact surface has no controls.
- [ ] Press the PiP button while paused; verify the window opens.
- [ ] Rotate, change aspect ratio, change speed, lock controls, test RTL layout and large font.
- [ ] Verify AI Studio reports “runtime missing” and never produces a fake transcript.

## 8. Known limitations and risks

- No ASR or translation runtime is bundled. This is the main remaining gap for the AI Studio.
- Frame stepping is approximate (33 ms) and depends on keyframes/codec behavior.
- Chapter detection is time-gap based, not semantic.
- ASS export, online metadata, Cast/DLNA, encrypted Vault and a full theme engine are deferred.
- Device/emulator testing was not performed in this environment. PiP, audio effects, codec
  behavior, gestures and large-library performance require physical-device QA.
- Watch-time sampling is intentionally coarse (1 s samples, 10 s flush) to limit I/O.
- Backup restore merges by default; replacement is destructive and must be confirmed by the user.

## 9. Verification record (this environment)

Commands run with JDK 17 and Android SDK 36:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:assembleDebugAndroidTest
./gradlew :app:lintDebug
```

Results:

- `:app:testDebugUnitTest`: 275 tests, 0 failures, 0 errors.
- `:app:assembleDebug`: success. Verified APK metadata: package `com.path.player`,
  versionCode 2, versionName 2.0.0, minSdk 26, targetSdk 36.
- `:app:assembleDebugAndroidTest`: success (instrumentation APK compiled; not executed).
- `:app:assembleRelease`: success, but the output is an unsigned APK and is not a release
  deliverable. No signed release APK is claimed.
- `:app:lintDebug`: 0 errors, 61 warnings, 5 hints. Warnings are dependency-update notices and
  style recommendations; no lint error blocks the build.
- No physical device or emulator was available, so runtime behavior was not device-tested.

Artifacts produced locally (not committed):

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release-unsigned.apk` (unsigned, verification only)

## 10. Migration compatibility

- Existing OS 1.0 SharedPreferences keys, history, playlists and favorites are read unchanged.
- New data uses separate keys and private files; no OS 1.0 key is renamed or deleted.
- Backup schema 1 is accepted; unknown/future schema versions are rejected before writing.
- Restore preserves original timestamps where present and validates every entry before applying.
- Application ID and signing identity are unchanged, so an OS 1.0 install can be upgraded in place.
