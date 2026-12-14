# OS 2.0 — Intelligent Media Platform (Phase 1)

## 1. Status and scope

OS 2.0 Phase 1 is a local-first, offline-capable extension of the completed OS 1.0 player.
The application ID remains `com.path.player`, `minSdk` is 26, and the version is
`2.0.0` (`versionCode` 2). OS 1.0 data and playback behavior are preserved.

This iteration adds a real, on-device speech-to-text pipeline:

- Vosk 0.3.75 (`com.alphacephei:vosk-android`, Apache-2.0) with JNA 5.18.1 as the
  bundled native runtime. JNA is dual-licensed LGPL-2.1-or-later/Apache-2.0. The runtime
  is compiled into the APK; models are not.
- Streaming audio decode from the selected local video with `MediaExtractor` +
  `MediaCodec`, downmix and resampling to 16 kHz mono PCM16.
- Foreground-service transcription with progress, word count, cancel and a resumable
  word checkpoint.
- Word-timestamped cues saved as a normal `VideoTranscript` with `TranscriptSource.LOCAL_ASR`.
- Manual import of official Vosk model ZIP archives, with layout validation, storage
  size reporting, SHA-256 of the extracted model tree, cancellation and cleanup.
- Honest readiness states: ready, model missing, runtime missing, unsupported model.

Translation remains explicitly deferred. No translation engine is bundled and no
translated text is simulated. Private Vault and casting remain deferred and are not faked.

No paid API, account, cloud credential, telemetry or network connection is required for
playback, subtitle editing, model import or transcription. The only network use is the
user's own browser when they choose to open the official model page; the app itself does
not download models.

## 2. Architecture

```
app/src/main/java/com/path/player/
├── studio/                         # pure local domain + persistence
│   ├── LocalMetadata.kt            # user metadata, filename recognition, smart collections
│   ├── StorageAnalysis.kt          # folder sizes, duplicate candidates, integrity checks
│   ├── WatchAnalytics.kt           # watch events, summaries, accumulator
│   ├── ModelCatalog.kt             # Vosk model definitions, formats, readiness
│   ├── AiProviders.kt              # provider contracts + real Vosk provider factory
│   ├── BackupModels.kt             # versioned JSON backup/restore + merge
│   ├── StudioStore.kt              # SharedPreferences/files persistence
│   ├── MediaTools.kt               # model package store, subtitle import/export, fingerprints
│   └── asr/                        # real offline ASR implementation
│       ├── AsrCore.kt              # words, cue builder, Vosk JSON parser, PCM/resampler
│       ├── AudioPcmDecoder.kt      # MediaExtractor/MediaCodec -> 16 kHz mono PCM16
│       ├── VoskRuntime.kt          # native-library availability probe
│       ├── VoskSpeechToTextProvider.kt
│       ├── VoskModelArchive.kt     # safe ZIP extraction + model layout validation
│       ├── TranscriptionCheckpointStore.kt
│       └── TranscriptionService.kt # foreground service + StateFlow progress
├── ui/studio/                      # Compose screens, no business logic duplication
│   ├── StudioScreen.kt             # hub + navigation + shared components
│   ├── AiStudioScreen.kt           # model manager, model picker, ASR controls
│   ├── SubtitleStudioScreen.kt     # editor, validation, export, attach
│   ├── SearchAndChapters.kt        # transcript search + interval chapters
│   ├── MetadataScreen.kt
│   ├── CollectionsScreen.kt
│   ├── StorageScreen.kt
│   ├── AnalyticsScreen.kt
│   ├── BackupScreen.kt
│   └── HealthScreen.kt
└── MainActivity.kt                 # player wiring, PiP lifecycle, watch-time sampling
```

Persistence:

- `StudioStore` uses a private `SharedPreferences` file plus private files for transcripts.
- Metadata, transcripts, collections, settings and watch events are bounded and validated on read.
- The model manifest is written atomically (`manifest.json.tmp` then rename). Older entries
  without a `format` field are read as `SINGLE_FILE` and are never silently deleted.
- Vosk models live in `filesDir/studio/models/<id>-<timestamp>/<model-root>/`.
- Checkpoints live in `filesDir/studio/asr/checkpoint-<sha256>.json` and contain recognized
  text and timestamps only. No audio is copied to a checkpoint.
