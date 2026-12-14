# OS AI Subtitle Pipeline & Local Model Architecture

**Document ID:** OS-P0-007  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed architecture baseline — requires product-owner approval  
**Branch:** `redesign/phase-0-architecture`

> **Implementation status (2026-12-14):** This document remains the architecture baseline.
> A first real offline ASR slice is now implemented with Vosk (Apache-2.0) and documented in
> `docs/OS2.0-INTELLIGENT-MEDIA-PLATFORM.md`. OS 3.1 adds Persian text normalization,
> language/model mismatch guards, provenance-preserving cue edits and WER/CER tooling; see
> `docs/OS3.1-PERSIAN-SUBTITLE-INTELLIGENCE.md`. Whisper.cpp remains unavailable and is
> reported as experimental, not runnable. Translation, language identification, diarization,
> VAD and cloud routes remain unimplemented and are not claimed.

---

## 1. Purpose and decision boundary

This document defines the architecture, data flow, execution policy, privacy boundary and quality-validation plan for OS intelligent subtitles. It covers speech recognition, spoken-language identification, speaker diarization, timestamp alignment, faithful translation, uncertainty representation, local model execution and optional consent-gated cloud processing.

This is a design contract, not an implementation. It does not claim that any model, runtime, download manager, AI pipeline or cloud provider has been integrated or benchmarked.

Binding product decisions:
- AI is local-first; cloud is optional and never required for local video playback.
- The user chooses the target subtitle language. Source-language detection may be automatic or user-overridden.
- Original transcript, translated subtitle and user-edited output remain separate assets.
- Translation must not automatically censor, sanitize or soften speech.
- Unclear speech and uncertain speaker attribution must be marked as uncertain; the system must not invent words or speaker identities.
- Speaker labels are pseudonymous and scoped to one video. The system does not identify real people.
- Processing must yield to active playback and respect device memory, CPU/GPU/NPU, battery and thermal limits.
- Cloud processing requires clear, affirmative, per-operation consent before media-derived content leaves the device.
- Generated content never modifies the source video or overwrites an original subtitle.

The design must remain consistent with OS-P0-003 (module boundaries), OS-P0-004 (AIJob, AIJobStage, TranscriptSegment, SpeakerLabel and SubtitleDocument), OS-P0-005 (playback isolation) and OS-P0-001/002 product constraints.

## 2. Product behavior and user journey

### 2.1 User flow

1. User opens a local video and selects **Create subtitles**.
2. OS explains what will be processed and offers available execution routes: on-device, or optional cloud if configured and supported.
3. User chooses output language and may specify the spoken language instead of automatic detection.
4. OS inspects the audio track and device capabilities without uploading content.
5. OS presents realistic choices: local model available, model needs download, device may be too constrained, or optional cloud route is available.
6. Before cloud processing, OS displays provider, data categories, purpose, retention/deletion limitations and estimated cost/usage where known. The user must affirmatively approve this specific job.
7. The job runs with visible stage/progress state, pause/resume/cancel controls and a clear playback-priority policy.
8. OS presents the original transcript and translated subtitle as distinct reviewable outputs, including speaker labels and uncertainty markers.
9. User can correct text, timing and speaker labels, then save locally or export supported formats.
10. The source media and original subtitle remain unchanged.

### 2.2 User controls

Required controls:
- source language: Auto / explicit selection;
- target language;
- execution route: Local / Cloud (only if available and consented);
- speaker labels: enabled by default for supported pipelines, with a way to hide them in display;
- review uncertainty and confidence indicators;
- pause, resume, cancel and retry failed stages;
- edit recognized text, translation, timing and speaker assignment;
- choose whether to retain transcript/intermediate artifacts;
- export subtitle files independently of the source media.

No AI job should start merely because a video is opened or played. Generation is an explicit user action.

## 3. Pipeline architecture

### 3.1 Logical stages

The pipeline is composed of replaceable, independently testable stages:

