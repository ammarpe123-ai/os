# OS 4.0 Final Completion — 2026-12-16

Branch: `openhands/os-4.0-final-completion-20261216`
Base: `openhands/os-4.0-aurora-ui-20261215` at `2b99c0ff325ad48dda77e260972c5474e7f6871e`
Version: `4.0.0` (`versionCode 8`)
Package: `com.path.player`
Min SDK: 26 · Compile/Target SDK: 36

This document is the delivery ledger for the final OS 4.0 completion pass. It records what is
actually implemented, what is bounded, and what is blocked. It must stay consistent with
`os4/OsFeatureCatalog.kt` and `OS4.0-CAPABILITY-MATRIX.md`.

## 1. What this pass added

### Subtitle intelligence (pillar 3)

| Feature | Status | Implementation |
|---|---|---|
| Subtitle quality report | IMPLEMENTED | `subtitles/SubtitleQuality.kt` measures overlap, long gaps, cue duration, characters per second, line length, line count, duplicate and empty text, and derives a comparative readability score. |
| Safe automatic repair | IMPLEMENTED | `subtitles/SubtitleQualityFixer.kt` removes only consecutive exact duplicates and resolves overlaps by trimming or shifting timing; ambiguous overlaps are counted and left untouched. |
| Extracted glossary | IMPLEMENTED | `subtitles/SubtitleGlossary.kt` extracts repeated words and repeated two-word phrases with real cue context. It never generates definitions or translations. |
| Pause-based speaker turns | PARTIAL | `subtitles/SpeakerTurnSegmentation.kt` splits at pauses longer than a threshold and assigns positional labels. It is explicitly **not** speaker identification. |
| Bilingual subtitle merge | IMPLEMENTED | `subtitles/SubtitleMerger.kt` merges a second SRT/VTT with an offset, keeps simultaneous bilingual rows, drops only identical duplicates, and sorts by time. |
| Subtitle Quality screen | IMPLEMENTED | `ui/studio/SubtitleQualityScreen.kt` exposes the report, filters, jump-to-cue, glossary, turns, safe fixes and merge. All labels are Persian and RTL-safe. |

Tests: `app/src/test/java/com/path/player/subtitles/*`.

### Lexical search upgrade (pillar 4)

`studio/SemanticTranscriptSearch.kt` now ranks with Okapi BM25 and a bounded one-edit or shared
prefix tolerance (minimum four characters) for Persian spelling variants. The UI says
"رتبه‌بندی واژگانی" and explicitly says no vector model ships. This is not semantic embedding
search.

### Media Studio export (pillar 6)

`services/MediaTrimExporter.kt` performs a real lossless remux with `MediaExtractor` and
`MediaMuxer`:

- video + audio trim, or audio-only export;
- start snaps to the previous keyframe (reported to the user);
- rotation metadata is carried over;
- encrypted samples are rejected;
- unsupported codec/container combinations fail with a clear message and no output file;
- output is written to app cache first, then saved through `CreateDocument` only when the user
  chooses a destination.

`studio/MediaExportPlan.kt` validates the range (minimum 500 ms, maximum 6 hours) and is unit
tested. `ui/studio/MediaExportScreen.kt` is the operator UI.

No transcoder is included. Format/codec conversion remains unavailable.

### Android TV foundation (pillar 10)

`AndroidManifest.xml` declares optional leanback and touchscreen features, a TV banner, and a
`LEANBACK_LAUNCHER` entry. `res/drawable/tv_banner.xml` is the banner. D-pad focus and TV layout
QA still need a real TV device.

## 1.1 Architecture placement

- `subtitles/` remains pure Kotlin: quality, glossary, turns, merge and fixes have no Android
  dependencies and are unit-tested on the JVM.
- `studio/MediaExportPlan.kt` is a pure range/format policy object; `services/MediaTrimExporter.kt`
  is the only Android media I/O layer; it returns an `ExportResult` and raises `IOException` with a clear Persian message when the source cannot be remuxed. The Compose screen calls it
  from `Dispatchers.IO` and saves through `CreateDocument`, so the UI owns no file handles.
- `ui/studio/SubtitleQualityScreen.kt` and `ui/studio/MediaExportScreen.kt` are callback-driven.
  Transcript mutation still goes through the existing Studio store and `VideoTranscript`; no
  second source of truth was introduced.
- `os4/OsFeatureCatalog.kt` stays the single status source rendered by `CapabilityMatrixScreen`.
  The completion ledger and capability matrix mirror it.