- Backup schema is versioned (`schemaVersion = 1`) and capped at 25 MB serialized.

## 3. Feature matrix (implemented vs deferred)

| # | Product area | Status | Notes |
|---|---|---|---|
| A1 | Speech-to-text | **Implemented offline** | Real Vosk runtime, streaming MediaCodec decode, word timestamps, foreground service, progress/cancel/resume, `LOCAL_ASR` transcript. Small-model accuracy is not claimed to be perfect. |
| A1 | Subtitle/transcript import | Implemented | SRT/VTT parsing with timing, strict UTF-8/UTF-16 BOM decoding, per-video persistence, editor and SRT/VTT export. |
| A1 | Model manager | Implemented for Vosk | Manual import of official Vosk ZIP archives, extraction validation, installed size, SHA-256 of the extracted tree, per-kind readiness, delete, atomic manifest. Models are not bundled or auto-downloaded. |
| A2 | Subtitle translation | Deferred runtime | Timing-preserving `SubtitleTranslationProvider` contract and readiness UI. `LocalAiProviders.translation()` returns null; no simulated translation. |
| A3 | Search inside videos | Implemented | Indexed in-memory search over saved transcripts, Persian/Arabic character normalization, jump-to-timestamp. |
| A4 | Chapters/scenes | Implemented basic, semantic deferred | Interval detection from subtitle gaps and duration; labelled as time-based, not AI semantic chaptering. |
| A5 | Media recognition | Implemented local only | Filename parsing (movie/series/season/episode/year/educational), user corrections, no online metadata. |
| B6 | Playback controls | Implemented / partly approximate | Precise seek, speed, gestures, brightness/volume, rotation/aspect. Frame step is approximate 33 ms because Media3 does not expose frame-accurate stepping. |
| B7 | Subtitle Studio | Implemented | Editing, merge/split, validation, delay/sync, SRT/VTT export, per-video persistence, attach to current player. ASS export is not implemented. |
| B8 | Audio Studio | Existing engine capabilities only | Equalizer/bass/loudness use real device audio effects and expose availability flags. Noise reduction/voice enhancement are not claimed. |
| B9 | PiP / background | Implemented | `supportsPictureInPicture`, auto-enter on home when playing, explicit PiP button, compact PiP surface; playback remains in the existing MediaSession foreground service. |
| B10 | Cinematic/accessibility | Existing + extended | Dark palette preserved, RTL manifest support, system text scaling, auto-hide/lock controls from OS 1.0. |
| C11 | Rich library/posters | Partial | Local thumbnails/library from OS 1.0; metadata fields are user-entered and labelled. No fabricated posters or online cast. |
| C12 | Smart collections | Implemented | Unfinished, favorites, recently added, educational, series, movies, large files. Rules are evaluated locally. |
| C13 | Storage tools | Implemented read-only | Folder sizes, large-file sort, same-size duplicate candidates, content fingerprint verification, missing/corrupt diagnostics. No destructive action. |
| C14 | Watch analytics | Implemented | Locally sampled watch time, today/7-day/30-day summaries, top media; clear action. |
| C15 | Private Vault | Deferred | Real encryption/biometric lifecycle not implemented. The UI explicitly says files are not hidden or encrypted. |
| D16 | Casting/TV | Deferred | No fake Cast/DLNA button. The documented next step is a real open DLNA/UPnP integration. |
| D17 | Format diagnostics | Existing + extended | Media3/device track and format information; integrity checker samples up to 50 files. |
| D18 | Backup/restore | Implemented | JSON schema 1, size limits, validation, merge/replace confirmation, no media copying. |
| D19 | Personalization/accessibility | Partial | RTL, text scaling, themes from OS 1.0; a full light/AMOLED theme engine is not part of Phase 1. |
| D20 | Performance/health | Implemented diagnostics | Cache size, private-storage usage, bounded checks, safe cache clearing with confirmation. Crash-safe state uses existing saved state; no claim of a new crash reporter. |

## 4. Offline ASR user flow

1. On a computer or phone browser, open the official Vosk model page:
   <https://alphacephei.com/vosk/models>.
2. Download one of the small models listed below. Do not rename the ZIP.
3. Save the ZIP on the phone.
4. Open **Studio → AI Studio → Suggested packages**, tap **Source** if needed, then
   tap **Import model archive (.zip)** and select the ZIP.