1. **Audio source resolution** — select the requested audio track and validate access.
2. **Audio extraction/decode** — decode audio locally into bounded PCM chunks or a secure temporary representation.
3. **Pre-processing** — resample/channel mapping and optional conservative normalization; preserve original timing metadata.
4. **Voice activity detection (VAD)** — locate speech regions and avoid treating silence/music as words.
5. **Speech-to-text (ASR)** — produce transcript segments and, when supported, token/word timestamps.
6. **Spoken-language identification (LID)** — detect language per segment where possible, including mixed-language speech.
7. **Speaker diarization** — cluster turns into per-video speaker labels and identify overlap/uncertainty.
8. **Alignment** — refine word/segment start and end times against the audio.
9. **Translation** — translate the source transcript to the selected target language while preserving meaning, tone, register and offensive/profane content.
10. **Subtitle composition** — create timed cues, speaker metadata and reading-layout candidates.
11. **Validation and quality checks** — validate timestamps, gaps/overlaps, confidence and reading speed.
12. **Review and export** — allow correction and write a separate subtitle document.

A provider may combine stages or require a different internal order. The orchestration layer must preserve the required outputs and provenance. Do not force a model to claim a capability it does not provide.

### 3.2 Pipeline graph

```mermaid
flowchart TD
    USER[Explicit user request] --> POLICY[Policy, consent and capability checks]
    POLICY --> ROUTE{Execution route}
    ROUTE -->|Local| LOCAL[Local provider adapter]
    ROUTE -->|Cloud with consent| CLOUD[Cloud provider adapter]
    LOCAL --> AUDIO[Audio decode and preparation]
    CLOUD --> AUDIOC[Consent-scoped upload / provider input]
    AUDIO --> VAD[VAD and segmentation]
    AUDIOC --> VADC[Provider-side or local VAD]
    VAD --> ASR[Speech recognition]
    VADC --> ASRC[Speech recognition]
    ASR --> LID[Language identification]
    ASRC --> LIDC[Language identification]
    LID --> DIAR[Speaker diarization]
    LIDC --> DIARC[Speaker diarization]
    DIAR --> ALIGN[Timestamp alignment]
    DIARC --> ALIGNC[Provider alignment]
    ALIGN --> TRANS[Faithful translation]
    ALIGNC --> TRANSC[Faithful translation]
    TRANS --> COMPOSE[Subtitle composition and validation]
    TRANSC --> COMPOSE
    COMPOSE --> REVIEW[User review and edits]
    REVIEW --> SAVE[Separate transcript / subtitle assets]
    SAVE --> EXPORT[Optional SRT / VTT export]
```

This graph is conceptual, not a mandatory sequential execution order. For example, diarization and alignment may operate on overlapping windows, while a provider may return aligned words directly.

### 3.3 Module ownership

- `:core:ai-api`: provider-neutral requests/results, capability declarations, stage contracts, consent requirements, uncertainty and provenance models.
- `:platform:ai-local`: local runtime adapters, model loading/inference, hardware capability probes, model package verification and memory/resource governance.
- `:data:ai-cloud`: optional cloud adapters, transport, consent-bound payload mapping, provider errors and deletion/retention capability reporting.
- `:data:subtitle`: transcript/subtitle document persistence mapping, cue validation, editing and SRT/VTT export.
- `:platform:work`: background scheduling and constraints; it does not own model logic or AI policy.
- `:feature:ai-subtitles`: job setup, progress, review, speaker labels and user interactions only.
- `:app`: composition root that binds selected provider implementations.

UI features must not depend on concrete model SDKs, native inference runtimes, HTTP clients or provider-specific response types. The AI API must not depend on the cloud adapter or local runtime.

## 4. Provider-neutral contracts

The final Kotlin signatures are an implementation-stage deliverable. The contract must represent the following concepts without exposing Android framework or vendor SDK types.

### 4.1 AI request

An AI job request includes:
- stable AIJobId and VideoId;
- opaque media/audio source handle resolved only by an authorized local adapter;
- selected audio track identifier;
- source-language mode (AUTO or explicit BCP-47 tag);
- target-language BCP-47 tag;
- requested outputs (transcript, translation, diarization, word timing);
- execution preference (LOCAL_ONLY, LOCAL_PREFERRED, CLOUD_AFTER_CONSENT);
- user-selected quality/resource preference where supported;
- retention choice for transcript and temporary artifacts;
- consent reference only when cloud route is selected.

Do not pass raw filesystem paths or Android Uri values through domain contracts.

### 4.2 Provider capability declaration

Each provider/model must declare capabilities rather than relying on hard-coded assumptions:
- supported input sample rates, channels and duration limits;
- supported languages and script variants;
- language identification capability and granularity;
- ASR output granularity (utterance, segment, word);
- word/segment timestamp availability and known limitations;
- diarization support, maximum speaker guidance if any, overlap support;
- translation language pairs and direction;
- maximum audio/context window;
- streaming/chunked input support;
- quantization/precision and hardware backend requirements;
- estimated model storage size and runtime memory class;
- offline availability;
- model/runtime version and license metadata;
- known unsupported content or media conditions.

