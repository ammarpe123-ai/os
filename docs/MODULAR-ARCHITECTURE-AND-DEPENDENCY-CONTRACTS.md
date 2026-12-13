# OS Modular Architecture & Dependency Contracts

**Document ID:** OS-P0-003  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed architecture baseline — requires product-owner approval  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Architecture goals

The redesigned OS architecture must:

1. Keep playback reliable even if scanning, subtitles, AI or cloud services fail.
2. Keep local playback fully independent from network access.
3. Enforce real Gradle module boundaries and one-way dependencies.
4. Keep Android framework and vendor-specific APIs behind platform/data adapters.
5. Keep UI replaceable and prevent UI lifecycle from owning playback lifecycle.
6. Make AI providers replaceable and cloud processing explicitly consent-gated.
7. Support API 26+ while handling version-specific platform capabilities.
8. Permit isolated tests for domain rules, media parsing, storage access, playback orchestration and AI pipelines.
9. Avoid both a monolithic `:app` module and an oversized generic `:core` module.
10. Make failure states, permissions and data ownership explicit.

Architecture quality is not measured by the number of modules. A module is justified only when it owns a stable responsibility, a meaningful API or an independently testable implementation.

## 2. Architectural style

**Recommended style:** modular Android application, feature-oriented presentation, capability-oriented domain contracts, ports-and-adapters for platform/infrastructure, unidirectional UI state flow.

- Presentation modules own screens, UI state and user interaction.
- Domain/capability modules own business rules and stable contracts.
- Data/platform modules implement those contracts using Android APIs, databases and media engines.
- The application module is the composition root. It wires implementations and launches the application; it must not become a business-logic container.
- Background work is coordinated through explicit use cases and platform schedulers.
- Cross-feature communication occurs through narrow contracts or navigation events, never by directly reaching into another feature's implementation.

## 3. Proposed Gradle module inventory

The following is the target module map. Modules are proposed and must be created incrementally only after Phase 0 approval.

### 3.1 Application and presentation

| Module | Responsibility | Must not own |
|---|---|---|
| `:app` | Application entry point, navigation host, dependency composition, app-level lifecycle wiring | Business rules, scanner implementation, playback engine, AI logic |
| `:core:designsystem` | Design tokens, typography, colors, reusable visual components, theme and RTL foundations | Feature-specific business logic |
| `:feature:home` | Home/dashboard presentation and orchestration of home summaries | Direct database or MediaStore access |
| `:feature:library` | Library, folders, search, filters, sorting and scan-status UI | Scanner implementation or raw storage access |
| `:feature:player` | Player screen, gestures, controls and playback UI state | Owning the playback service/player lifetime |
| `:feature:subtitles` | Subtitle selection, style, delay, editing and export UI | Speech recognition or parser implementation |
| `:feature:ai-subtitles` | AI job setup, progress, review, speaker labels and generated subtitle UI | Model execution or cloud networking |
| `:feature:settings` | Settings, preferences, diagnostics and permission explanation UI | Direct preference/database implementation |
| `:feature:private-vault` | Private-vault screens and user flows | Cryptographic primitives or raw file-system policy |

### 3.2 Capability contracts and domain

| Module | Responsibility | Must not own |
|---|---|---|
| `:core:common` | Small, stable primitives: dispatching abstractions if needed, result/error primitives, clock and ID interfaces | Feature-specific models or Android UI |
| `:core:media-model` | Shared media identifiers and immutable media metadata models | Android Uri implementation details, UI models |
| `:core:library-api` | Library queries, folder/scan commands, library repository contracts and library-specific use-case interfaces | Room, MediaStore or SAF implementation |
| `:core:playback-api` | Playback commands/state/events and session-facing contracts | ExoPlayer/Media3 concrete classes |
| `:core:subtitle-api` | Subtitle domain models, parser/renderer/editor/export contracts | UI and AI model implementation |
| `:core:ai-api` | AI job, transcript, segment, speaker and provider contracts; consent and capability requirements | Concrete model SDKs, network clients |
| `:core:security-api` | Vault and protected-file contracts, access policy interfaces | Concrete encryption/storage implementation |
| `:core:preferences-api` | Typed settings contracts and preference models | DataStore implementation |

These API modules must remain small. A contract belongs here only if more than one implementation or module genuinely needs it.

### 3.3 Data and platform implementations

