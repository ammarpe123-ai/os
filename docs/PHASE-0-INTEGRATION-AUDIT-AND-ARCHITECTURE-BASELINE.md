# OS Phase 0 — Integrated Audit & Architecture Baseline

**Document ID:** OS-P0-010  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Integrated review baseline — **NOT YET APPROVED**  
**Repository:** `ammarpe123-ai/lingoplay-android`  
**Branch:** `redesign/phase-0-architecture`  
**Inputs:** OS-P0-001 through OS-P0-009 (nine design/audit documents)

---

## 1. Purpose and decision status

This document reconciles the nine Phase 0 inputs into one cross-feature architecture baseline. It identifies consistent decisions, unresolved ownership and contract gaps, product-owner choices, implementation order, and evidence required before implementation.

This is a documentation-only integration audit. It does not create Gradle modules, Kotlin APIs, database tables, services, screens, model integrations, or runtime behavior. The proposed architecture below is not an implementation and is not approved merely because it is recorded here.

**Gate:** do not begin redesigned application implementation until the product owner explicitly approves this integrated baseline and resolves or accepts the listed release-blocking decisions.

## 2. Source documents and authority

| ID | Source | Primary authority |
|---|---|---|
| P0-001 | `PHASE-0-REPOSITORY-AUDIT.md` | Existing repository facts, legacy constraints, current verification status |
| P0-002 | `PRODUCT-REQUIREMENTS-AND-MX-PARITY.md` | Product scope, approved decisions, feature priorities and user journeys |
| P0-003 | `MODULAR-ARCHITECTURE-AND-DEPENDENCY-CONTRACTS.md` | Proposed Gradle module boundaries and dependency direction |
| P0-004 | `DOMAIN-DATA-MODEL-AND-PERSISTENCE-STRATEGY.md` | Entity ownership, identity, persistence and migration rules |
| P0-005 | `PLAYBACK-LIFECYCLE-AND-MEDIASESSION-STATE-MACHINE.md` | Playback/session lifecycle, interruption and generation safety |
| P0-006 | `MEDIA-LIBRARY-SCANNER-AND-RECONCILIATION-DESIGN.md` | Media discovery, MediaStore/SAF, permissions and reconciliation |
| P0-007 | `AI-SUBTITLE-PIPELINE-AND-LOCAL-MODEL-ARCHITECTURE.md` | AI stages, local/cloud policy, consent and resource governance |
| P0-008 | `SUBTITLE-ENGINE-FORMATS-RENDERING-AND-EDITOR-DESIGN.md` | Subtitle formats, rendering, editing and non-destructive file handling |
| P0-009 | `AUDIO-ENGINE-CODEC-COMPATIBILITY-AND-TRACK-DESIGN.md` | Audio tracks, codecs, output routing and AI extraction boundary |

Where an implementation detail is not defined consistently by these documents, this integration audit records it as an open contract rather than inventing a final API.

## 3. Integrated product baseline

### 3.1 Binding product decisions

The following are treated as approved product constraints from P0-002:

1. OS is a complete, competitive **local video player and local video library**.
2. Ordinary local playback must work without internet access.
3. Network video playback, network shares, DLNA, SMB, FTP and online catalogues are outside the current scope.
4. Minimum platform is Android 8.0 / API 26; target devices range from constrained to high-end phones.
5. The product uses real Gradle modularization.
6. Everyday operation should be simple and fast; advanced controls remain available without overwhelming the default experience.
7. Visual identity is minimal; portrait and landscape player use are required.
8. Professional subtitle support and AI-generated subtitles are part of the product direction.
9. AI is local-first. Cloud AI is optional and requires affirmative, job-scoped consent.
10. AI subtitle output includes speech recognition, spoken-language identification, translation, timing alignment and speaker diarization where a selected provider actually supports them.
11. Translation must not silently censor, sanitize or soften source speech. Uncertain speech and uncertain speaker attribution must remain visibly uncertain.
12. The source media must not be modified by subtitle generation or editing.
13. Implementation must wait for Phase 0 review and explicit product-owner approval.

### 3.2 Important distinction: offline playback versus cloud AI

These are compatible requirements, not a scope contradiction:

- Playback, local library, subtitle files already on the device, and local AI routes must be usable without network access, subject to installed model/runtime availability.
- A cloud AI route is a separate, optional user-initiated operation. It must not be required for playback or basic library use.
- Before a cloud provider receives any media-derived payload, the app must validate fresh consent for the specific job, provider, purpose and data scope.
- If consent is absent, expired, withdrawn or no longer matches the provider/data scope, no new payload may be sent and a paused upload must not resume.
- Cloud unavailability must not block local playback or erase locally completed results.

**Resolved legacy mismatch:** direct HTTP(S) video playback documented in the old README is legacy behavior and is not part of redesigned OS unless the product owner later changes the approved offline-local scope.

### 3.3 Product decisions still open

The following must remain visible and must not be silently promoted to requirements:

- Monetization: ads, ad-free, paid, or another model.
- Whether a standalone music library is a first-class product area; current baseline is video-first with audio-track support.
- Private-vault authentication, key recovery, threat model and whether it is release-critical.
- External subtitle download/provider integrations; none are assumed.
- Exact codec/container/profile support and any additional decoder licensing.
- Exact RAM, storage, startup, scan, playback and thermal budgets.
- AI model/runtime choices, package sizes, supported language/dialect coverage, licensing and cloud provider.
- Tablet, foldable, Android TV, external display and desktop release targets.
- OCR for image-based subtitle tracks; currently outside P0 subtitle baseline.
- Background audio/video defaults and audio-only continuation behavior.
- Whether a separate media-management feature set beyond the video library is desired.

## 4. Reconciled Gradle module architecture

### 4.1 Proposed module inventory

The following consolidates P0-003 and feature-specific ownership in P0-006 through P0-009. All entries remain **proposed** until approval.

**Application and presentation**
- `:app`: application entry point, navigation host, composition root and app-level lifecycle wiring only.
- `:core:designsystem`: design tokens, typography, theme, reusable UI and RTL foundations.
- `:feature:home`: home/dashboard.
- `:feature:library`: library, folders, search, sort/filter and scan-status UI.
- `:feature:player`: player screen, gestures, controls and presentation state.
- `:feature:subtitles`: subtitle selection, style, delay, editing and export UI.
- `:feature:ai-subtitles`: AI job setup, progress, review and speaker-label UI.
- `:feature:settings`: settings, diagnostics and permission-explanation UI.
- `:feature:private-vault`: vault screens and user flows, only if vault remains in release scope.

**Platform-neutral contracts and models**
- `:core:common`: minimal shared primitives, result/error types, clock and ID abstractions.
- `:core:media-model`: stable media identifiers and immutable platform-neutral media metadata.
- `:core:library-api`: library queries, scan commands, repository contracts and use-case interfaces.
- `:core:playback-api`: playback commands, immutable state/events and session-facing contracts.
- `:core:subtitle-api`: subtitle models and parser/renderer/editor/export contracts.
- `:core:ai-api`: AI job, provider capability, stage, transcript, speaker, uncertainty and consent contracts.
- `:core:security-api`: protected-file and vault policy contracts, if vault is approved.
- `:core:preferences-api`: typed settings and preference contracts.

**Data and platform implementations**
- `:data:library`: library orchestration, indexing, identity reconciliation, deduplication and scan-session policy.
- `:data:database`: database provider, entities/DAOs, migrations and durable persistence.
- `:platform:storage`: MediaStore, SAF, Android URI and permission adapters.
- `:platform:playback`: Media3/ExoPlayer integration, decoder selection, MediaSessionService and player lifecycle.
- `:data:subtitle`: subtitle parsing, encoding detection, cue validation, timing transforms, document persistence mapping and export.
- `:platform:subtitle-renderer`: **proposed clarification** for Android/Media3 subtitle rendering integration; confirm whether this is a separate module or a narrowly scoped adapter inside `:platform:playback`.
- `:platform:ai-local`: local inference runtime/model adapters, model lifecycle and device-resource checks.
- `:data:ai-cloud`: optional cloud adapters, transport, consent-bound payload mapping and provider errors.
- `:data:security`: vault encryption, protected storage and key lifecycle, if approved.
- `:data:preferences`: persistent settings implementation.
- `:platform:work`: WorkManager/background scheduling adapter and constraints.
- `:core:testing`: test fixtures, fakes and utilities; test-only dependency.