Capabilities must be truthful and versioned. “Supports language X” does not imply equal accuracy across accents, dialects, noise conditions or domains.

### 4.3 Stage result and provenance

Each stage result includes:
- stage type and terminal/intermediate state;
- provider/model/runtime identifier and version;
- input/output language tags where applicable;
- timestamps and source-segment references;
- confidence values only when the model/runtime defines a meaningful calibration;
- uncertainty flags and reason codes;
- retryability and safe recovery checkpoint;
- processing duration and resource diagnostics in privacy-safe form.

Do not normalize incomparable confidence scores from different providers into one apparently universal percentage. Display provider-specific confidence only with explanation, or map to coarse qualitative bands after calibration.

### 4.4 Typed errors

At minimum distinguish:
- MODEL_NOT_INSTALLED;
- MODEL_DOWNLOAD_REQUIRED;
- MODEL_LICENSE_NOT_ACCEPTED;
- MODEL_CORRUPT_OR_SIGNATURE_INVALID;
- UNSUPPORTED_LANGUAGE;
- UNSUPPORTED_AUDIO_FORMAT;
- MEDIA_ACCESS_REVOKED;
- AUDIO_TRACK_UNAVAILABLE;
- DRM_OR_PROTECTED_CONTENT;
- INSUFFICIENT_MEMORY;
- RESOURCE_BUDGET_EXCEEDED;
- THERMAL_THROTTLING;
- BATTERY_POLICY_PAUSE;
- PROVIDER_UNAVAILABLE;
- NETWORK_REQUIRED;
- CONSENT_REQUIRED;
- CONSENT_WITHDRAWN;
- RATE_LIMITED;
- QUOTA_OR_COST_LIMIT;
- STAGE_TIMEOUT;
- LOW_CONFIDENCE_REVIEW_REQUIRED;
- CANCELLED;
- STORAGE_FULL;
- INTERNAL_FAILURE.

Errors must not expose raw media paths, transcript text, authentication tokens or provider request bodies.

## 5. Local-first execution and model lifecycle

### 5.1 Local-first routing policy

Default policy:
1. Check whether a compatible local model is installed and licensed.
2. Check whether the device can execute the requested stages within the current resource budget.
3. If local execution is viable, run locally.
4. If a model is missing, offer a clearly sized model download and explain that download requires network/storage; do not silently download large models.
5. If local execution is unsupported or impractical, explain why and offer cloud only if configured, available and separately consented.
6. If cloud is unavailable or declined, offer a reduced local capability only if the user can understand which outputs will be missing; otherwise stop without uploading.

The app must never silently switch from local to cloud because local inference is slow, low-confidence or fails.

### 5.2 Model catalog and package manager

A model catalog entry must include:
- model ID, version and immutable artifact manifest;
- task capabilities and supported languages/language pairs;
- package size, required free-space reserve and expected runtime memory class;
- supported ABI, Android API level and hardware backends;
- quantization/precision information;
- publisher, license, attribution and redistribution terms;
- cryptographic digest/signature and catalog provenance;
- known quality limitations and evaluation dataset summary;
- compatibility rules and deprecation/security status.

Download behavior:
- explicit user action and visible size;
- resumable download where safe;
- verify signature/digest before activation;
- download to temporary storage and atomically activate only after verification;
- retain the last known-good model until replacement is verified;
- support pause/cancel and cleanup of partial downloads;
- check available storage before download and before extraction;
- do not bundle a large model into the base APK by default;
- do not execute model files from untrusted writable locations without verification;
- allow user removal of downloaded models without deleting generated subtitle assets.

No model is selected solely because it is popular or small. Licensing, quality, language coverage, runtime support, binary size, security and measured device performance must all be evaluated. Specific runtime/model selection remains open pending prototype benchmarks and license review.

### 5.3 Runtime abstraction and candidate evaluation

Keep model execution behind a narrow inference adapter so the application can evaluate or replace runtimes without changing domain contracts.