5. OS extracts the archive into private storage, validates `am/final.mdl`,
   `conf/model.conf` and `graph/Gr.fst` (or `graph/HCLG.fst`), records the installed
   size and the SHA-256 of the extracted tree, and deletes partial output on failure.
6. Select a video at the top of AI Studio, choose the model, and tap
   **Generate subtitles from audio**.
7. On Android 13+, grant the notification permission so progress is visible.
   The transcription runs in a foreground service and continues if the screen is closed.
8. Use **Cancel** to stop. The word checkpoint is kept; **Resume transcription**
   continues from near the last recognized word. **Start over** deletes the checkpoint
   and begins from the start of the audio.
9. When it finishes, open **Subtitle Studio** to edit, export SRT/VTT, and attach the
   subtitle to the player.

### 4.1 Recommended models

| Model | Language | Official archive | Installed size | License |
|---|---|---|---|---|
| `vosk-model-small-en-us-0.15` | English (US) | 41,205,931 bytes (~39.3 MiB) | 70,898,967 bytes (~67.6 MiB) | Apache-2.0 |
| `vosk-model-small-fa-0.42` | Persian | 53,431,220 bytes (~50.9 MiB) | 101,241,167 bytes (~96.5 MiB) | Apache-2.0 |

Official archive SHA-256 values for external verification:

```
30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498  vosk-model-small-en-us-0.15.zip
977cb5faa538f3a835ccfd35f5f6d8284b5c450b89c700b9bd4736b66536ad46  vosk-model-small-fa-0.42.zip
```

The app computes and displays the SHA-256 of the **extracted model tree**, not the ZIP.
The installed-model card shows the full value; long-press it to select and copy it. It is
a content fingerprint of the extracted files, so it differs from the official ZIP SHA-256
above. Use the ZIP values to verify the download independently before importing it.
The app does not verify a vendor signature and does not download or update models.

## 5. ASR implementation details

### 5.1 Audio path

- The first audio track of the selected local media is decoded with `MediaCodec`.
- Output is downmixed to mono, low-pass filtered at `0.45 × 16000 Hz` with a 4th-order
  Butterworth filter, and linearly resampled to 16 kHz.
- Samples are fed to Vosk in bounded chunks; no temporary audio file is written.
- Progress is derived from decoder presentation timestamps. If the container does not
  expose a duration, progress remains indeterminate until completion; the word count
  still updates.
- An inactivity guard stops a stalled codec instead of hanging the service.

### 5.2 Recognition and cues

- `org.vosk.Model` and `org.vosk.Recognizer` are created with the selected model directory
  and a 16 kHz sample rate; `setWords(true)` requests word timestamps.
- `result` and `finalResult` JSON are parsed into `AsrWord` values. `[unk]` tokens and
  malformed rows are dropped.
- Cues are built with these bounds: maximum 7 s duration, 84 characters, 900 ms pause
  split, sentence-ending punctuation split, monotonic timing, no overlapping cue ends,
  and a hard cap of 50,000 cues. Timestamps are clamped to be positive.
- The language tag comes from the selected model (`en-US` or `fa-IR`). There is no
  automatic language identification; choosing the wrong model produces poor text.

### 5.3 Background service and resume

- `TranscriptionService` is a `dataSync` foreground service with a low-importance
  notification, progress bar, word count and a cancel action.
- Android 13+ notification permission is requested when transcription starts. If it is
  denied, the service still runs; the system may hide the notification.
- Android 15's six-hour `dataSync` limit is handled by `onTimeout`: the job is cancelled
  and the checkpoint remains available for a later resume.
- A partial wake lock (six-hour timeout) keeps the CPU available while a user-started
  transcription runs. It is released when the job ends, fails, is cancelled or the
  service is destroyed.
- Checkpoints are written every 30 s when at least 25 new words have accumulated, once at
  the end, and again when a job is cancelled or fails. Resume seeks to
  `lastWordEnd − 1.5 s` and drops re-recognized words that start before the last saved
  word. This gives the recognizer acoustic context without duplicating words. A word
  still inside Vosk's unfinalized segment (typically a few seconds) can be lost on cancel.
- The final transcript is saved through `StudioStore`; the checkpoint is deleted only
  after a successful save. A cancelled or failed job keeps the checkpoint.

## 6. Privacy and data handling