### 4.2 Dependency rules

1. Dependencies point inward: feature UI → platform-neutral contracts; infrastructure implements contracts; app composes implementations.
2. API/domain modules do not depend on Android UI, Media3, Room, network clients, model SDKs or concrete platform adapters.
3. Feature modules do not directly access DAOs, MediaStore, SAF, ExoPlayer, local model runtimes or cloud SDKs.
4. `:app` may depend on feature entry points and implementation modules only to compose the graph; it must not become a business-logic container.
5. No feature-to-feature implementation dependency, cyclic Gradle edge, global mutable service locator or oversized generic core module.
6. Android `Uri`, SAF descriptors, Media3 types and provider SDK objects remain behind platform boundaries. Domain APIs use opaque handles and stable platform-neutral IDs.
7. `:core:testing` is never a production dependency.

### 4.3 Module gaps and ownership ambiguities found

- **Scan orchestration:** P0-003 places orchestration/indexing in `:data:library`, while P0-006 describes a scanner/coordinator and platform source adapters. Confirm the coordinator belongs in `:data:library`; `:platform:storage` should only enumerate/access sources and translate permissions.
- **Background scheduling:** `:platform:work` is listed, but the scheduling port/use-case owner and cancellation contract are not concretely assigned. Proposed owner: capability-specific orchestration (library/AI) defines work intent; platform:work adapts execution.
- **AI orchestration:** `:core:ai-api`, `:platform:ai-local` and `:data:ai-cloud` are named, but no explicit application-level AI orchestrator implementation module is listed. Proposed owner: `:data:ai-orchestration` (or a narrowly scoped AI application module) coordinates stages, checkpoints and consent policy without containing model runtimes. Decide before module creation.
- **Subtitle rendering:** P0-008 requires a renderer adapter but the central inventory does not consistently name its platform owner. Decide between `:platform:subtitle-renderer` and an adapter inside `:platform:playback`; do not let UI own rendering internals.
- **Playback persistence:** P0-005 assigns playback state/history persistence, but the concrete repository implementation and transaction boundary between `:platform:playback`, `:data:database` and `:data:library` need an explicit port. The player service must not write DAOs directly.
- **Database ownership:** P0-004 lists domain entities and ownership; P0-003 lists a central `:data:database`. Confirm that database schema/DAOs are centralized while feature-specific repositories own mapping and policy, rather than duplicating entity definitions in feature modules.
- **Preferences:** P0-003 has preferences API/data modules; P0-009 adds playback/audio preferences. All settings should have one schema/migration owner, with feature-specific typed models and no duplicated preference stores.
- **Security/vault:** security modules are present in the architecture but vault authentication, recovery and release scope remain open. Avoid building a false-security feature before its threat model is approved.

### 4.4 Required module graph gate

Before implementation, publish a machine-checkable module graph (Gradle project paths and allowed edges), identify every module's public API, and define dependency validation in CI. The initial implementation should not create every proposed module blindly; create stable boundaries in dependency order and justify each module.

## 5. Cross-domain API ownership and contracts

| Capability | Contract owner | Implementation owner | Main boundary |
|---|---|---|---|
| Media identity and metadata | `:core:media-model` | `:data:library` + `:platform:storage` | Stable VideoId; opaque source references |
| Library queries and scan commands | `:core:library-api` | `:data:library` | No Android storage types in domain |
| Media discovery and permission access | Storage ports referenced by library API | `:platform:storage` | MediaStore/SAF and Android permission APIs |
| Playback commands/state/session | `:core:playback-api` | `:platform:playback` | Service owns player/session lifecycle |
| Playback history/preferences | Playback-owned repository port (to define) | `:data:database` + playback repository adapter | No DAO access from UI or player renderer |
| Subtitle documents/cues and operations | `:core:subtitle-api` | `:data:subtitle` | Non-destructive source and derived documents |
| Subtitle rendering | Subtitle renderer contract | `:platform:subtitle-renderer` or playback adapter (decision open) | Render callbacks are session-generation safe |
| AI requests, stages and provider capabilities | `:core:ai-api` | AI orchestrator + local/cloud adapters | Consent, provenance and uncertainty explicit |
| Audio track/output capabilities | Playback/audio contracts; final split to define | `:platform:playback` and audio-output adapter | No platform route objects in domain |
| Preferences | `:core:preferences-api` | `:data:preferences` | Single durable settings owner |
| Vault/security | `:core:security-api` | `:data:security` | Keys and secrets excluded from ordinary library data |