| Module | Responsibility | Implements |
|---|---|---|
| `:data:library` | Library repository orchestration, indexing policy, deduplication and scan-session persistence | `:core:library-api` |
| `:data:database` | Database entities, DAOs, migrations and database provider | Internal data persistence contracts |
| `:platform:storage` | MediaStore, Storage Access Framework, Android URI and permission adapters | Storage ports used by library/data |
| `:platform:playback` | Media3/ExoPlayer integration, decoder selection, MediaSessionService and player lifecycle | `:core:playback-api` |
| `:data:subtitle` | Subtitle parsing, encoding detection, synchronization, styling data and export implementations | `:core:subtitle-api` |
| `:platform:ai-local` | Local inference runtime/model adapters, device resource checks and model lifecycle | `:core:ai-api` |
| `:data:ai-cloud` | Optional remote AI provider adapters, network transport and cloud job mapping | `:core:ai-api` |
| `:data:security` | Vault encryption, protected file storage and key lifecycle implementation | `:core:security-api` |
| `:data:preferences` | Persistent settings implementation | `:core:preferences-api` |
| `:platform:work` | WorkManager/background execution adapters and constraints | Scheduling ports/use cases |
| `:core:testing` | Shared test fixtures, fakes and test utilities only | Test source sets; must not be a production dependency |

A module may be split further only when a distinct lifecycle, dependency set, security boundary or testing need justifies it.

## 4. Dependency direction

### 4.1 High-level graph

```mermaid
flowchart TB
    APP[":app — composition root"]
    subgraph UI["Presentation"]
      HOME[":feature:home"]
      LIBUI[":feature:library"]
      PLAYERUI[":feature:player"]
      SUBUI[":feature:subtitles"]
      AIUI[":feature:ai-subtitles"]
      SETTINGS[":feature:settings"]
      VAULTUI[":feature:private-vault"]
      DS[":core:designsystem"]
    end
    subgraph API["Capability contracts"]
      LIBAPI[":core:library-api"]
      PLAYAPI[":core:playback-api"]
      SUBAPI[":core:subtitle-api"]
      AIAPI[":core:ai-api"]
      SECAPI[":core:security-api"]
      PREFAPI[":core:preferences-api"]
      MODEL[":core:media-model"]
    end
    subgraph IMPL["Infrastructure adapters"]
      LIBDATA[":data:library"]
      DB[":data:database"]
      STORAGE[":platform:storage"]
      PLAY[":platform:playback"]
      SUB[":data:subtitle"]
      LOCALAI[":platform:ai-local"]
      CLOUDAI[":data:ai-cloud"]
      SECURITY[":data:security"]
      PREF[":data:preferences"]
      WORK[":platform:work"]
    end

    APP --> UI
    APP --> IMPL
    HOME --> LIBAPI
    LIBUI --> LIBAPI
    PLAYERUI --> PLAYAPI
    PLAYERUI --> SUBAPI
    SUBUI --> SUBAPI
    AIUI --> AIAPI
    SETTINGS --> PREFAPI
    VAULTUI --> SECAPI
    UI --> DS
    LIBAPI --> MODEL
    PLAYAPI --> MODEL
    LIBDATA --> LIBAPI
    LIBDATA --> DB
    LIBDATA --> STORAGE
    PLAY --> PLAYAPI
    SUB --> SUBAPI
    LOCALAI --> AIAPI
    CLOUDAI --> AIAPI
    SECURITY --> SECAPI
    PREF --> PREFAPI
    WORK --> LIBAPI
    WORK --> AIAPI
```

The graph is conceptual: implementation modules depend on their contracts; the application composition root binds implementations. UI features do not import concrete infrastructure modules.

### 4.2 Allowed dependency rules

1. `:app` may depend on feature entry points and implementation modules for composition only.
2. A feature may depend on its own capability API, shared design system, common primitives and narrowly required read-only APIs from another capability.
3. Feature A must not import Feature B's implementation package or internal classes.
4. API/domain modules must not depend on feature, Android UI, database, network or concrete player SDK modules.
5. Infrastructure implementations depend inward on the contracts they implement, not the reverse.
6. `:core:media-model` contains platform-neutral identifiers and metadata. Android `Uri` types stay in platform adapters.
7. `:core:common` must not become a dumping ground. New types require an owner and a reason to be shared.
8. No cyclic Gradle project dependencies are allowed.
9. No runtime service locator or global mutable singleton as a shortcut around module boundaries.
10. Dependency injection framework choice is intentionally deferred to ADR-006; constructor injection and explicit composition remain the design requirement regardless of framework.

### 4.3 Forbidden dependency examples