- Audio decoding, resampling, Vosk inference, cue building and transcript saving all run
  on the device. No audio, text or metadata is sent to a server.
- No analytics, telemetry, account, advertising or mandatory network call is added.
- Model files are imported only by explicit user action. The app does not download them.
  The **Source** button opens the official page in the user's browser.
- Large imports show progress, can be cancelled, and delete the partial private copy on
  cancel/failure. The import is rejected if the ZIP layout is not a Vosk model, if it
  contains path traversal, or if it exceeds the size cap.
- Checkpoints contain recognized text and timestamps only. They are deleted on success
  and can be removed by starting over or deleting the app's private data.
- Backup files contain media URIs/paths and user text, not media bytes.
- Storage and integrity tools are read-only.
- Private Vault is not advertised as working because encryption and biometric lifecycle
  are not implemented.

## 7. Build and test commands

Requirements: JDK 17, Android SDK with API 36. The user's Android 12 phone is within the
supported range (`minSdk 26`).

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk

./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:assembleDebug
./gradlew --no-daemon :app:assembleDebugAndroidTest
```

The debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

The APK packages only `arm64-v8a` and `armeabi-v7a` native libraries. This keeps the
download smaller and matches the user's phone. It will not install on an x86/x86_64
emulator unless the ABI filter is changed and the APK is rebuilt.

## 8. Verification record (this environment)

Commands run with JDK 17 and Android SDK 36:

```bash
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:assembleDebug
./gradlew --no-daemon :app:assembleDebugAndroidTest
```

Results:

- `:app:testDebugUnitTest`: **293 tests, 0 failures, 0 errors, 0 skipped**.
  New ASR tests: 13 in `AsrCoreTest`, 5 in `VoskModelArchiveTest`.
- `:app:lintDebug`: **0 errors, 64 warnings, 6 hints**. Warnings are dependency-update
  notices and style recommendations (for example `UseKtx` and `UsableSpace`); no lint
  error blocks the build.
- `:app:assembleDebug`: success.
- `:app:assembleDebugAndroidTest`: success. The instrumentation APK was compiled but
  **not executed**; compiling is not device execution.
- Debug APK metadata: package `com.path.player`, versionCode 2, versionName 2.0.0,
  minSdk 26, targetSdk 36, ABIs `arm64-v8a` + `armeabi-v7a`, size 42,970,478 bytes
  (~41.0 MiB).
- Local debug APK SHA-256:
  `0819e6de27e55d40ec429f67b3410e4b79fec6fb79b3080f43eaf97a330a2529`.
  The CI artifact is built independently and its SHA-256 is recorded below.
- No physical device or emulator was available. Runtime ASR, notifications, foreground
  service behavior, cancellation/resume and the UI were **not** device-QA'd.

Artifacts produced locally (not committed):

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` (instrumentation)

## 9. Downloadable artifact

The GitHub Actions workflow `.github/workflows/android-ci.yml` runs on pushes and pull
requests for `openhands/**` branches. It runs the unit tests, lint, instrumentation
compile, `assembleDebug`, writes `app-debug.apk.sha256`, and uploads the APK and checksum
as the artifact `os-player-2.0.0-debug-apk` with 90-day retention.

The verified run URL, artifact URL and SHA-256 are recorded in the pull request and in
the final delivery message. GitHub Actions artifacts require a signed-in GitHub session
to download. No GitHub Release is created.

### 9.1 Signing and update compatibility

The APK is **debug-signed**. GitHub Actions creates a fresh Android debug keystore for
each run, so APKs from different CI runs have different signing certificates and are not
update-compatible with each other. The CI APK also may not upgrade a release-signed OS 1.0
install. Before uninstalling an older build, export a backup from **Studio → پشتیبان و
بازیابی**. After installing this APK, restore the backup and re-import the Vosk model
(models are not included in backups). A stable release keystore was not added because
that requires an explicit key/secret decision.

## 10. QA checklist

- [ ] Fresh install works; if upgrading in place, confirm the signing key matches.
- [ ] If the signing key differs, export a backup, uninstall, install, restore, and confirm
      library/history/favorites.
- [ ] Studio tab opens; all hub cards navigate and back returns to the hub.
- [ ] Download a Vosk ZIP, verify its SHA-256 externally, import it, and confirm the
      displayed installed size and extracted-tree SHA-256.
