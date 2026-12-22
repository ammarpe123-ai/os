# OS 5.1 — Unit ENGINES audit & remediation

- **Unit:** ENGINES (advanced engines)
- **Branch:** `audit/os51-unit-engines`
- **Source branch (verified):** `openhands/os-4.0-advanced-engines-ecosystem-20261216`
- **Base / verified HEAD:** `2a944861ca6dd6c93564a876df40b81e35f8896b`
- **Date:** 2026-12-22
- **Final code/test commit SHA:** `fa2a927fb44578b24a4c4ee5fb969284fa75e3be`

## Scope

Transcoding / MediaCodec / HDR, audio extraction & decoding, ONNX embeddings / vector math /
model lifecycle, vision Q&A / frame sampling / OCR, diarization / speaker clustering, model
installation and cancellation / resource bounds. Subtitle parsing and ASR were inspected only
to understand call paths and were not modified.

## Result

5 confirmed, reproducible defects were fixed, each with a regression test. No device or
emulator was available (`/dev/kvm` absent); device-dependent paths are compiled and
unit-tested but **not device-verified**. This is not a claim that the engines are bug-free.

## Verification (exact commands and results)

Environment:

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
```

Targeted regression run:

```bash
./gradlew --no-daemon :app:testDebugUnitTest \
  --tests 'com.path.player.studio.vision.*' \
  --tests 'com.path.player.studio.embedding.*' \
  --tests 'com.path.player.subtitles.diarization.*' \
  --tests 'com.path.player.studio.ModelInstallTest'
# BUILD SUCCESSFUL in 27s
```

Full gate:

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug \
  :app:compileDebugAndroidTestKotlin :app:assembleDebug
# BUILD SUCCESSFUL in 4m 42s
```

- `:app:testDebugUnitTest` — **1206 tests, 0 failures, 0 errors, 0 skipped**.
- `:app:lintDebug` — **0 errors** (108 warnings/informational issues).
- `:app:compileDebugAndroidTestKotlin` — success.
- `:app:assembleDebug` — success; `app/build/outputs/apk/debug/app-debug.apk`, SHA-256
  `8cd1861343255513cf102aabec38277f5ce9702b75d4195a57a2192b06f07681`.

## Confirmed defects and fixes

### ENG-01 — Vision Q&A cited a frame for an unrelated label that only *ends* with the keyword

- **Severity:** medium (wrong, confidently cited answer).
- **Area:** `studio/vision/VisionGrounding.kt`.
- **Reproduction:** `VisionGrounding.answer("car", [FrameAnnotation(1000, [VisionLabel("scar", 0.9f)])])`
  returned `matched=true` and cited frame `1000`.
- **Root cause:** the partial-label branch accepted `text.endsWith(keyword)` as well as
  `text.startsWith(keyword)`. The comment explicitly says “not arbitrary prefixes”, but
  `endsWith` is exactly the arbitrary-prefix case (`scar` → `car`).
- **Fix:** only accept a label that *extends* the keyword (Persian plural/derivational
  suffix, e.g. `ماشینها` → `ماشین`); reject arbitrary prefixes.
- **Test:** `VisionGroundingTest.an unrelated label that merely ends with the keyword is not cited`;
  existing `persian plural labels still match their stem` still passes.

### ENG-02 — `EmbeddingIndex.load` threw `IllegalArgumentException` for a readable-but-corrupt file

- **Severity:** low/medium (callers that handle `IOException` crash on corrupt data).
- **Area:** `studio/embedding/EmbeddingIndex.kt`.
- **Reproduction:** a file with the correct magic/version/model/dimension/count header but a
  negative `cueIndex` made `load` throw `IllegalArgumentException` (“Cue index must not be
  negative.”) instead of `IOException`.
- **Root cause:** entry validation (`EmbeddingEntry` / `EmbeddingIndex` `require`) ran inside
  `load` without translation, while the method contract rejects corrupt files with `IOException`.
- **Fix:** translate `IllegalArgumentException` from entry/index validation into `IOException`
  inside `load`; real stream errors still propagate unchanged.
- **Test:** `EmbeddingIndexTest.rejects a readable header with invalid entries as an IO error`.

### ENG-03 — `EmbeddingIndex` could save an index that it refuses to load (bounds inconsistency)

- **Severity:** medium (silent data loss / unreadable cache).
- **Area:** `studio/embedding/EmbeddingIndex.kt`.
- **Reproduction:** `EmbeddingIndex.build("m", 5000, [entry with 5000 dims]).save(file)` succeeded,
  but `EmbeddingIndex.load(file)` then threw `IOException` (“invalid vector dimensions”).
  The same mismatch exists for `count * dimensions > MAX_VECTOR_VALUES`; `save` buffers the
  whole index in memory, so an unbounded index could also exhaust the heap.
- **Root cause:** `MAX_DIMENSION` / `MAX_VECTOR_VALUES` were enforced only on `load`, not in the
  `init` that `build` and `save` use.
- **Fix:** enforce `dimensions <= MAX_DIMENSION` and `entries.size * dimensions <= MAX_VECTOR_VALUES`
  in `init`, so any constructible/savable index is loadable and bounded.
- **Test:** `EmbeddingIndexTest.rejects a dimension above the supported maximum`.

### ENG-04 — Diarization reported a complete analysis when the window cap was hit exactly

- **Severity:** medium (truthfulness: user is not told the analysis was capped).
- **Area:** `subtitles/diarization/DiarizationWindowAssembler.kt`.
- **Reproduction:** `DiarizationWindowAssembler(windowSamples=1000, maxWindows=2)`
  + `pushPcm16(2000 samples)` returned `false` (stop decoding) but left `truncated == false`.
  Because `DiarizationService` stops the decoder on that `false`, the assembler never receives
  another buffer, so `Result.truncated` stays false even though more audio exists.
