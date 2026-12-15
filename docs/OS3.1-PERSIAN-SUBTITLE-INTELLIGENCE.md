# OS 3.1 — Persian Subtitle Intelligence

**Status:** implemented on `openhands/os-3.1-persian-subtitle-intelligence-retry-20261214`
**Base:** `openhands/os-3.0-effortless-experience-20261214` at `ec5c5f51edaffe661ed37b4150ee56bbf9a893ca`
**App version:** `3.1.0` (code `6`)
**Scope:** offline speech-to-subtitle quality, language/model safety, Persian text handling,
cue timing, Studio workflow, player attachment, and reproducible Persian WER/CER evaluation.

This document separates what is implemented and tested from what remains device-unverified.
It does not claim cloud processing, translation, diarization, or Whisper inference.

---

## 1. Engine support matrix

| Engine | Status in this build | License | Native library | Inference |
|---|---|---|---|---|
| Vosk | Available when `VoskRuntime` loads | Apache-2.0 | Bundled via `com.alphacephei:vosk-android` | Real, offline |
| whisper.cpp | Experimental / unavailable | MIT (upstream) | Not bundled | Not shipped |

The single source of truth is `studio/asr/AsrEngine.kt` (`AsrEngineRegistry`). The UI reads
`canRunInference`; it never hard-codes a "ready" label.

### 1.1 Vosk runtime and model selection

- Vosk is the only engine that runs inference. The existing offline path is preserved.
- Models are the official HTTPS ZIPs declared in `studio/ModelCatalog.kt`:
  - `vosk-model-small-fa-0.42.zip` — Persian, `fa-IR`, archive ≈ 53 MB, installed ≈ 101 MB.
  - `vosk-model-small-en-us-0.15.zip` — English (US), `en-US`, archive ≈ 41 MB, installed ≈ 71 MB.
- Downloads are opt-in. No model is bundled in the APK.
- The installed model is a directory, validated by `studio/asr/VoskModelArchive.kt`.
- `VoskRuntime.isAvailable()` is the real native-load check. If it fails, the UI reports
  "در دسترس نیست" and the service refuses to start instead of failing silently.
- Vosk performs speech-to-text only. No screen or document claims translation.

### 1.2 Persian/English mismatch prevention

`studio/asr/AsrLanguagePolicy.kt` is applied in two places:

1. **Before inference** — `TranscriptionService.handleStart` and `AutoSubtitlePanel` call
   `checkModel(requestedLanguageTag, installedModel, definition)`. A Persian request against an
   English model (or the reverse) is rejected with an explicit reason. When neither the installed
   model nor the catalog declares a language, the model is rejected as unknown. Older installs
   without a persisted tag fall back to the catalog definition. The service receives the language
   tag from `MainActivity`, so the guard does not depend on the UI alone.
2. **After inference** — `detectScriptMismatch` compares the dominant script of the recognized
   text with the model language. A Latin result from a Persian model (or Persian/Arabic from an
   English model) produces a visible warning. This is a warning, not a silent rewrite or a
   language guess from a single word.

The model's declared `languageTag` is stored with the transcript and subtitle attachment
(`fa-IR`, `en-US`, or `und` when genuinely unknown). Media3 receives that tag, not a hard-coded
Persian value.

### 1.3 Whisper.cpp investigation and exact blocker

Whisper.cpp was investigated as a second real engine. It is **not implemented as inference** in
this repository, and the UI says so.

Blockers found:

- No NDK/CMake native target, no vendored `whisper.cpp`/`ggml` sources, and no prebuilt
  `arm64-v8a` / `armeabi-v7a` libraries exist in the repository or the APK.
- No GGML model is shipped. Model sizes are material: tiny ≈ 75 MiB, base ≈ 142 MiB,
  small ≈ 466 MiB, medium ≈ 1.5 GiB; inference RAM starts around 273 MB. Adding one would
  materially change APK/download size and low-RAM behavior.
- The default environment has no emulator or `/dev/kvm`, so native inference could not be
  exercised on a device. Shipping an unexercised native path would be a false claim.
- Model redistribution and license notices would need a separate product decision even though
  upstream code is MIT.

Integration boundary that is real and testable today:

- `studio/asr/WhisperGgmlModelProbe.kt` reads the first 16 bytes of a GGML/GGUF file and
  recognises the legacy whisper.cpp magic (`0x67676d6c`, on disk `6c 6d 67 67`), the older
  `ggmf`/`ggjt` variants, and GGUF. It also reads `n_vocab`, `n_audio_ctx`, `n_audio_state`.
  It never runs inference and never reports a model as runnable.