Candidate runtime families may include ONNX Runtime Mobile, TensorFlow Lite/LiteRT, MediaPipe Tasks or another actively maintained Android-compatible runtime. These are candidates, not approved dependencies. Selection must be based on:
- API 26 support and ABI coverage;
- CPU-only fallback and hardware delegate stability;
- supported model formats/operators;
- cold-start and warm inference latency;
- peak resident memory and model load/unload behavior;
- binary/package size and licensing;
- cancellation and cooperative chunk processing;
- thermal behavior during sustained inference;
- reproducible builds, security updates and maintenance health.

Do not assume NNAPI, GPU or NPU acceleration exists or is reliable on every device. Runtime capability discovery must fall back safely to CPU or mark the model unsupported. Hardware acceleration is an optimization, not a correctness requirement.

### 5.4 Model installation states

Model states:
- NOT_INSTALLED;
- DOWNLOAD_AVAILABLE;
- DOWNLOADING;
- VERIFYING;
- INSTALLED;
- UPDATE_AVAILABLE;
- INCOMPATIBLE;
- LICENSE_ACTION_REQUIRED;
- CORRUPT;
- REMOVING;
- REMOVED.

A failed download or update must not make an already installed working model unusable.

## 6. Device capability and resource governance

### 6.1 Dynamic capability profile

Do not classify devices by marketing name alone. Build a runtime capability profile from:
- Android API and ABI;
- available memory and current memory pressure;
- CPU core/architecture and measured throughput;
- supported hardware accelerators/delegates;
- model compatibility;
- free storage;
- battery level and charging state;
- thermal status;
- active playback state and recent frame-drop/jank signals;
- current foreground/background state.

This profile is a snapshot and can change during a job. Re-evaluate it at safe stage/chunk boundaries.

### 6.2 Execution tiers

Use capability-driven execution tiers, not fixed “low/mid/high phone” labels:

| Tier | Conditions | Expected behavior |
|---|---|---|
| Constrained | Low available memory, weak CPU, thermal pressure or limited storage | Smallest compatible model, short chunks, low concurrency, pause/background restrictions; some stages may be unavailable |
| Balanced | Adequate resources with no sustained thermal pressure | Quantized local model, bounded chunking, conservative concurrency |
| Capable | Strong measured throughput, sufficient memory/storage and supported accelerator | Higher-quality local model where available, larger chunks or modest parallelism |
| Temporarily restricted | Any device currently under memory/thermal/battery pressure | Pause or reduce work regardless of nominal tier |

A device can move between tiers during a job. A “capable” phone under thermal throttling must behave as temporarily restricted.

### 6.3 Playback priority

Priority order:
1. active playback and audio/video synchronization;
2. UI responsiveness and system stability;
3. essential library/playback background work;
4. AI inference and optional enrichment.

Rules:
- Never run large model inference on the main thread.
- Use bounded CPU/GPU concurrency and release delegates/resources when idle.
- Prefer chunked processing with cooperative cancellation and safe checkpoints.
- Pause or reduce AI work when playback drops frames, audio underruns occur, memory pressure rises or thermal state becomes severe.
- Do not hold decoded video frames or full PCM audio in memory unnecessarily.
- Avoid simultaneous model loading and expensive playback decoder initialization.
- Provide a user setting to prioritize playback versus faster AI processing, but playback safety always wins.
- If the OS kills the process, persist stage/checkpoint state without requiring an in-memory runtime instance to survive.

### 6.4 Battery, thermal and background policy

- Respect Android battery saver, background execution limits and thermal status.
- Offer “process while charging” as a preference, not a mandatory requirement for all devices.
- In background, use conservative constraints and platform scheduling; do not promise uninterrupted inference under Doze, force-stop or OEM task-killer policies.
- Pause at safe boundaries when thermal pressure is elevated or system memory is low.
- Resume only after revalidating media access, model availability and resource budget.
- Do not repeatedly retry a stage that is being throttled or killed; use backoff and actionable status.
- Record coarse resource diagnostics without collecting unrelated app contents.

## 7. Audio extraction and segmentation

### 7.1 Source handling

- Resolve the selected audio track from the local media source through the playback/media platform boundary.
- Decode only the required audio stream; do not transcode or rewrite the original media file.
- Preserve the original media timebase and account for track start offsets, edit lists and timestamp discontinuities.
- Handle multiple audio tracks and let the user select the intended language/track.
- Validate channel layout and sample rate; resample only when required by the selected model.
- Use bounded PCM buffers or temporary chunk files in app-private storage.
- Exclude protected/DRM audio from extraction unless the platform and rights explicitly permit it; return a clear unsupported/protected-content result rather than attempting bypass.
- Do not capture microphone input for this feature.

