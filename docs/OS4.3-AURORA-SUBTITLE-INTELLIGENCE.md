# OS 4.3 — AURORA Subtitle Intelligence

Status: implementation on branch `openhands/os-4.0-advanced-engines-ecosystem-20261216`.
Package `com.path.player`, `minSdk 26`, version `4.1.0` (versionCode `9`). This work does not
change package identity, storage schema, signing, or dependency versions.

## What the user gets

One visible action in Subtitle Studio (the generated subtitle is then attached in the player):

> «زیرنویس فارسی خودکار»

The flow is:

1. **Language detection** — read real evidence from the media and from a short Vosk probe.
2. **Routing** — choose the installed Vosk model whose language matches the detected source.
3. **Speech to text** — run Vosk offline on the audio track.
4. **Translation** — if the target language differs, translate each cue with ML Kit on-device.
5. **Persian formatting** — normalize Persian letters and spacing without rewriting words.
6. **Delivery** — write an SRT attachment, save the transcript, and attach it in the player.

The target language defaults to Persian (`fa`) and is stored independently from the source
language in `os_subtitle_language`. The user can turn translation off, choose another target,
or override the source language with English/Persian chips.

## Actual architecture

```
MediaStore/SAF URI
  └─ AudioTrackInspector            (real MediaExtractor track metadata)
      └─ LanguageProbePlanner       (bounded probe windows)
          └─ AudioPcmDecoder        (PCM 16 kHz mono, start offset + max duration)
              └─ VoskProbe          (real Vosk inference on probe audio)
                  └─ OnDeviceLanguageId (ML Kit language-id on probe text)
                      └─ SpokenLanguageDetector (pure evidence + hysteresis)
                          └─ LanguageRoutingPolicy (pure model/pair routing)
                              └─ TranscriptionService.executePipeline
                                  ├─ Vosk ASR (full audio, checkpointed)
                                  ├─ StudioStore.saveTranscript (source transcript)
                                  ├─ SubtitleTranslationEngine + MlKitTranslationProvider
                                  ├─ TranslatedCueAligner (one-to-one cue text)
                                  ├─ PersianSubtitleFormatter
                                  ├─ TranslationQualityGuard
                                  └─ SubtitleAttachmentStore.saveCues → player attach
```

Pure, unit-tested components:

| File | Responsibility |
| --- | --- |
| `studio/asr/SpokenLanguageDetector.kt` | Evidence aggregation, per-window decisions, hysteresis, code-switch evidence, unknown handling |
| `studio/asr/LanguageProbePlanner.kt` | Bounded, non-overlapping probe windows |
| `studio/asr/LanguageRoutingPolicy.kt` | Source→model and source→target routing, actionable failures |
| `studio/asr/PersianSubtitleFormatter.kt` | ی/ک normalization, ZWNJ, formal punctuation |
| `studio/asr/SubtitleEvaluationHarness.kt` | Reproducible WER/CER + cue readability report |
| `services/TranslatedCueAligner.kt` | Sentence/word alignment that preserves cue count and order |

Android-bound components:

| File | Responsibility |
| --- | --- |
| `studio/asr/AudioTrackInspector.kt` | Real track selection and language metadata |
| `studio/asr/AudioPcmDecoder.kt` | Media3/MediaCodec decode to 16 kHz mono PCM with offsets |
| `studio/asr/VoskProbe.kt` | Real Vosk recognition over probe PCM |
| `studio/asr/LanguageDetectionCoordinator.kt` | Runs probes, collects evidence, returns a decision |
| `studio/asr/TranscriptionService.kt` | Foreground pipeline, stages, checkpoint, translation, delivery |
| `services/OnDeviceLanguageId.kt` | ML Kit language-id wrapper |
| `services/MlKitTranslationProvider.kt` | On-device translation, batching, quality guard |

## Language detection

Evidence sources, in order of reliability:

1. **Container audio language tag** (`MediaFormat.KEY_LANGUAGE`) — a strong prior.
2. **Vosk probe model tag** — the model that produced the probe text.
3. **ML Kit language-id** on the probe text — only when enough characters were recognized.
4. **Script/model-fit checks** — weak supporting evidence.