Every contract must define: stable identifiers, ownership/lifetime, threading/suspension, cancellation, typed failures, idempotency, stale-event handling, persistence semantics, permission/consent preconditions and test seam. Concrete Kotlin signatures are an implementation-stage deliverable after these contracts are approved.

## 6. Domain data model reconciliation

### 6.1 Canonical entities

P0-004 defines the baseline entities: `Video`, `MediaReference`, `StorageVolume`, `Folder`, `ScanRoot`, `PermissionGrant`, `ScanSession`, `ScanIssue`, `PlaybackHistory`, `PlaybackPreference`, `Favorite`, `SubtitleDocument`, `SubtitleCue`, `SpeakerLabel`, `TranscriptSegment`, `AIJob`, `AIJobStage`, `UserSettings` and `VaultEntry`.

Ownership and lifecycle:
- Library owns canonical Video identity, folder membership, favorites and scan diagnostics.
- Storage platform owns live Android grants and storage handles; the database stores grant provenance/status metadata, not an authoritative copy of Android permission.
- Playback owns session state and durable history/preferences.
- Subtitle owns document/cue lifecycle and derived subtitle assets.
- AI owns job/stage/transcript provenance and per-video pseudonymous speaker labels.
- Security owns vault metadata and protected-file/key lifecycle, separate from ordinary library records.
- Preferences owns typed user settings.

### 6.2 Identity and relationships

- `VideoId` is stable OS identity and is not derived solely from filename or path.
- A Video can have multiple `MediaReference` records (for example MediaStore and SAF views); provider IDs are scoped to their provider/volume.
- `SubtitleDocument` is associated with a Video where association is reliable; external source documents retain opaque SAF references or app-owned copies.
- `SubtitleCue` belongs to a document and uses a defined integer time unit; speaker/confidence references are optional and must not imply certainty.
- `SpeakerLabel` is a pseudonymous per-video label, not a real-world identity. A speaker label must be scoped to its video/job provenance.
- `TranscriptSegment` records source language/text, timing, provenance and uncertainty; translated text must be represented as a separate derived value/document, not overwrite the source transcript.
- `AIJob` and `AIJobStage` link to the source Video and selected audio track/source reference, with model/provider version, status and safe checkpoints.
- `PlaybackHistory` refers to stable VideoId and a resolvable media reference, not a transient Media3 index or Android object.
- `VaultEntry` must not leak plaintext paths, keys or secret metadata into normal library tables.

### 6.3 Missing data-contract decisions

The existing entity list is a logical model, not a complete relational schema. Before implementation, define:
1. Foreign-key and delete/restrict/cascade behavior for Video, MediaReference, SubtitleDocument, SubtitleCue, TranscriptSegment, SpeakerLabel and AIJob.
2. Whether consent is a dedicated durable entity (recommended: scoped `CloudConsentRecord`) rather than a loose reference string; define expiry, provider, purpose, payload categories, timestamp, revocation and audit retention.
3. Explicit source/derived lineage for transcript, translation, edited subtitle and exported file.
4. Stable audio-track preference matching without persisting transient Media3 group/index identifiers.
5. Retention and deletion controls for transcripts, AI temporary artifacts, cached thumbnails and scan diagnostics.
6. Conflict handling when multiple references resolve to the same Video or a file is replaced at the same path.
7. Migration, backup/restore and corruption recovery behavior for every durable entity.

Room remains a leading candidate, not an approved technology choice. DataStore remains a candidate for settings; both require API 26, migration, performance and recovery validation.

## 7. Storage, permission, security and privacy boundaries

### 7.1 Discovery