### 7.2 Chunking

- Prefer VAD-aware segments with configurable overlap to preserve words at chunk boundaries.
- Keep a mapping from every chunk timestamp back to the original media timeline.
- Use overlap reconciliation to avoid duplicated or dropped words.
- Chunk size and overlap are provider/model capability settings, not hard-coded universal values.
- Preserve speaker context across chunks with a bounded context strategy; do not assume diarization labels are stable if a provider restarts independently.
- If audio decoding fails for a region, mark a gap/uncertain interval rather than inventing transcript content.

### 7.3 Mixed language, music and noisy speech

- Language detection may vary by segment; do not force one language for an entire multilingual video.
- Background music, sound effects, overlapping speech and silence must be handled as distinct uncertainty conditions where the model supports it.
- Do not claim accurate speech recovery from inaudible or heavily masked audio.
- Let users correct the source language or re-run a selected interval where supported.

## 8. ASR, language identification and uncertainty

### 8.1 ASR output

ASR should preserve:
- recognized source-language text;
- segment and word timestamps when supported;
- source-language tag and detection confidence;
- speech confidence or calibrated alternatives where supported;
- uncertainty flags for low-confidence, overlapped, clipped or inaudible speech;
- model/provider provenance.

Punctuation and capitalization may be normalized for readability, but the recognized wording must not be silently rewritten to alter meaning, profanity, slurs or emotional tone. If the model is unsure, preserve the uncertainty rather than guessing.

### 8.2 Language identification

- Support automatic source-language identification and manual override.
- Prefer segment-level detection for code-switching and multilingual content.
- Distinguish unsupported language from low-confidence language detection.
- Do not silently translate a segment from a guessed language when confidence is inadequate; mark it for review or request user selection.
- Language tags use BCP-47 where a suitable tag exists; model-specific language labels map through a documented adapter.

### 8.3 Confidence and uncertainty policy

Confidence values are provider-specific unless calibrated against a shared evaluation set. The app must not present an arbitrary model score as a probability of correctness.

Uncertainty reason codes may include:
- LOW_ASR_CONFIDENCE;
- LANGUAGE_AMBIGUOUS;
- OVERLAPPING_SPEECH;
- BACKGROUND_NOISE;
- MUSIC_MASKING;
- CLIPPED_AUDIO;
- TIMESTAMP_UNCERTAIN;
- SPEAKER_AMBIGUOUS;
- TRANSLATION_AMBIGUOUS;
- UNSUPPORTED_DIALECT;
- AUDIO_GAP.

UI behavior:
- visually mark uncertain spans without overwhelming ordinary subtitle reading;
- provide a review list to jump to uncertain timestamps;
- distinguish “not recognized” from an empty spoken segment;
- never fabricate missing words to make a sentence look complete.

## 9. Speaker diarization

- Diarization groups voice segments by speaker within one video only.
- Labels are generated as Speaker 1, Speaker 2, etc.; they do not represent real-world identities.
- Labels must not be linked across unrelated videos or used for face/voice identity recognition.
- Support unknown/uncertain speaker attribution.
- Preserve overlapping speech as overlapping segments when the pipeline supports it; do not force one speaker per time interval.
- Speaker label colors are presentation tokens, not identity signals.
- User corrections must be possible: merge two labels, split a label, rename display labels and mark unknown, while retaining edit history where practical.
- Diarization quality is evaluated separately from ASR and translation quality.
- A model that lacks diarization must declare that capability as unavailable; the pipeline must not simulate speaker IDs from arbitrary turn boundaries.

## 10. Timestamp alignment and subtitle composition

### 10.1 Timing

- Prefer word-level alignment when a compatible aligner is available; otherwise use segment-level timing and disclose lower precision.
- Map model timestamps to the original media timeline, including audio track offset and chunk overlap.
- Ensure cue start/end values are non-negative and end is greater than start.
- Handle valid overlaps where speakers talk simultaneously; format-specific constraints apply.
- Detect implausible zero-duration, out-of-order and excessively long cues.
- Provide user controls for global delay and per-cue timing edits.
- Validate synchronization by listening/viewing test fixtures, not only by checking timestamp arithmetic.

### 10.2 Readability