A container tag is metadata and can be wrong. Strong, agreeing acoustic windows can override it;
weak or contradictory text cannot.

Rules:

- Probe windows are bounded (20 s each, at most 3, at most 60 s total). For long media they
  start after the first 10% to avoid intros; medium media get two non-overlapping windows;
  very short media use their available duration.
- Acoustic detection ignores silence, music, and very short speech
  (`minSpeechDurationMs = 3000`, `modelFitMinWords = 5`) and needs at least two agreeing
  windows by default.
- A declared container language tag is accepted on its own because it is authored metadata,
  not a model guess. That path uses a one-observation configuration; it is not used for
  acoustic evidence.
- Very short media may yield only one acoustic window. Without a container tag the detector
  stays undecided and asks for a manual language instead of guessing.
- Hysteresis: a different language must win two consecutive windows before the primary
  language changes. A single contradictory window does not flip it.
- Balanced evidence stays `Undecided`. The UI asks the user to pick English or Persian
  instead of guessing.
- Code switching is reported only when a second language has at least 25% of the evidence
  weight and at least two windows. It is evidence, not a claim that the app transcribes both
  languages; one Vosk model runs for the whole file.
- Per-segment language is not stored because Vosk does not provide reliable per-segment LID.

## ASR capability matrix

| Engine | Status | Evidence |
| --- | --- | --- |
| Vosk small English (US) 0.15 | Runnable after explicit install | Native Vosk library, official HTTPS ZIP, structure validated, unit + compile verified. Device audio QA pending. |
| Vosk small Persian 0.42 | Runnable after explicit install | Same runtime. Persian accuracy of the small model is approximate. Device audio QA pending. |
| Whisper.cpp | Unavailable | No JNI binding is shipped. The opt-in NDK workflow builds static libraries only. Never routed to. |
| Remote/cloud ASR | Not used by this flow | No API key, account, or payment is assumed. |

Model sizes (catalog values):

| Model | Download ZIP | Installed |
| --- | --- | --- |
| `vosk-small-en-us-0.15` | 41,205,931 B (~39 MiB) | 70,898,967 B (~68 MiB) |
| `vosk-small-fa-0.42` | 53,431,220 B (~51 MiB) | 101,241,167 B (~97 MiB) |

ABIs: `arm64-v8a`, `armeabi-v7a`. `minSdk 26`.

Device requirements for this flow: an arm64 or 32-bit ARM Android 8.0+ device with enough
free storage for the chosen model (about 68 MiB English or 97 MiB Persian after install),
and enough RAM to load one small Vosk model at a time. Detection loads one model at a time
and closes it before full transcription starts. No model weights are bundled in the APK.

### Whisper.cpp investigation

Whisper.cpp is not shipped and is not selectable. The repository contains an opt-in NDK
workflow that builds checksum-pinned static libraries, but there is no JNI binding, no
model-download/validation path, and no device evidence of inference, cancellation or
thermal behaviour. A multilingual Whisper model is also hundreds of MiB to several GiB,
which conflicts with the explicit-download, bounded-memory rule for this build. Shipping it
without those pieces would be a capability claim without evidence, so the runtime stays
unavailable and `AsrEngineRegistry` reports that truthfully.

## Translation

- Provider: ML Kit on-device translation (`17.0.3`). Language ID is bundled.
- Pairs: only pairs supported by ML Kit; the code lists all 59 base codes exposed by the
  bundled `translate:17.0.3` runtime, including Persian (`fa`).
- Download: the first use of a pair downloads the model from Google. The UI shows an explicit
  consent dialog that names the source/target, states that network may use data, that only the model request goes to
  Google, and that translation then runs on-device and subtitle text is not sent to project
  servers.
  There is no silent download and no automatic cloud fallback.
- Batching: `BoundedSentenceBatcher` groups cues into bounded sentences. The provider requests
  one translation per group and aligns it back to the original cues with
  `TranslatedCueAligner`.
- Cue preservation: the aligner returns exactly one non-empty string per source cue, or
  fails. It never duplicates or drops cues. Original start/end times are kept unchanged.
- Context: adjacent cues inside the same bounded group are translated together, which gives
  the model local context while preserving one-to-one cue order.