- Use MediaStore for indexed media visibility permitted by the current Android version/target SDK.
- Use SAF only for user-selected documents/tree locations and preserve persisted grant lifecycle.
- Combine results through reconciliation; avoid duplicate presentation but never silently merge ambiguous files or delete either source.
- Support incremental scans, checkpoints, pause/resume/cancel, process-death recovery, scan issue reporting and bounded traversal.
- Treat limited/selected access, denied permissions, provider failure, removed storage and revoked SAF grants as explicit states.
- Do not claim access to protected Android/data or Android/obb, another app's sandbox, arbitrary root paths or inaccessible providers.
- Do not use MANAGE_EXTERNAL_STORAGE as a shortcut around scoped-storage rules.
- A SAF provider may be cloud-backed; the product must not misrepresent remote content as guaranteed offline media.

### 7.2 Permission model

Permission behavior depends on OS version and target SDK. The adapter must handle API 26–28 legacy shared-storage permission behavior, API 29 scoped-storage transition, API 30–32 restrictions, API 33 granular media permissions and API 34+ selected/partial media access where applicable. Request only the permission needed for the action; explain it; re-check after Settings return, process recreation and before resuming a scan.

### 7.3 Privacy and logging

- No raw audio, raw video, transcript text, full private path, private URI, authentication token, API key or consent secret in logs/analytics/crash metadata.
- Diagnostics use typed error codes and privacy-safe technical metadata only.
- Ordinary playback and local library operations must not upload media-derived data.
- Cloud consent must be enforced at the provider boundary, not merely by hiding a UI button.
- Model downloads require integrity/signature verification, license acceptance where applicable, safe rollback and storage accounting.
- Protected/DRM content restrictions must not be bypassed for AI extraction.
- Vault requires an explicit threat model, cryptographic/key lifecycle review and recovery decision before implementation or security claims.

## 8. Playback, audio and lifecycle integration

### 8.1 Ownership

- A single playback service/platform owner controls the active Media3 player, MediaSession, foreground notification and session lifecycle.
- Compose screens/Activity are clients and may attach/detach without creating competing players.
- Playback state is exposed as immutable contract state/events.
- Library scanning, subtitle editing, AI and cloud operations cannot own or recreate the active player.
- Audio focus, wired/Bluetooth route changes, decoder fallback, PiP and background behavior are handled at platform/service boundaries and obey Android API-specific policy.

### 8.2 Generation and stale-event protection

Every media replacement or logically new playback session increments a monotonic session/media generation. Async callbacks, track changes, subtitle render callbacks, audio route events, decoder recovery and persistence snapshots must carry the generation/session token. A result from an older generation is ignored and cannot mutate the current item.

The generation token is runtime-scoped; it is not a permanent media identifier. Stable VideoId and track preference are separate concepts. User actions that supersede an automatic resume/interruption action must invalidate that pending action.

### 8.3 Audio contract

- Track IDs exposed to UI are session-scoped; Media3 group/index values are never treated as durable identifiers.
- Track preference resolution uses stable metadata conservatively; ambiguous matches ask the user or fall back safely.
- Codec support is a measured container/codec/profile/device/API matrix, not a blanket promise.
- Hardware/software decoder fallback is bounded, observable and preserves position/settings when safe.
- Audio delay and subtitle delay are separate transforms.
- Audio output/effects are capability-gated; clean baseline audio remains available if an effect fails.
- AI audio extraction resolves an authorized source track separately and never captures or mutates live rendered output.

### 8.4 Playback priority and resource governance

Priority order:
1. Active playback continuity, A/V sync and input responsiveness.
2. Player-critical subtitle rendering, audio output and essential library UI.
3. User-visible foreground operations.
4. Background library indexing and thumbnail work.
5. AI inference/model loading and nonessential maintenance.

AI and scanning must yield/pause at safe boundaries under memory pressure, thermal pressure, battery constraints, playback underruns or frame drops. Model loading must not compete with decoder initialization. No numeric RAM/CPU/thermal budget is approved until measured on representative API 26+ devices.

## 9. Subtitle and AI integration

### 9.1 Subtitle engine

- SRT and WebVTT are the initial P0 text-format baseline.
- ASS/SSA are planned professional capability P1 with a disclosed safe subset until fidelity is validated.
- Bitmap/image subtitle tracks use the media pipeline; OCR remains out of baseline unless separately approved.
- Encoding detection must be reversible/previewable; ambiguous encoding asks the user.
- Persian/Arabic RTL, mixed RTL/LTR, Unicode shaping and punctuation must use correct platform text/Bidi behavior; never reverse strings manually.
- Subtitle delay is a presentation transform and must not rewrite source timestamps.
- External source files remain untouched; editing produces an app-owned derived document or explicit exported copy.
- SRT/VTT export must round-trip test; SAF import/export and revoked permission must be handled.
- Subtitle renderer exceptions must not crash or stop playback.