Subtitle composition may propose line breaks and cue grouping based on:
- display width and script direction;
- reading speed and characters per second;
- maximum line count and line length;
- natural phrase boundaries;
- speaker changes and overlap;
- minimum/maximum cue duration.

These are presentation heuristics and must not rewrite transcript meaning. Persian/Arabic RTL, mixed-script text, punctuation and Latin names require dedicated layout tests.

### 10.3 Separate outputs

Keep distinct assets:
- source transcript (recognized words in spoken language);
- translated subtitle (target language);
- optional edited version;
- speaker labels and uncertainty/provenance metadata.

Do not overwrite imported or embedded original subtitles. An edited translation should retain its parent/source relationship.

## 11. Faithful translation policy

Translation requirements:
- preserve meaning, intent, tone, register, slang and context where possible;
- preserve profanity, insults and offensive wording rather than automatically censoring, sanitizing or softening it;
- do not add explanations or moral commentary into subtitle text;
- do not invent content missing from the source transcript;
- retain names, numbers, dates and terminology accurately;
- handle idioms contextually rather than word-for-word when that preserves meaning;
- mark genuinely ambiguous phrases for review;
- allow user glossary/preferences in a later approved scope without silently changing source text.

Translation quality is not judged only by literal similarity. It requires human-reviewed semantic, terminology, tone and completeness evaluation across representative language pairs. The product must publish tested language coverage and limitations rather than claiming universal quality.

## 12. Cloud provider boundary and consent

### 12.1 Consent gate

Cloud processing is a separate execution mode and requires a fresh, affirmative consent action for the specific job or clearly defined batch.

Before approval, disclose:
- provider name and service identity;
- what leaves the device (audio, transcript, metadata or other payload);
- purpose and requested outputs;
- whether data is retained, for how long and under what provider policy;
- whether the provider may use data for model training, if known;
- data region and subprocessors where known and relevant;
- cost, quota or rate-limit implications where known;
- deletion and withdrawal limitations;
- whether local processing is available as an alternative.

Do not use a preselected checkbox, bundled terms acceptance or generic “AI enabled” preference as consent for uploading a particular video.

### 12.2 Enforcement

- The policy gate runs before payload creation/transmission.
- Cloud provider adapters receive a scoped consent capability, not a global boolean.
- No audio, transcript, filename, media identifier or other media-derived data leaves the device before valid consent is confirmed.
- Consent is tied to provider, purpose, data categories, job and timestamp.
- If provider, purpose or data scope changes materially, request consent again.
- If consent is withdrawn, block new uploads and cancel pending work where possible.
- Report honestly if already transmitted data cannot be recalled or deleted by the provider.
- Cloud unavailability must never disable local playback or erase completed local outputs.
- Do not silently fail over from local to cloud.

### 12.3 Network and credential safety

- Use platform-secure transport and current TLS validation.
- Store provider credentials only in an appropriate secure mechanism; never in source code, ordinary preferences or logs.
- Avoid logging request/response bodies.
- Apply bounded retries, timeouts, rate limits and user-visible quota/cost controls.
- Minimize payloads to the requested audio/segments; do not upload the entire video when audio-only input suffices.
- Provider adapters must expose retention/deletion guarantees and known limitations as data for the consent UI.

Cloud vendor selection, jurisdictional review, terms, pricing and data-processing agreements remain open decisions.

## 13. Persistence, checkpoints and recovery

### 13.1 Durable records

Use the OS-P0-004 entities and extend only through reviewed schema changes:
- AIJob and AIJobStage for lifecycle;
- TranscriptSegment for recognized speech, language, timing, speaker and uncertainty;
- SpeakerLabel for per-video pseudonymous labels;
- SubtitleDocument and SubtitleCue for generated outputs;
- consent record/reference for cloud processing;
- model/provider provenance for reproducibility.

Do not store raw PCM chunks or intermediate tensors as durable data by default.

### 13.2 Stage checkpoint rules

- Commit completed stage output before marking the stage complete.
- Checkpoint at safe chunk/segment boundaries.
- A retry must not duplicate cues or overwrite user edits.
- Completed ASR output may be reused if only translation fails and the source audio/model provenance is unchanged.
- If the source media or selected audio track changes, invalidate only dependent stages according to a documented dependency graph.
- A model version change must be recorded; do not silently mix outputs from incompatible versions in one document.
- On process death, restore to the last committed checkpoint or mark the current stage retryable.
- Cancellation must stop new work and clean temporary artifacts according to retention policy without deleting completed user-approved output.
- Cloud jobs must not resume upload after consent expiry/withdrawal without new approval.