- [ ] Cancel a model import halfway and confirm the partial private copy is deleted.
- [ ] Try an unsupported GGML file and confirm the UI reports “unsupported”, not ready.
- [ ] Select a short English video and generate subtitles; confirm progress, word count,
      notification, and that the transcript opens in Subtitle Studio.
- [ ] Background the app during transcription and confirm the service continues.
- [ ] Cancel, then resume; confirm the resumed text does not duplicate the saved prefix.
- [ ] Start over and confirm the checkpoint is removed.
- [ ] Export SRT/VTT and attach the subtitle to the player.
- [ ] Repeat with the Persian model on Persian audio and record actual accuracy.
- [ ] Enable airplane mode after model import and confirm transcription still works.
- [ ] Deny the Android 13+ notification permission and confirm the service still runs.
- [ ] On Android 15+, verify the six-hour `dataSync` timeout leaves a resumable checkpoint.
- [ ] On a 16 KB page-size device, verify the Vosk runtime loads; the `arm64-v8a` library
      is 16 KB-aligned, but a real-device check is still required. If it fails, the UI must
      report “runtime missing” rather than claiming readiness.
- [ ] Verify no regression in OS 1.0 playback, subtitles, PiP, audio effects and backup.

## 11. Known limitations and risks

- **No device QA was performed.** The pipeline compiles and the pure Kotlin pieces are
  unit-tested, but real MediaCodec behavior, Vosk native loading, notification behavior
  and resume correctness on a phone still need physical-device verification.
- **Small-model accuracy.** Vosk small models are fast and offline but have moderate
  accuracy, weak punctuation/casing, and no speaker diarization or language identification.
  Persian and noisy audio are harder. Do not treat the output as a perfect transcript.
- **Native ABI coverage.** The APK ships `arm64-v8a` and `armeabi-v7a` only. In Vosk
  0.3.75 and JNA 5.18.1, the `arm64-v8a` `libvosk.so` and `libjnidispatch.so` are
  16 KB-aligned (verified with `readelf`), so they are suitable for Android 15+
  16 KB-page devices. The app still probes the runtime and reports “runtime missing” if the
  library cannot load. x86/x86_64 emulators are not supported by this APK.
- **Six-hour foreground limit.** Android 15 limits `dataSync` foreground services to six
  hours per 24 hours. Very long jobs may stop at the limit; the checkpoint allows resume.
- **Resume boundary.** A word that straddles the checkpoint boundary can be dropped or
  re-recognized differently. The overlap is 1.5 s.
- **Manual model management.** There is no in-app download manager, resumable download,
  automatic update or vendor-signature verification. Users must download from the official
  page and verify the archive themselves.
- **No translation.** No offline translation engine is bundled. The translation card is
  explicitly disabled and never produces simulated output.
- **No diarization, language ID, VAD or cloud fallback.** These remain future work.
- **Playback contention and battery.** ASR runs in a foreground service with a partial
  wake lock and does not currently pause for active playback. On low-end devices it may
  compete with playback, and battery use is higher during a job. The user can cancel.
- **APK size.** The APK is about 43 MB because it contains Vosk and JNA native libraries
  for two ARM ABIs. Models are not bundled.
- **Private Vault and casting** remain deferred; no insecure or fake implementation was
  added.

## 12. Migration compatibility

- Existing OS 1.0 SharedPreferences keys, history, playlists and favorites are read unchanged.
- New data uses separate keys and private files; no OS 1.0 key is renamed or deleted.
- The model manifest schema is extended with `format` and `languageTag`. Entries written by
  the previous OS 2.0 build default to `SINGLE_FILE` and remain visible as incompatible
  instead of being deleted.
- Existing transcripts remain valid. New offline transcripts use the existing
  `VideoTranscript` format with `TranscriptSource.LOCAL_ASR`.
- Backup schema 1 is accepted; unknown/future schema versions are rejected before writing.
- The application ID is unchanged. An in-place upgrade requires the **same signing key**
  as the installed build. The CI debug APK uses a per-run debug key, so it may not upgrade
  a release-signed OS 1.0 install or an APK from another CI run. In that case, export a
  backup, uninstall, install, restore, and re-import the Vosk model. A production in-place
  upgrade needs a stable release keystore, which this debug delivery does not add.