- `:core:ai-api` → `:data:ai-cloud` (contract cannot depend on provider).
- `:core:playback-api` → Media3 concrete player classes.
- `:feature:library` → `:platform:storage` or `:data:database`.
- `:feature:player` → concrete ExoPlayer instance or database DAO.
- `:feature:ai-subtitles` → cloud SDK, HTTP client or local model runtime.
- `:data:library` → `:feature:library`.
- `:app` → feature internal ViewModel implementation details outside declared entry points.
- `:core:common` → any feature module.

## 5. Runtime boundaries and ownership

### 5.1 Playback lifecycle

- Playback engine and active media session are owned by the playback platform layer/service, not by a Compose screen or Activity.
- The player screen attaches/detaches as a presentation client.
- Screen recreation, rotation, navigation and process backgrounding must not accidentally create competing player instances.
- Playback state is exposed through `:core:playback-api` as immutable state/events.
- MediaSession and notification/system controls are handled by the playback service boundary.
- UI receives commands through the playback contract; it never calls Media3 directly.
- Playback must continue to work when AI, library scanning or optional cloud services are unavailable.

### 5.2 Library and scanning lifecycle

- Storage adapter owns Android-specific MediaStore/SAF interactions and permission translation.
- Library data layer owns scan orchestration, canonical media identity, deduplication, indexing policy and scan diagnostics.
- Database implementation owns persistence and migrations.
- UI requests scans and observes scan status through library contracts.
- A scan is cancellable/recoverable where possible and must never block the main thread.
- Revoked permission or unavailable removable storage is represented as an explicit state, not as deletion of the indexed media record.
- Android storage access is limited to locations and media for which the app has valid access; the product must not promise access to every protected directory.

### 5.3 AI and subtitle pipeline

The AI pipeline is a sequence of independently testable stages:

1. Media audio extraction / decoding adapter.
2. Speech activity and segmentation.
3. Speech-to-text.
4. Spoken-language identification.
5. Speaker diarization.
6. Word/segment alignment.
7. Translation into the selected target language.
8. Confidence and uncertainty annotation.
9. Subtitle composition and timing validation.
10. User review, edit and export.

Not every model needs to run in exactly this order; the orchestration contract must support provider-specific pipelines while preserving the required outputs.

- `:core:ai-api` defines provider-neutral request/result contracts.
- Local and cloud providers are replaceable implementations.
- Cloud provider invocation requires explicit user consent and a policy check before any media-derived payload leaves the device.
- The pipeline must not mutate original media.
- Transcript, translated subtitle and speaker labels are separate data assets.
- Low confidence, overlapping speech and inaudible segments must be represented explicitly.
- AI jobs are lower priority than active playback and must respect resource/thermal constraints.
- Failure in any AI stage must not terminate playback.

### 5.4 Database and data ownership

Recommended persistence ownership:
- `:data:database`: database engine, schema, DAOs and migrations.
- `:data:library`: library records and scan-session repository implementation.
- `:data:subtitle`: subtitle document/cue persistence mapping.
- `:data:preferences`: user preferences.
- `:data:security`: vault metadata and encrypted-file/key lifecycle.

A database technology decision is not finalized in this document. Room is a candidate and must be assessed for migrations, API 26 support, testability and query performance before ADR acceptance.

No feature module may issue raw SQL or access DAOs directly.

## 6. Proposed data ownership model

| Data concept | Owner | Notes |
|---|---|---|
| Video identity and metadata | Library capability | Stable identity based on canonical accessible media reference; paths/URIs may change |
| Folder and scan root | Library capability | SAF permission grants must be tracked separately from display names |
| Scan session and diagnostics | Library capability | Includes counters, timestamps, failures and cancellation state |
| Playback history/resume | Playback capability | Per-media state; persistence policy must handle removed media |
| Favorite and user organization | Library capability | Must not alter original media |
| Audio/subtitle track selection | Playback capability | Session-specific state; selected defaults may be persisted |
| Subtitle file/document | Subtitle capability | Original and generated documents remain distinct |
| Subtitle cue | Subtitle capability | Text, timestamps, speaker label and confidence metadata where applicable |
| AI job and stage status | AI capability | Recoverable job state; provider/model/version metadata |
| Speaker label | AI/subtitle capability | Per-video pseudonymous label, never real-world identity |
| User preferences | Preferences capability | Typed and versioned |
| Vault metadata | Security capability | No plaintext secret/key material in ordinary library tables |

## 7. API contract principles