- **Root cause:** the end-of-buffer return used `windows.size < maxWindows` without setting the
  truncation flag; only the *next* loop iteration set it.
- **Fix:** a single `windowCapNotReached()` helper sets `truncated = true` whenever the cap is
  reached, for both the mid-buffer and exact-boundary returns.
- **Test:** `DiarizationWindowAssemblerTest.hitting the window cap exactly still reports truncation`;
  existing over-cap and short-tail tests still pass.

### ENG-05 — Model download had no byte ceiling

- **Severity:** medium (resource bound: a lying/redirected endpoint can fill storage).
- **Area:** `studio/ModelInstaller.kt` (`HttpModelArchiveSource`).
- **Reproduction:** `HttpModelArchiveSource.download` copied `inputStream` to disk until EOF with
  no cap. A chunked response (no `Content-Length`) or a body larger than the declared length is
  written without limit; the 2 GiB import/extract checks run only *after* the download.
- **Root cause:** the streaming loop trusted the server's framing and had no hard ceiling.
- **Fix:** added `MAX_DOWNLOAD_BYTES` (2 GiB) and a testable `copyBoundedDownload` helper that
  rejects an over-limit chunk *before* writing it; the download fails early when the declared
  `Content-Length` (plus any resumed prefix) already exceeds the ceiling.
- **Tests:** `ModelInstallTest.bounded copy stops at the byte ceiling instead of filling storage`,
  `bounded copy completes within the ceiling and reports the final size`,
  `bounded copy honours cancellation`.

## Audited, no confirmed defect found

- **Transcoding / HDR (pure parts).** `TranscodePlanTest` and `HdrToneMappingTest` pass. The
  dimension math, trim validation, estimator and HDR strategy table were reviewed; no
  reproducible pure defect was found. Device paths (`VideoTranscoder`, `TranscodeCapabilities`,
  `MediaTrimExporter`) require a device and were not device-verified.
- **MFCC / embedding math.** The FFT was checked against a naive DFT (impulse and a pure tone)
  and the frame-count boundaries were checked (`511→0`, `512→1`, `671→1`, `672→2`); both correct.
- **Diarization pipeline.** Two-speaker separation, silence/noise rejection, cue assignment and
  the over-cap path are covered by existing tests and still pass.
- **Model state machine / resume policy.** `ModelInstallTest` passes; cancellation and network
  failures keep the partial, corrupt archives are discarded, and insufficient storage fails
  before download.

## Residual risks (not fixed, documented honestly)

1. **Forced speaker merges are over-confident.** When `maxSpeakers` forces dissimilar clusters
   together, the leave-one-out confidence `(cosine + 1) / 2` maps cosine `0` to `0.5`, which is
   above `minConfidence = 0.45`, so dissimilar segments are labelled instead of «نامشخص».
   Changing the mapping/threshold is a behavioural decision, not a clear bug.
2. **`DiarizationEvaluator` treats reference `-1` as unmatchable.** `score(reference, reference)`
   is `0.5` when the reference itself contains `-1`. Real evaluations use known reference labels,
   so this is latent; the evaluator is test-only.
3. **`HybridTranscriptSearch.isSemantic` is capability-based.** With a semantic index but no
   query vector, `isSemantic` is true while every hit is `LEXICAL`. The engine is not wired to
   live search, so the UI cannot currently mislead; a future caller must inspect `matchedBy`.
4. **HDR decisions are only as good as the caller's probe.** `HdrStatusCard` passes
   `codecToneMapSupported = false` and relies on the default `openGlToneMapAvailable = true`;
   the UI never sets `toneMapHdrToSdr`, so the transcoder’s tone-map path is not exercised in
   the app. Device HDR QA remains pending.
5. **Rotation is not applied to transcode dimensions.** `AdvancedEnginesScreen.readMetadata`
   uses coded width/height, so a rotation-90 source is sized in coded orientation. UI-level;
   not changed here.
6. **`MediaTrimExporter` includes a sample exactly at `endUs`** (`timeUs > endUs`), a ≤1-sample
   overshoot. Lossless remux only; not worth a behavioural change.
7. **`ModelDownloadResumePolicy` is pure/tested but not used by `HttpModelArchiveSource`.**
   A complete partial that the server answers with `416` is re-downloaded from zero. This is
   inefficient, not unsafe (the archive is re-validated).
8. **No device/emulator QA.** Vault, app lock, HDR, transcoding, LAN sync, diarization and
   vision Q&A remain device-untested in this environment.

## Files changed

```
app/src/main/java/com/path/player/studio/ModelInstaller.kt
app/src/main/java/com/path/player/studio/embedding/EmbeddingIndex.kt
app/src/main/java/com/path/player/studio/vision/VisionGrounding.kt
app/src/main/java/com/path/player/subtitles/diarization/DiarizationWindowAssembler.kt
app/src/test/java/com/path/player/studio/ModelInstallTest.kt
app/src/test/java/com/path/player/studio/embedding/EmbeddingIndexTest.kt
app/src/test/java/com/path/player/studio/vision/VisionGroundingTest.kt
app/src/test/java/com/path/player/subtitles/diarization/DiarizationWindowAssemblerTest.kt
docs/OS5.1-UNIT-ENGINES.md
```

No version, package, schema, permission, dependency, signing or release-setting change.
The shared source branch, PR #11, `main` and other units' branches were not touched.