- No dependency was added. No storage schema changed; new state is derived on demand, so existing
  libraries, vault entries, transcripts and preferences remain compatible.

## 2. Remaining-work matrix

Status legend: IMPLEMENTED, PARTIAL (real but bounded), EXPERIMENTAL, PLANNED, UNAVAILABLE.

| Pillar | Implemented / bounded | Remaining |
|---|---|---|
| 1 Playback | Media3 playback, decoder fallback, 0.25×–4× speed, gestures, resize, orientation, PiP, background audio, lock, tracks, internal/external subtitles, subtitle delay, resume, Smart Timeline, probed codec/HDR report | HDR tone-mapping UI; device QA for frame step, PiP and background audio |
| 2 Library | MediaStore + SAF + folder scan, incremental scan, categories/collections/favorites/watchlist/history, duplicates, sort/filter/search, batch actions, hidden/invalid detection, playlists, local metadata/thumbnails, Smart Resume | Online poster/metadata service is not shipped; physical large-library QA |
| 3 AI & subtitles | Vosk ASR (opt-in models), audio decode/downmix, Persian normalization, WER/CER, editor, SRT/VTT, versioning, **quality/glossary/turns/merge/fixes** | Real diarization, real translation, Whisper.cpp, device ASR QA |
| 4 Assistant | Grounded transcript Q&A, extractive summary/chapters, deterministic quizzes/flashcards, BM25 lexical search with typo tolerance | Embedding semantic search, frame/audio understanding |
| 5 UX | AURORA dark/light/system, accents, density, Simple/Advanced/Professional, RTL Persian, accessibility, onboarding, responsive layout | Device accessibility sweep; TV focus |
| 6 Studio | Subtitle Studio, Audio Studio, inspector, metadata, thumbnails, audio extraction, **lossless trim/audio export** | Real codec/container transcoding |
| 7 Adaptive | Movie/Series/Learning/Custom, sleep timer, subtitle-size suggestions, continue watching, opt-out toggles | More per-type heuristics only with measured data |
| 8 Security | Vault AES-256-GCM + Keystore, app lock via Keyguard, data clearing, local-first, truthful labels | Physical vault playback QA; no recovery after Keystore loss |
| 9 Performance | API 26–36, coroutine lifecycle, additive preferences, unit/lint/build gates | Low-end/flagship physical QA, macrobenchmarks, leak profiling |
| 10 Ecosystem | Backup/restore, migration, model center, **TV leanback foundation**, SAF network providers | Second-device control, plugin API, automatic cloud sync |

## 3. Blocked / experimental items and the next technical step

| Item | Status | Exact reason | Next technical step |
|---|---|---|---|
| Real subtitle translation | UNAVAILABLE | No translation engine or model is in the APK. Claiming offline translation would be false. | Integrate a licensed on-device model (for example a quantized multilingual encoder-decoder) with ABI split, size budget and WER/COMET evaluation, or a consent-gated remote provider. |
| Embedding semantic search | UNAVAILABLE | No sentence-embedding model or tokenizer ships; BM25 is lexical. | Ship a small multilingual encoder via ONNX Runtime Mobile, measure size/latency on API 26, and keep BM25 as fallback. |
| Speaker diarization (identity) | UNAVAILABLE | No speaker-embedding model. Pause-based turns are not identity. | Add a licensed speaker-embedding model and clustering, then evaluate DER on Persian audio. |
| Video understanding / visual Q&A | UNAVAILABLE | No multimodal model. | Needs a vision-language model and a device that can run it; otherwise keep answers transcript-grounded. |
| Whisper.cpp ASR | EXPERIMENTAL / UNAVAILABLE | No NDK target, GGML binary or device validation. | Add a pinned NDK build, verify license/ABI/size, then device accuracy tests. |
| Codec/container conversion | UNAVAILABLE | No transcoder; export is remux-only. | Build a MediaCodec transcode pipeline (decode → encode → mux) and validate on low-end devices, or adopt a licensed FFmpeg build. |
| HDR tone mapping | UNAVAILABLE | Capability is reported, but no tone-mapping effect is wired. | Add a Media3 video effect and test on HDR and SDR displays. |
| Second-device control | PLANNED | No pairing protocol, local server or second device. | Define a local pairing protocol, authenticate sessions, and test on two devices. |
| Plugin API | PLANNED | No versioned contract or signature model. | Define a versioned extension contract, signature verification and sandbox rules. |
| Automatic settings sync | PLANNED | Needs a backend and credentials; backup/restore exists instead. | Add an opt-in sync service with explicit consent and conflict handling. |
| Android TV focus QA | PARTIAL | Manifest/banner exist; no TV device in this environment. | Run D-pad focus traversal, overscan and playback QA on a TV/emulator with leanback. |
| Physical-device QA | BLOCKED BY ENVIRONMENT | No emulator (`/dev/kvm` absent) and no device. | Install the debug APK on API 26 and a modern flagship; run the checklist below. |