- Expose immutable domain models, not database entities or Android framework objects.
- Use stable IDs and typed commands rather than passing file paths as universal identifiers.
- Represent failure explicitly: permission denied, item unavailable, unsupported format, decoder failure, cancellation, provider unavailable, consent required and corrupted data are distinct outcomes.
- Long-running work exposes progress and cancellation where meaningful.
- UI state is observable and immutable; mutation flows through commands/use cases.
- Avoid exposing implementation-specific exceptions across module boundaries.
- Keep contracts synchronous only for cheap pure operations; I/O and media work must be asynchronous.
- Use structured concurrency and explicit dispatching boundaries.
- Every public API should have a focused unit test and documented lifecycle/ownership semantics.

## 8. Build and dependency governance

- Use Gradle Kotlin DSL.
- Use a Version Catalog for dependency versions.
- Centralize plugin and repository policy.
- Adopt convention plugins only when repeated configuration is demonstrated; do not build a custom build-logic framework prematurely.
- Add module dependency validation (forbidden edges/cycle checks) to CI.
- Add static analysis and formatting checks after tool selection.
- Use dependency locking or another reproducible version strategy before release.
- Keep debug/test tooling out of release artifacts.
- Track third-party licenses and transitive dependencies, especially media codecs and AI models.
- API 26 compatibility must be checked for every runtime dependency and Android API use.

## 9. Testing boundaries

| Layer | Required tests |
|---|---|
| API/domain | Pure JVM unit tests for business rules, IDs, state transitions and error mapping |
| Library data | Repository tests with fake storage and database |
| Storage platform | Instrumentation tests for MediaStore, SAF, permissions, revoked grants and removable media |
| Playback platform | Instrumentation/device tests for Media3 lifecycle, decoder fallback, audio focus, rotation and MediaSession |
| Subtitle | Parser fixtures, Unicode/RTL, malformed files, timing and export round trips |
| AI | Stage-level evaluation sets, provider contract tests, low-confidence and cancellation tests |
| Security | Key lifecycle, encrypted-file integrity, access-control and recovery tests |
| UI | Compose tests for navigation, player controls, accessibility labels and RTL |
| Integration | End-to-end local playback and library workflows with network disabled |

## 10. Architecture decision records

### ADR-001 — Modular feature/capability architecture
**Status:** Proposed  
**Decision:** Use real Gradle modules grouped by presentation features, capability contracts and infrastructure implementations.  
**Reason:** Enforce ownership and prevent the previous single-app-module growth pattern.  
**Consequences:** More build configuration and module wiring; boundaries must remain purposeful.

### ADR-002 — Playback engine isolated behind a platform adapter
**Status:** Proposed  
**Decision:** Keep Media3/ExoPlayer implementation behind `:core:playback-api`; playback lifetime belongs to a service/session boundary, not the UI.  
**Reason:** Protect lifecycle reliability and permit engine replacement/testing.  
**Consequences:** Requires explicit state/event/command contracts and careful service lifecycle tests.

### ADR-003 — Storage access isolated behind a storage adapter
**Status:** Proposed  
**Decision:** Use MediaStore and SAF through `:platform:storage`; library domain never handles raw Android storage APIs.  
**Reason:** Android permission and scoped-storage differences must not leak into UI or business rules.  
**Consequences:** Access coverage is permission-bound; some directories remain inaccessible.

### ADR-004 — Provider-neutral, local-first AI
**Status:** Proposed  
**Decision:** Define provider-neutral AI contracts; local and cloud providers are separate adapters. Cloud requires explicit consent.  
**Reason:** Keep offline playback independent and prevent provider lock-in.  
**Consequences:** Model capability differences must be surfaced; not every language/device can have identical quality.

### ADR-005 — Non-destructive media and subtitle data
**Status:** Proposed  
**Decision:** Keep source media immutable in normal OS workflows; store history, generated subtitles and edits as separate assets.  
**Reason:** Protect user files and enable recovery/export.  
**Consequences:** Requires explicit import/export and storage lifecycle policy.

### ADR-006 — Dependency injection framework
**Status:** Accepted for the current foundation; reassess at the stated migration gate.

**Decision:** Use manual dependency injection with constructor injection and an explicit application composition root. Do not add Hilt, Koin, KSP, generated component graphs or a runtime service locator in the current foundation. The app owns the composition root; Android-independent modules receive dependencies through constructors. Android framework components that cannot use constructor injection directly must receive dependencies through a narrow, explicit factory/provider seam owned by the application/platform boundary.

**Evidence and scope:** The current branch contains one Android application module and four small Kotlin/JVM core modules. The existing runtime graph is still small; the current app container binds one legacy media-library repository. The planned future graph is larger, but most capability and implementation modules do not exist yet. Introducing generated DI now would add plugin/compiler/version alignment and build-configuration surface before there are meaningful scoped graphs to manage.