### 13.3 Temporary artifact handling

- Use app-private storage with restrictive access.
- Encrypt sensitive temporary artifacts at rest where practical and required by the security design.
- Bound total size, per-job size and retention duration.
- Delete temporary audio chunks after completion/cancellation unless the user explicitly chooses a supported resume/retention option.
- Do not include raw transcript/audio in crash reports, analytics or routine logs.
- Clean orphaned temporary files after crash recovery without touching source media or completed subtitle assets.

## 14. Performance and quality evaluation

### 14.1 Quality metrics

Evaluate each capability separately:
- ASR: word error rate (WER) and character error rate (CER), with language-appropriate normalization rules.
- Language identification: accuracy and confusion matrix per segment/language pair.
- Diarization: diarization error rate (DER), speaker confusion and overlap handling.
- Alignment: median and tail timestamp error against human-aligned references.
- Translation: human semantic adequacy, completeness, terminology, tone/register and profanity-preservation rubric.
- Subtitle composition: reading-speed violations, line overflow, cue overlap and RTL rendering.
- Robustness: noise, music, accents, code-switching, clipped speech and low-volume dialogue.

Do not collapse all these metrics into one misleading “AI accuracy” percentage.

### 14.2 Device benchmarks

For each representative device tier, measure:
- model download/storage footprint;
- cold model load and warm-start time;
- real-time factor (processing time divided by audio duration);
- peak memory and sustained memory;
- CPU/GPU/NPU utilization where available;
- battery consumption per hour of audio;
- thermal rise and throttling behavior;
- effect on playback frame drops, audio underruns and UI jank;
- pause/cancel latency and recovery after process death.

No performance threshold is approved until measurements on actual target devices are available. Initial prototype must include at least one constrained API-26-capable device or equivalent test environment and representative current devices.

### 14.3 Evaluation corpus

Create a legally usable, consented, versioned evaluation set containing:
- clean and noisy speech;
- multiple speakers and overlapping turns;
- male/female/varied voice characteristics without identity inference;
- accents and dialects actually claimed as supported;
- code-switching and mixed-language speech;
- profanity, insults, slang and idioms;
- Persian/Arabic RTL and Latin mixed-script target output;
- music, effects, silence and clipped speech;
- different audio sample rates, channels and track offsets.

Record dataset license, source permissions, language/dialect coverage and annotation quality. Do not use private user media for evaluation without separate informed consent.

## 15. Security, privacy and safety boundaries

- No microphone capture for video subtitle generation.
- No face recognition, real-person voice identification or cross-video speaker tracking.
- No silent cloud upload or automatic provider fallback.
- No raw media/transcript content in routine logs or telemetry.
- No model package execution before integrity and compatibility verification.
- No source media modification or deletion.
- Do not bypass DRM, platform permissions or provider access controls.
- Treat downloaded models, provider responses and generated text as untrusted data.
- Apply size limits and parser hardening to model packages and subtitle exports.
- Sanitize filenames and metadata when creating exported files.
- User edits and original outputs must be recoverable separately.

## 16. Failure and fallback matrix

| Failure | Required behavior |
|---|---|
| Local model absent | Offer explicit model download; do not silently switch to cloud |
| Model incompatible | Explain unsupported capability/device; offer another compatible route |
| Model package fails integrity check | Reject package, retain last known-good model, report safe error |
| Low memory | Pause/reduce model or chunk size; preserve checkpoint |
| Thermal pressure | Throttle or pause; resume after re-check |
| Playback performance degrades | Yield resources immediately; playback has priority |
| Unsupported language | State limitation; do not invent transcript or claim translation |
| Low ASR confidence | Mark uncertain spans and offer review |
| Diarization unsupported | Mark speaker labels unavailable; do not fabricate speaker IDs |
| Alignment unavailable | Use disclosed segment timing or mark timing limitation |
| Cloud consent absent/withdrawn | Block upload and pending cloud continuation |
| Cloud provider unavailable | Keep local outputs; offer retry or local route |
| Network loss mid-upload | Resume only under valid consent and provider-safe idempotency |
| Process death | Resume from committed stage/chunk checkpoint |
| Storage full | Stop safely; retain completed outputs and explain cleanup options |
| User cancels | Stop cooperatively; preserve completed outputs and clean temporary data |
| Subtitle export failure | Keep in-app document; report export error without data loss |
| Protected/DRM audio | Explain unsupported extraction; do not attempt bypass |