- `AsrEngineRegistry` reports `WHISPER_CPP` as `EXPERIMENTAL_UNAVAILABLE` with the blocker text.
- A future implementation should add a `SpeechToTextProvider` implementation, a native build
  target, model installation/validation, and device tests behind this boundary. Until then the
  Whisper chip opens an explanation and does not start a job.

---

## 2. Persian transcription handling

`studio/asr/PersianTextNormalizer.kt` is deterministic and meaning-preserving:

- Arabic letter forms → Persian forms (`ي`→`ی`, `ك`→`ک`, `ة`→`ه`, `أ`/`إ`→`ا`, `ى`→`ی`).
- Optional diacritics (`U+064B..U+0652`, `U+0670`) and tatweel (`U+0640`) removed.
- Arabic-Indic digits → Persian digits; Arabic decimal/thousands separators → `.`/`,`.
- Bidi control marks, zero-width space/joiner/no-break space removed.
- Whitespace collapsed; spaces around ZWNJ tidied; repeated sentence punctuation collapsed;
  spaces before `،؛؟!.,:;»)]}` and after `«([{` tidied.
- Words are never added, removed, reordered, or "corrected" into different words. If a word
  normalizes to blank, the raw form is kept.

Raw output is preserved separately:

- `AsrWord` keeps the engine text and confidence.
- `SubtitleCue` is built from word timings.
- `TranscriptionResult.rawCues` keeps the un-normalized cue text.
- `TranscriptCue.rawText` and `TranscriptCue.confidence` persist the engine values through
  Studio edits, JSON storage, and backup round-trips.
- `TranscriptionResult.normalizationChanges` records which transformations actually occurred.

Uncertainty is represented honestly:

- Word confidence comes from Vosk's `conf` field. Cue confidence is the mean of its words;
  minimum word confidence is also retained for low-confidence marking.
- `TranscriptCue.isLowConfidence` drives the Studio badge. Confidence is nullable end-to-end:
  when Vosk omits `conf`, the word, cue, checkpoint and transcript keep it as unknown instead
  of inventing a value.
- Warnings are shown for script mismatch, low-confidence cues, and normalization changes.
- `TranscriptProvenance.merge` keeps raw text and confidence across timing-only edits (offset
  shift, end trim). Editing a cue's text drops its stale raw/confidence values. The helper is
  unit-tested for timing shifts, text edits, and structural inserts.

---

## 3. Cue segmentation and timing

`studio/asr/AsrCore.kt` (`AsrCueBuilder`) groups timed words using only real decoder/Vosk
timestamps:

- Split on a pause greater than `MAX_GAP_MS` (900 ms).
- Split after sentence punctuation (`.`, `!`, `?`, `؟`, `。`).
- Enforce `MAX_CUE_DURATION_MS` (7 s) and `MAX_CUE_CHARACTERS` (84).
- Enforce a minimum readable duration (600 ms in the Vosk provider), clamped so a cue never
  overlaps the next cue.
- Optionally extend a cue into a short following silence (400 ms in the Vosk provider), but
  never past the next cue's start.
- Preserve word timing; no cue invents time or text.
- Cap the number of cues and words to bound memory on long files.

Audio decode audit (`studio/asr/AudioPcmDecoder.kt`):

- `MediaExtractor` selects the first audio track; `MediaCodec` decodes it.
- Output is downmixed to mono and resampled to 16 kHz with a streaming 4th-order Butterworth
  low-pass + linear interpolation (`StreamingMonoResampler`).
- Input and output sample rates/channels are validated (`4 kHz..384 kHz`, `1..8` channels).
- PCM 8/16/24/32-bit and float encodings are handled.
- Streaming: no full-file PCM buffer and no temporary audio file. Memory is bounded by codec
  chunk size, the word cap (200,000), and the cue cap (50,000).
- Cancellation checks the coroutine on every codec loop; `finally` stops/releases codec and
  extractor.
- Idle codec and no-output cases raise a user-facing error instead of hanging.
- Resume seeks to the previous sync point, keeps absolute PTS, and drops re-recognized words
  that begin before the last saved word.

Existing JVM tests cover downmix, float/8-bit PCM, 48k→16k and 16k resampling, cue splitting,
duration/character limits, checkpoint round-trip, resume overlap, and request validation. No
evidenced decoder defect was found beyond cue readability/timing, which was fixed and tested.

---

## 4. Subtitle Studio workflow

`ui/studio/AutoSubtitlePanel.kt` and `ui/studio/SubtitleStudioScreen.kt` provide:

- Engine choice: Vosk (available/unavailable) and Whisper.cpp (experimental explanation).
- Model/language choice: chips show the language display name (`فارسی`, `انگلیسی (آمریکا)`) and
  installed state. The model carries its `languageTag`. The initial selection prefers an
  installed Persian model, then a Persian catalog model, so the Persian workflow is one tap.