### 9.2 AI pipeline

The logical pipeline is audio-source resolution → extraction/decode → preprocessing/VAD → ASR → spoken-language identification → speaker diarization → timestamp alignment → faithful translation → subtitle composition/validation → user review/export. Providers may combine stages but must declare actual capabilities and preserve provenance.

- Local is preferred where a supported model can run within device/resource limits.
- Local-only requests must not silently switch to cloud.
- Cloud route requires fresh job-scoped consent and a visible provider/data-scope disclosure.
- If diarization or word timing is unavailable, state that capability is unavailable; do not fabricate speaker labels or precision.
- Confidence scores from different providers are not directly comparable without calibration.
- Overlapping speakers may overlap in time; do not force a false single-speaker assignment.
- Source transcript, translated transcript, edited cues and exported subtitle remain distinct and traceable.
- No AI job starts merely because a video is opened or played.

### 9.3 AI failure isolation

AI failure, model download failure, unsupported language, revoked consent, cloud outage or insufficient memory must not block local playback, damage the source media or erase already completed subtitle output.

## 10. API 26+ and device capability strategy

- API 26 is the minimum deployment floor, not a promise that every feature behaves identically on every device.
- Every AndroidX, Media3, database, WorkManager, inference runtime and native dependency must be checked for minSdk/ABI support before selection.
- Use capability discovery for decoder/profile, memory headroom, CPU/accelerator availability, storage, thermal state, audio route and API features.
- Define constrained, balanced and capable runtime profiles from measured capabilities, not device marketing names alone.
- AI model availability is independent from playback compatibility. A device may be fully supported for playback but unsupported for a particular local AI model.
- Optional features are disabled or explained when unsupported; core local playback remains available.
- Test API 26 baseline plus newer Android versions, OEM variants, removable storage, SAF providers, rotation, PiP, wired/Bluetooth/speaker output and constrained-memory conditions.

## 11. Consolidated ADR register

No ADR below is considered finally accepted solely by this integration document.

| ADR | Topic | Owner | Options | Recommended direction | Decision gate | Risk if unresolved |
|---|---|---|---|---|---|---|
| ADR-001 | Gradle modularization | Architecture lead / product owner | Proposed capability/feature modules; single app module; alternative grouping | Real modules with enforceable inward dependencies; create incrementally | Before Stage 1 | Coupling and expensive restructuring |
| ADR-002 | Playback engine/session | Playback lead | Media3 service adapter; alternative player engine | Media3 behind playback API, service owns player/session | Before playback implementation | Lifecycle regressions, duplicate players |
| ADR-003 | Storage adapter | Library/platform lead | MediaStore + SAF; broader file access | MediaStore + user-authorized SAF only | Before scanner implementation | Missing media, privacy/policy violations |
| ADR-004 | AI provider architecture | AI lead / product owner | Local-only; local-first with optional cloud; cloud-first | Provider-neutral local-first; cloud only with explicit job consent | Before AI implementation | Privacy leakage or unsupported devices |
| ADR-005 | Non-destructive data | Data lead | In-place edits; app-owned derived documents | Preserve source; derived editable documents and explicit export | Before subtitle editor | User data loss |
| ADR-006 | Dependency injection | Architecture lead | Hilt; manual/constructor injection; lightweight alternative | Constructor injection and explicit composition; choose framework after build/test spike | Stage 1 infrastructure | Build overhead or hidden coupling |
| ADR-007 | Persistence | Data lead | Room; alternative SQLite/data layer | Room is leading candidate; validate migrations, API 26, scale and recovery | Stage 1 prototype | Migration/performance/data-loss risk |
| ADR-008 | AI runtime/model distribution | AI lead / product owner | Local runtime/model families; cloud provider; hybrid | No vendor/model commitment until quality, license, size, language and benchmark evaluation | Before Stage 7 model integration | Licensing, size, accuracy, device failure |
| ADR-009 | AI orchestration module | Architecture lead / AI lead | Orchestration in app; data:ai-orchestration; capability-specific use cases | Dedicated narrow orchestration owner; no orchestration logic in UI or provider adapters | Before module graph freeze | Split ownership, duplicated policy |
| ADR-010 | Subtitle renderer ownership | Playback/subtitle leads | Separate platform renderer; adapter inside playback | Keep renderer behind contract; choose module boundary based on Media3 integration test | Before subtitle implementation | UI/platform leakage and lifecycle bugs |
| ADR-011 | Consent persistence | Security/privacy + AI lead | Ephemeral UI state; durable scoped consent record | Dedicated scoped record with revocation and audit semantics | Before cloud AI implementation | Consent cannot be enforced/reconstructed |
| ADR-012 | Background behavior | Product owner / playback lead | Foreground-only; background video/audio modes; audio-only | Decide explicit default and notification/PiP behavior under Android policy | Before Stage 5 release scope | Unexpected playback, policy violations |
| ADR-013 | Vault scope/security | Product owner / security lead | Defer; secure vault in v1; remove | Do not implement until authentication, recovery and threat model approved | Before Stage 9 | False security and data loss |
| ADR-014 | Music library and monetization | Product owner | Video-only; first-class music; ads/ad-free/other | Keep video-first; defer monetization decision | Before release planning | Scope creep or business mismatch |
| ADR-015 | OCR/tablet/foldable scope | Product owner | P0; P1/P2; out of v1 | Keep OCR out of P0; other form factors deferred pending target decision | Before Stage 6/release scope | Unbounded scope and test matrix |