- Provenance: the transcript stores `translatedFrom`, `translationProviderId`,
  `sourceLanguageTag`, `detectionEvidence`, and each cue keeps `sourceText` (the normalized
  source cue) and the ASR confidence. The source transcript is saved before translation
  starts, so a translation failure does not destroy the recognized text.

## Persian quality

`PersianSubtitleFormatter` applies only meaning-preserving changes:

- Arabic `ي`/`ك` → Persian `ی`/`ک`.
- Removal of Arabic diacritics.
- ZWNJ for «می/نمی» and «ها» only when the parts are already separated by a space.
- Formal style converts `, ; ?` to `، ؛ ؟` for dominantly Persian text; colloquial style
  keeps the translator punctuation.

It does not reorder words, change vocabulary, or claim a colloquial register. ML Kit does not
expose a register control, so the style selector is labelled as punctuation/spacing only.

`TranslationQualityGuard` rejects:

- empty or replacement-character output,
- Latin-dominant output when the target is Persian,
- duplicated output for different source cues,
- cues over 320 characters, over 4 lines, over 120 characters per line,
- reading speed over 80 CPS.

These are safety guards, not proof of semantic correctness. A rejected job fails with a
readable message; it is not silently accepted.

## Timing and readability

- ASR cue times come from Vosk. No timestamps are invented.
- Translation never changes cue start/end times.
- The aligner preserves cue count and order; if the translation cannot be split without
  losing content, the job fails.
- Cue readability is measured by `SubtitleEvaluationHarness` (mean/max CPS, over-CPS cues,
  overlong lines, too many lines, short/long cues, overlaps, long gaps). Thresholds are
  conventional guidelines, not audience-specific proof.
- Speaker diarization is not run in this flow. Uncertain speaker labels are not fabricated.

## Privacy and the backend boundary

- ASR, language detection, and translation run on the device.
- Vosk speech models are installed only through a separate, explicit download action.
- After the required speech models are installed, the only network operation in the one-tap
  flow is the explicit ML Kit translation-model download after consent.
- No audio, subtitle text, or transcript is uploaded by this flow.
- The vault rule is unchanged: `osvault://` media cannot be transcribed or written outside
  the vault.
- `backend/src/transcription.mjs` and `backend/src/translation.mjs` are an optional
  self-hosted service. They require `TRANSCRIPTION_API_URL` / `TRANSLATION_API_URL` and
  optional keys, and they are not called by the one-tap flow. `OsTranslationProvider` is the
  separate explicit cloud path in Subtitle Studio; it is never selected automatically and
  never receives data without the user configuring and choosing it. No API key, account, or
  payment is assumed anywhere in the on-device flow.

## Pause, resume, cancellation

- The foreground service shows the real stage: detection, transcription, translation, saving.
- Pause is offered during ASR. `TranscriptionCheckpointStore` saves recognized words; resume
  continues from the checkpoint.
- After ASR completes, the checkpoint is deleted and the source transcript is the durable
  artifact. Pausing during translation therefore re-runs ASR on resume; the UI says so.
- Cancel stops the job. If an ASR checkpoint exists, the message says progress was saved.

## Tests and verification