**Options assessed:**
- **Hilt:** strong Android component integration, generated graph validation and scope support; costs include Gradle/KSP or compiler setup, generated-code diagnostics and additional plugin/dependency coordination across modules.
- **Koin:** runtime DSL and relatively simple setup; adds a runtime framework and makes some graph errors runtime rather than compile-time.
- **Manual/constructor injection:** no framework dependency, direct Kotlin construction, straightforward JVM tests and explicit ownership; requires deliberate composition code and can become verbose as the graph grows.

**Why manual wins now:** It satisfies the already-approved constructor-injection and composition-root rules, is compatible with minSdk 26 without introducing a framework-specific compatibility concern, and is the smallest reversible choice while the implementation graph is still sparse. This is not a permanent ban on Hilt or another framework.

**Implementation rule:** No global mutable singleton, hidden service locator, dependency lookup from feature code, or Android Context in core/domain modules. Prefer immutable graph objects and constructor parameters. Keep Android component creation behind explicit app/platform factories. Do not move business logic into the composition root.

**Reassessment/migration trigger:** Re-evaluate Hilt (or another framework) before the graph becomes difficult to maintain manually, especially when several independent Android component scopes, assisted injection, multibinding/plugin registries, dynamic feature boundaries, or repeated factory boilerplate appear. The review must include a small build/test spike, generated graph validation, startup/build impact, module integration and test ergonomics. Migrate only if measured maintenance benefit exceeds added build/runtime complexity.

**Risks and mitigations:** Manual wiring can omit a binding or create duplicate instances; keep graph construction centralized, immutable and covered by tests. Android services may outlive UI clients; their dependencies must be created at the service boundary and must not be Activity-scoped. Do not claim compile-time graph validation from manual DI.

**Consequences:** No DI framework/plugin/dependency is added now. Existing OsAppContainer is refactored to delegate to an immutable, JVM-testable graph. This first increment wires only the existing library repository; playback service and future scanner/AI bindings are added when their concrete implementations and lifecycle ownership exist.

### ADR-007 — Persistence engine
**Status:** Open  
**Decision:** Room is a candidate, not an approved final selection.  
**Exit evidence:** API 26 compatibility, migration strategy, large-library query performance, test support and corruption recovery.

### ADR-008 — AI model/runtime distribution
**Status:** Open  
**Decision:** No model, SDK or cloud vendor selected.  
**Exit evidence:** License/redistribution, package size, language quality, diarization support, offline behavior, device benchmarks, privacy terms and cost.

## 11. Architecture risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Too many tiny modules | Build complexity and slow iteration | Require clear ownership and meaningful API for each module |
| Generic core becomes a monolith | Coupling returns under a new name | Keep capability APIs separate; review ownership for every shared type |
| Feature-to-feature imports | Cycles and hidden coupling | Enforce Gradle dependency rules and navigation contracts |
| UI owns playback lifetime | Playback stops on rotation/navigation | Service/session owns engine; lifecycle integration tests |
| Storage permission assumptions | Missing videos or false promises | MediaStore + SAF, explicit access diagnostics and permission tests |
| AI competes with playback | Dropped frames, heat, battery drain | Resource tiers, scheduling, throttling and playback priority |
| Cloud processing leaks data | Privacy breach and loss of trust | Consent gate at provider boundary, auditable request policy |
| API 26 dependency incompatibility | Crashes on minimum Android | Dependency/API audit and minimum-version instrumentation |
| Model license incompatibility | Cannot legally ship model | License review before model selection |
| Private vault false security | User data exposure | Threat model and independent security review before release |

## 12. Phase 0 follow-up work

The architecture map does not authorize implementation yet. Remaining Phase 0 design work includes:
- Domain data schema and migration decision.
- Detailed playback service/session state machine.
- Storage permission and scan state machine.
- AI provider contracts and consent/security threat model.
- UI information architecture and complete screen inventory.
- Design system and interaction specifications.
- Performance budgets and benchmark protocol.
- Release, signing, privacy and dependency-license strategy.

## 13. Phase 0 exit gate

Before implementation begins, the product owner must approve:
1. This module inventory and dependency graph.
2. Open ADRs or a documented plan to resolve them.
3. Playback, storage, AI and persistence ownership.
4. Cross-module API contracts.
5. Test boundaries and CI enforcement plan.

**Next task: OS-P0-004 — define core domain entities, identity rules, persistence schema and migration strategy.**

No application source code is changed by this architecture document.