- Offline transcription with progress, cancel, retry/resume from checkpoint, and a warning when
  the model language and script disagree.
- Cue inspection and editing: text, start/end, insert, delete, merge/split where supported,
  timing offset, low-confidence and raw-engine-text display.
- Replay: each cue and chapter has a jump control that seeks the player to its start.
- Export: valid SRT and VTT through `SubtitleStudioEditor`.
- Attach/select: "ذخیره و اتصال به همین ویدیو" writes the subtitle to private storage and binds
  it to the media URI. Previous revisions are retained and can be restored.
- Persistence: cues, edits, raw text, confidence, provider/model provenance and language tag are
  saved in `StudioStore`; the attachment index is persisted in SharedPreferences. Both survive
  process death and app restart.
- Unsupported actions are not shown: no translation, no cloud upload, no diarization, no
  Whisper "run" button.

---

## 5. Player attachment and persistence

The generated subtitle is attached to the actual Media3 item, not only listed in Studio:

1. `TranscriptionService` saves the transcript to `StudioStore` and writes a durable SRT to
   `SubtitleAttachmentStore` with `languageTag = result.languageTag`. It also clears the
   per-media "subtitles disabled" flag.
2. `MainActivity.attachGeneratedSubtitle(mediaUri)` reads the transcript/attachment and calls
   `startPlayback(..., subtitleUri = attached.toUri(), subtitleSource = attached.descriptor(),
   forceSubtitleVisible = true, attachStoredSubtitle = false)` when the player is on the same
   media. A `LaunchedEffect` observes `TranscriptionService.state` and invokes this on
   `Completed`. Both `AutoSubtitlePanel` and `AiStudioScreen` keep the `Completed` state
   observable so the player collector can attach the new subtitle. The dedupe key includes a
   completion timestamp, so a retry that produces the same cue count is still attached.
3. `MainActivity.startPlayback` builds `MediaItem.SubtitleConfiguration` with the real MIME type
   and `languageTag`, and sets it on the `MediaItem`. Queue items also receive their stored
   subtitle configuration.
4. `onMediaItemTransition` and the initial media observer load `storedSubtitleFor(uri)` and set
   `pendingSubtitleAutoSelect`; the text track is enabled unless the user explicitly disabled it.
5. `subtitleConfigurationFor` uses `attached.languageTag.ifBlank { "und" }`, so a genuinely
   unknown language is not mislabeled as Persian.

Verified from code and unit tests: attachment store round-trip, language tag persistence,
version retention, and SRT content/timing. Not device-verified: actual Media3 rendering,
track-selection timing, and codec behavior on a physical device (no emulator/KVM here).

---

## 6. Persian WER/CER evaluation

`studio/asr/PersianWerEvaluator.kt` is a real, repeatable evaluator. It does not generate
references and does not claim accuracy without a corpus.

- Both reference and hypothesis are normalized with the same `PersianTextNormalizer`.
- Word tokenization strips surrounding punctuation; character scoring keeps letters, digits and
  ZWNJ.
- Levenshtein alignment reports substitutions, deletions, insertions, WER and CER.
- `evaluateCorpus` aggregates totals over utterances.
- `PersianWerCorpus.parseTsv` reads a local UTF-8 file:
  - `reference<TAB>hypothesis`
  - `id<TAB>reference<TAB>hypothesis`
  - blank lines and `#` comments are ignored.
- Subtitle Studio exposes the evaluator directly: "ارزیابی دقت فارسی (WER/CER)" imports a
  local TSV (2 MB cap), shows WER/CER and reference totals, and states that the numbers apply
  only to the imported reference. Nothing is uploaded.
- Exact alignment is capped at 2,000 tokens/characters per utterance so a pathological line
  fails with a clear message instead of exhausting memory. Split long transcripts into lines.
- The corpus is user-provided and stays on device. A legally usable hand-authored corpus can be
  checked in as a small fixture; do not check in copyrighted transcripts.

Run the evaluator test:

```bash
./gradlew --no-daemon testDebugUnitTest --tests 'com.path.player.studio.asr.PersianWerEvaluatorTest'
```

Actual self-check output from the 3-utterance hand-authored fixture (not a product accuracy
claim):

```text
Persian evaluation self-check: utterances=3 | WER=0.4000 (2/5: S=1 D=0 I=1) | CER=0.4167 (5/12: S=1 D=0 I=4)
```

To evaluate a real model, export a local TSV of reference/hypothesis pairs produced from the
same audio and run the evaluator on it. Report the corpus size, language, model ID, and the
exact command with the result.

---

## 7. Verification evidence