## 4. Verification

Environment: JDK 17, Android SDK build-tools 35, Gradle 8.13, no emulator (`/dev/kvm` absent).

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon test testDebugUnitTest lintDebug \
  :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

Result: **BUILD SUCCESSFUL**.

| Check | Result |
|---|---|
| App JVM unit tests, debug | 633 tests, 0 failures, 0 errors, 0 skipped |
| App JVM unit tests, release | 633 tests, 0 failures, 0 errors, 0 skipped |
| Module JVM tests (`core:*`) | 35 tests, 0 failures, 0 errors, 0 skipped |
| `lintDebug` | 0 errors, 69 warnings, 7 hints |
| `assembleDebug` | OK |
| `assembleRelease` | OK (unsigned; then aligned and signed with the debug key for installability) |
| `assembleDebugAndroidTest` | OK, compiled-only (no emulator) |

The 69 lint warnings are the pre-existing baseline: dependency/version notices (dependencies are
intentionally pinned), `UseKtx` suggestions, `InlinedApi` constants that are guarded by runtime
capability checks, the exported transcription service, backup/data-extraction rules, missing
ChromeOS x86_64, and storage allocation advice. This pass added no new lint warnings. The TV
banner is intentionally 320×180 per Android TV guidance and suppresses `VectorRaster`.

GitHub Actions Android CI passed for the same code commit on both the push and pull-request
runs (`49670051092` and `49670063249`).

## 4.1 APK metadata

| Artifact | Package | Version | Min / Target | ABIs | Size | Signing | SHA-256 |
|---|---|---|---|---|---|---|---|
| `app-debug.apk` | `com.path.player` | 4.0.0 (8) | 26 / 36 | arm64-v8a, armeabi-v7a | 44,427,562 B | Android debug key | `0744e7d8ae7e008c00ae2e3d5785fcc0d9c7deb50296f7a93deb57bc57c4a8e9` |
| `app-release-debugsigned.apk` | `com.path.player` | 4.0.0 (8) | 26 / 36 | arm64-v8a, armeabi-v7a | 35,895,514 B | Android debug key (not a production key) | `17c14a4b40db291d92e735523b559351de360c85bd47f5723f2323922af68281` |

`app-release-unsigned.apk` (35,866,011 B, SHA-256 `b8e00059d5f471b4f5e25c1d4e2140ae79045c28cfca3c96fe180af50b5cddd8`) is the unsigned release build. The debug-signed release
is installable but must not be published as a production release; a real upload key is required.
Debug and release APKs were built from the same code tree as this document.

## 5. Build and install

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon test testDebugUnitTest lintDebug \
  :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

Install the debug-signed APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release output is unsigned unless a signing config is supplied. The debug APK is signed with
the standard Android debug key and is installable.

## 6. QA checklist (device)

1. Fresh install, launch, confirm Persian RTL and no crash.
2. Grant media permission, scan a folder through SAF, confirm videos and thumbnails.
3. Play a large file, seek, change speed, resize, PiP, background audio, lock.
4. Import SRT and VTT, adjust subtitle delay, confirm tracks and attachment history.
5. Open Studio → کیفیت زیرنویس: select a transcript, inspect issues, jump to cues, inspect
   glossary and turns, apply duplicate/overlap fixes, merge a second subtitle.
6. Open Studio → برش و خروجی رسانه: trim a clip, play the output, save it, verify duration and
   A/V sync; try an unsupported codec and confirm the error is clear.
7. Open Studio → گنجینهٔ خصوصی: import, play, lock/unlock, confirm wrong credentials fail.
8. Enable app lock, background the app past the timeout, confirm relock; rotate and confirm the
   session is preserved.
9. Run a low-storage and large-library scenario; confirm no ANR and resumable playback.
10. On a TV device: launch from leanback, traverse with D-pad, confirm focus visibility.

## 7. Known limitations

- The trim start snaps to the previous keyframe; the UI reports the real start.
- Remux succeeds only when source codecs can be stored in MP4.
- Pause-based turns are not diarization.
- Search is lexical; it does not understand paraphrases.
- The release APK is unsigned in this environment.
- No emulator or physical device was available, so instrumentation and device QA are
  compiled-only unless stated otherwise.