## 12. Contradictions, resolutions and evidence

| Potential conflict | Cross-document finding | Resolution in this baseline |
|---|---|---|
| Offline playback vs cloud AI | P0-002 excludes network video playback; P0-007 allows optional cloud AI | Separate concerns: local playback is always offline-capable; cloud AI is optional, explicit and consent-gated |
| Legacy HTTP playback vs local-only product | P0-001 reports HTTP(S) support in legacy README | Exclude from redesigned product unless owner changes scope |
| Package architecture vs real modules | P0-001 confirms only `:app`; P0-003 proposes Gradle modules | Preserve legacy branch/code; build new modular architecture only after approval |
| Full-device scan promise vs Android storage limits | P0-001 reports old scan depth/cap; P0-006 defines MediaStore/SAF permissions | Promise only discoverability within granted platform scope; disclose partial access |
| AI requirements vs model capability | P0-002 requires diarization/language/timing; P0-007 requires provider capability declarations | Product requirement is pipeline capability; no single model is assumed to provide every stage |
| Subtitle edit vs source safety | P0-004/P0-008 require durable docs and non-destructive edits | Derived app-owned document/export; original file unchanged |
| Playback state vs UI lifecycle | P0-003/P0-005 assign player to service | UI attaches as client; service/session owns runtime and generation |
| Audio/AI processing vs playback priority | P0-007/P0-009 | AI extraction is separate and yields to playback; no live renderer capture |
| Room/Hilt as assumed decisions | P0-003 explicitly leaves ADR-006/007 open | Remain open; Room candidate, DI undecided |
| ASS/SSA/OCR scope | P0-008 distinguishes P1 safe subset and OCR outside P0; P0-002 leaves OCR open | SRT/VTT P0; ASS/SSA staged P1; OCR requires separate approval |

No unresolved direct conflict was found between the nine documents on the core offline/local-first product direction. The main risks are incomplete ownership contracts and open product decisions listed above.

## 13. Implementation sequence and dependency gates

This is a proposed sequence, not authorization to start coding:

1. **Stage 1 — Foundation:** approve module graph and ADRs needed for foundations; create Gradle convention/version catalog baseline, app composition shell, dependency checks and test infrastructure. No feature logic in `:app`.
2. **Stage 2 — UI system:** approve navigation and complete screen flows; implement design tokens, RTL foundations, accessibility and responsive player/library layouts against stable contracts.
3. **Stages 3–4 — Library and scanner:** implement media identity and persistence, storage adapters, permission flows, reconciliation, scan lifecycle, diagnostics and large-library tests.
4. **Stage 5 — Playback:** implement playback API, service/session, player UI adapter, audio focus, track selection, rotation, PiP/background policy and decoder recovery. Playback must be independently usable without AI.
5. **Stage 6 — Subtitle engine:** implement SRT/VTT parser, renderer, track matching, timing, style, editor and non-destructive import/export.
6. **Stage 7 — AI subtitles:** first prove local model/runtime feasibility, language/diarization quality, license and resource budgets; then integrate provider-neutral stages and optional consent-gated cloud.
7. **Stage 8 — Audio advanced capabilities:** measured codec matrix, effects and advanced audio controls; only ship validated combinations.
8. **Stage 9 — Security/settings:** implement only approved vault/security scope and settings; threat model and recovery before vault release.
9. **Stages 10–11 — Integration/release:** regression, performance, privacy, accessibility, device matrix, migration and release gates.

**Dependency principle:** domain contracts and test seams precede implementations; platform adapters precede UI wiring; playback baseline precedes AI integration; model/runtime selection follows device benchmarks and license review. No AI or scanner background task may be allowed to destabilize the player.

## 14. Cross-cutting acceptance gates

A feature is not complete because its screen or class exists. It must pass the relevant tests and the following shared gates:

- **Offline gate:** with network disabled, accessible local videos remain discoverable and playable; no required cloud dependency exists.
- **Permission gate:** denied, partial, revoked and restored permissions produce accurate states and never falsely claim full scan coverage.
- **Identity gate:** duplicate references do not create duplicate visible videos under normal reconciliation; ambiguous matches are not silently merged.
- **Lifecycle gate:** rotation, navigation, process recreation, interruption, route changes and stale callbacks do not create duplicate players or corrupt current state.
- **Non-destructive gate:** source media and external subtitle files remain unchanged unless the user explicitly performs a confirmed file operation.
- **Privacy gate:** no media-derived payload leaves device without valid scoped consent; logs exclude sensitive content and paths.
- **AI integrity gate:** unsupported model capabilities are reported honestly; uncertainty and source/translation provenance survive save/export.
- **Resource gate:** playback continuity takes priority; background work yields under measured memory, thermal and playback-pressure signals.
- **Compatibility gate:** API 26 baseline and representative newer devices pass capability-specific tests; unsupported features fail gracefully.
- **Regression gate:** preserve and re-test previously reported strengths (smooth playback, double-tap seeking, brightness/volume gestures, fullscreen and touch lock) and explicitly reproduce/fix reported scanner, UI and orientation weaknesses.
- **Release gate:** codec/language/model support is advertised only for validated combinations; all P0 acceptance tests and privacy/security checks pass.

## 15. Phase 0 exit criteria

Phase 0 documentation is ready for product-owner review only when:

- all nine source documents have been reconciled in this baseline;
- product scope and offline/cloud boundary are accepted;
- the module inventory, dependency directions and ambiguous module owners are accepted;
- data identity, relationships, retention and migration contracts are sufficiently defined;
- playback, scanner, subtitle, audio and AI API ownership is agreed;
- security/privacy boundaries and scoped cloud consent are agreed;
- API 26+ capability strategy and constrained-device priorities are agreed;
- open ADRs are either decided or explicitly accepted as deferred with an owner and deadline;
- the user approves the baseline and explicitly authorizes Stage 1.

**Remaining before implementation:** product-owner approval plus decisions on the release-critical open items (especially module graph/ownership, consent persistence, playback background defaults, persistence/DI strategy and any feature scope that changes v1).

## 16. Verification and implementation status

- Nine source documents were fetched from `redesign/phase-0-architecture` for this integration review.
- This document is a cross-document design audit and recommendation set.
- No application Kotlin/Java source, Gradle module, database schema, UI, playback service, scanner, subtitle engine, AI runtime or codec implementation was created by this document.
- No Gradle sync/build, unit test, instrumentation test, APK build, emulator run, physical-device test, codec fixture, model benchmark or performance benchmark was executed as part of this documentation task.
- GitHub branch comparison is recorded separately in the task report after this document is committed.

**Final status:** Phase 0 design documents are consolidated; the architecture remains **proposed and pending explicit product-owner approval**. Stage 1 implementation is not authorized by this commit.