Commands used:

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon :app:compileDebugKotlin
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:compileDebugAndroidTestKotlin
./gradlew --no-daemon :app:assembleDebug
git diff --check
```

New deterministic tests:

- `SpokenLanguageDetectorTest` — container evidence, two-window agreement, silence/music,
  short speech, hysteresis, sustained change, balanced ambiguity, code switching, unsupported
  languages, tag normalization.
- `LanguageProbePlannerTest` — bounded non-overlapping windows, short/unknown media.
- `LanguageRoutingPolicyTest` — model routing, target routing, missing model, unknown source,
  unsupported pair, catalog fallback.
- `TranslatedCueAlignerTest` — one-to-one cues, order, names, failure instead of duplication.
- `PersianSubtitleFormatterTest` — ی/ک, ZWNJ, formal/colloquial punctuation, Latin text,
  diacritics, no character loss.
- `SubtitleEvaluationHarnessTest` — synthetic English and Persian WER/CER fixtures and cue
  metrics. Fixtures are explicitly synthetic, not production corpora.
- `SubtitleLanguagePreferenceTest` — Persian default, off, normalization.
- `SubtitleTranslationConsentTest` — no consent when translation is off or source equals target;
  consent when the source is automatic or differs.
- `TranscriptionStatePolicyTest` — service destruction keeps a paused job resumable but cancels
  a running one; user cancel clears a paused job.
- `TranslationQualityGuardTest` — duplicate, Latin-dominant, replacement character, overlong.
- `TranslatedTranscriptProvenanceTest` / `StudioStoreTest` — source text, ASR confidence,
  source language, and detection evidence survive translation, editing, and persistence.

## Honest limits

1. **No physical-device or emulator run in this environment.** `/dev/kvm` is absent. The full
   pipeline compiles and is unit-tested, but real audio decode, Vosk inference, ML Kit model
   download, playback attach, and RTL rendering need device QA.
2. **No accuracy score is claimed.** The harness can score a user-supplied reference; this
   repository does not bundle a Persian or English speech corpus.
3. **Vosk small models are approximate.** English and Persian small models trade accuracy for
   size. Better models can be added through the existing catalog without changing the flow.
4. **Whisper.cpp is not runnable.** It is not routed to and must not be presented as available.
5. **Code switching is detected, not fully transcribed.** One model runs for the file. A second
   language is reported as evidence only.
6. **Translation quality is ML Kit quality.** The app preserves cue structure and timing and
   applies Persian orthographic cleanup, but it cannot guarantee semantic perfection.
7. **Translation model download needs network once.** After that, the pair runs offline.
8. **No user glossary or term base ships.** Names and recurring terms are translated by
   ML Kit with the surrounding cue context; the app does not enforce a custom glossary or
   rewrite names. A term base would need its own reviewed data and is a future extension.
9. **Register is punctuation/spacing only.** ML Kit does not expose a formal/colloquial
   register control, so the style selector never claims to change vocabulary or tone.
10. **Diarization, HDR, transcoding, sync, plugins, and vision Q&A are out of scope here.**

## Extension boundary

To add a new ASR engine:

1. Implement `SpeechToTextProvider` and return a real `TranscriptionResult` with cue times.
2. Add an `AsrEngineId` with an honest availability check. Do not mark it runnable until real
   inference is verified.
3. Add a `ModelDefinition` with format, size, license, and HTTPS source.
4. Extend `LanguageRoutingPolicy` only if the engine supports more languages than Vosk.
5. Add a probe path only if the engine can run a bounded language probe; otherwise rely on
   container metadata and user override.

To add a translation provider:

1. Implement `SubtitleTranslationProvider` with one result per cue.
2. Declare supported pairs truthfully.
3. Keep the consent and provenance path. Cloud providers require per-job explicit consent and
   must disclose provider, data, and cost.

## Verification results (2026-12-20)

The final local run of the commands above produced:

- `:app:testDebugUnitTest`: 1119 tests, 0 failures, 0 errors, 0 skipped (166 suites).
- `backend`: `npm test` → 20 tests, 0 failures (not changed by this task; tested because it
  contains the optional gateway).
- `:app:lintDebug`: BUILD SUCCESSFUL, report at `app/build/reports/lint-results-debug.html`.
- `:app:compileDebugAndroidTestSources`: BUILD SUCCESSFUL (the exact task name
  `compileDebugAndroidTest` is ambiguous in Gradle 8.13; Kotlin and Java sources compile).
- `:app:assembleDebug`: BUILD SUCCESSFUL.
- `git diff --check`: clean.

APK: `app/build/outputs/apk/debug/app-debug.apk`, package `com.path.player`, versionCode `9`,
versionName `4.1.0`, minSdk `26`, targetSdk `36`, ABIs `arm64-v8a` and `armeabi-v7a`,
180,686,243 bytes, SHA-256 `f96f2c18d897adc31f9e065f5e9b309604e8eaa471f97b5d3ca05553113e8039`,
debug-signed with `CN=Android Debug` (certificate SHA-256
`6bc74dd6359b624d3db77f16d5d6210971f91a42e6ff75f118be2f895b07cf8b`). No signing
configuration was changed.