## 17. Acceptance criteria

The architecture is implementation-ready only when the following tests are specified and pass:

1. Opening or playing a local video never starts AI processing automatically.
2. Local playback works with network disabled and all AI modules unavailable.
3. Local model execution produces no network traffic for the job.
4. Cloud processing cannot begin without fresh, explicit, job-scoped consent.
5. A changed provider or data scope requires renewed consent.
6. Withdrawing consent blocks further upload/resume and reports provider deletion limitations honestly.
7. Local failure never silently falls back to cloud.
8. Model package digest/signature failure prevents activation and preserves the prior working model.
9. Model download can pause/resume/cancel without corrupting installed models.
10. Device resource profile can move to restricted mode during a running job.
11. Active playback receives priority under CPU, memory and thermal pressure.
12. No model inference, file I/O or network work runs on the main thread.
13. Audio extraction preserves track offset and maps chunk timestamps to the original video timeline.
14. Multiple audio tracks can be selected without modifying the source.
15. Chunk overlap does not create duplicated or missing transcript words in reference fixtures.
16. Mixed-language speech can be represented with segment-level language tags or explicit uncertainty.
17. Low-confidence ASR spans are marked rather than silently completed by guesses.
18. Translation preserves profanity, insults, slang and tone in the approved evaluation rubric.
19. Original transcript and translated subtitle remain separate documents.
20. Speaker labels are pseudonymous, per-video and never treated as real-world identity.
21. Uncertain speaker attribution remains unknown/marked uncertain.
22. Overlapping speakers are not forcibly collapsed when the provider supports overlap.
23. Timestamp validation rejects invalid intervals while preserving valid format-specific overlap.
24. Persian/Arabic RTL and mixed-script subtitle layout passes rendering fixtures.
25. A failed translation stage can retry without duplicating or discarding completed transcript output.
26. Process death resumes from a committed checkpoint without corrupting completed stages.
27. User edits are not overwritten by an automatic retry or model update.
28. Cancellation preserves completed user-approved output and removes temporary data according to policy.
29. Cloud provider outage does not affect local playback or local subtitle assets.
30. Logs and diagnostics contain no raw audio, transcript text, private URI, full path, credentials or consent secrets.
31. Exported SRT/VTT files reopen and retain valid timing and text.
32. Model/runtime behavior is benchmarked on constrained, balanced and capable devices before public claims are made.

## 18. Open architecture and product decisions

The following remain explicitly open and must not be silently fixed during implementation:

- selected local ASR, VAD, LID, diarization, alignment and translation models;
- model/runtime combination and hardware delegate strategy;
- initial supported languages and dialects based on evaluation evidence;
- model package distribution, update channel, licenses and attribution;
- model size limits and minimum free-storage reserve;
- exact resource-tier thresholds and playback degradation triggers;
- whether local model downloads are split into optional capability packs;
- whether the first release offers word-level alignment for every supported language;
- cloud provider, jurisdiction, retention, training policy, pricing and deletion guarantees;
- exact cloud consent wording and audit retention;
- retention defaults for transcript and intermediate artifacts;
- whether user glossary and terminology memory enter v1;
- whether partial interval reprocessing is included in v1;
- quality thresholds for WER/CER/DER, alignment and translation acceptance;
- benchmark device list and numeric latency/battery budgets.

These decisions require prototype results, legal/license review and product-owner approval.

## 19. Exit criteria

OS-P0-007 is ready for approval when:
- pipeline stages and output contracts are provider-neutral;
- local-first routing and no-silent-cloud-fallback rules are explicit;
- consent is enforced before cloud payload creation/transmission;
- model lifecycle includes integrity, license and compatibility checks;
- device/resource governance protects active playback;
- uncertainty, diarization and faithful translation behavior are specified;
- generated assets are separate, recoverable and non-destructive;
- quality evaluation and device benchmarks are measurable;
- failure modes and acceptance tests cover constrained devices and interrupted jobs;
- all unresolved model/provider decisions remain visible.

---

**Implementation status:** Design only. No AI model, runtime, cloud provider, download manager or subtitle AI pipeline was implemented by this documentation change.  
**Build/test status:** No Gradle build, unit test, instrumentation test, model benchmark or physical-device inference test was executed for this documentation change.