Environment: JDK 17, Android SDK build-tools 35, Gradle 8.13, no emulator/KVM.

Commands run on this branch:

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home

./gradlew --no-daemon testDebugUnitTest
./gradlew --no-daemon test testDebugUnitTest :app:lintDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

Results are recorded in section 8 after the final run. Debug APK:
`app/build/outputs/apk/debug/app-debug.apk`. Release APK (unsigned or signing-config dependent):
`app/build/outputs/apk/release/app-release-unsigned.apk` or the signed variant produced by the
existing Gradle signing configuration.

---

## 8. Final verification record

Final command:

```bash
./gradlew --no-daemon testDebugUnitTest :app:lintDebug :app:assembleDebug \
  :app:assembleRelease :app:assembleDebugAndroidTest
```

Result: **BUILD SUCCESSFUL in 2m 27s** (144 actionable tasks).

| Check | Result |
|---|---|
| `:app:testDebugUnitTest` | PASS — 485 tests, 0 failures, 0 errors, 0 skipped |
| `:app:testReleaseUnitTest` / `:app:test` | PASS — 485 tests, 0 failures |
| `:core:*` and `:platform:execution` JVM tests | PASS — 35 tests, 0 failures |
| `:app:lintDebug` | 0 errors, 60 warnings, 7 hints |
| `:app:assembleDebug` | PASS |
| `:app:assembleRelease` | PASS |
| `:app:assembleDebugAndroidTest` | PASS |

Artifacts (SHA-256):

```text
e564c3041c8c43123187db407a87e19441ec2498c6269ad8c6debef88ec97147  app/build/outputs/apk/debug/app-debug.apk (43,429,402 bytes)
3c85906d2ee8b7882fdc74fa303a6b43e0f53fa27f6726450a4cce1bcc5d512c  app/build/outputs/apk/release/app-release-unsigned.apk (35,602,485 bytes)
15520ca0e80ef9cf13737535665fdbd7c126869ffbe86c5d06d303814804bc0c  app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk (1,025,720 bytes)
```

The release APK is unsigned because this repository has no release signing configuration in
the checked-in build. Lint warnings are existing deprecation/KTX hints plus Compose/Media3
advisories; there are no lint errors. Android test sources compile and package, but no
instrumentation test was executed because there is no emulator/device (`/dev/kvm` absent).

---

## 9. Limitations and device-unverified behavior

- No emulator or `/dev/kvm`; UI rendering, Media3 subtitle rendering, track selection, codec
  behavior, and long-file thermal/RAM behavior are not device-verified.
- Vosk small models are approximate; the app does not promise a specific WER.
- Persian normalization is orthographic only. It does not correct misrecognized words.
- No translation, language identification beyond the model tag, diarization, VAD, or cloud
  processing.
- Whisper.cpp is not runnable in this build; only its model-header boundary and truthful
  unavailable state exist.
- Confidence is only as good as the engine's reported `conf`; low-confidence badges are a
  reading aid, not a guarantee.

---

## 10. Licensing and redistribution

- Vosk Android and Vosk models: Apache-2.0. Models are downloaded from official
  `alphacephei.com` HTTPS URLs at the user's request; they are not redistributed in the APK.
- whisper.cpp upstream: MIT. No whisper.cpp/ggml binary or model is redistributed in this build.
- The app's own code remains under the repository's existing license.
- Any future model or native library addition must include its license text, source URL,
  checksum, and redistribution decision.

---

## 11. Key files

| Area | Files |
|---|---|
| Engine registry / Whisper boundary | `studio/asr/AsrEngine.kt`, `studio/asr/WhisperGgmlModelProbe.kt` |
| Language policy | `studio/asr/AsrLanguagePolicy.kt` |
| Persian normalization | `studio/asr/PersianTextNormalizer.kt` |
| Cue building / PCM / resampler | `studio/asr/AsrCore.kt`, `studio/asr/AudioPcmDecoder.kt` |
| Vosk provider | `studio/asr/VoskSpeechToTextProvider.kt` |
| Service / persistence | `studio/asr/TranscriptionService.kt`, `studio/StudioStore.kt`, `studio/TranscriptModels.kt` |
| Subtitle attachments | `subtitles/SubtitleAttachmentStore.kt` |
| Player integration | `MainActivity.kt` |
| Studio UI | `ui/studio/AutoSubtitlePanel.kt`, `ui/studio/SubtitleStudioScreen.kt` |
| Evaluation | `studio/asr/PersianWerEvaluator.kt` |
| Tests | `app/src/test/java/com/path/player/studio/asr/*`, `studio/TranscriptModelsTest.kt`, `subtitles/SubtitleAttachmentLanguageTest.kt` |
