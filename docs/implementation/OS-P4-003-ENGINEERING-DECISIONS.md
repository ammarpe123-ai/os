# OS-P4-003 — Engineering Decisions and Validation Gate

**Date:** 2026-12-02  
**Base branch:** `redesign/phase-0-architecture`  
**Working branch:** `work/os-p4-003-engineering-decisions`  
**Baseline commit:** `12452df82e05a124d6a0e4bad99771145433a62c`  
**Status:** Engineering direction recorded; build validation remains open.

## 1. Product boundary confirmed

The product owner confirmed that OS is a **video-only local media player**. Audio/music library features, network streaming/catalogues, SMB/DLNA/FTP, website downloads and unrelated content-service features are not part of the current product scope.

Video playback, local library/folders, playback history and queue, subtitles, picture-in-picture, playback controls and the local-first AI subtitle pipeline remain within the product direction described by the product requirements. Optional cloud AI must remain separately consent-gated. No media-derived payload may leave the device without explicit user consent.

This record does not claim that every listed capability is implemented or release-ready.

## 2. Engineering decisions

### ED-001 — Architecture style

**Decision:** Retain a modular Android application with capability contracts, feature-oriented presentation and platform/data adapters. Keep dependency direction inward and the application module as composition root.

**Implementation policy:** Create modules incrementally when they have a stable responsibility and meaningful API. The target module map is a direction, not a requirement to create every proposed module immediately. Avoid speculative module proliferation.

**Reason:** This preserves replaceability and test seams without imposing unnecessary Gradle complexity before the relevant feature exists.

### ED-002 — Dependency injection

**Decision:** Retain the existing manual constructor-injection and explicit composition-root approach. Do not add Hilt, Koin, KSP or generated DI in this stage.

**Reason:** The current concrete graph is still small and the existing architecture ADR-006 already documents this choice and its reassessment triggers. Reconsider a framework only when independent Android scopes, multibinding, assisted injection or repeated factory boilerplate create measurable maintenance cost.

### ED-003 — Persistence

**Decision:** Do not add a persistence framework until the production repository contracts and data ownership are stable. Room remains the leading candidate for structured library/history/index data, but ADR-007 remains open pending an API 26, migration, query-performance, testability and corruption-recovery spike. DataStore is the preferred candidate for typed user preferences, but must be introduced with the preferences capability rather than as an unused dependency.

**Reason:** Adding persistence libraries before agreeing the schema and repository boundaries risks migrations and unused dependencies.

### ED-004 — Playback ownership

**Decision:** Media3 remains the playback engine for the current migration. Its lifecycle must move behind a platform playback adapter and service/session boundary; Compose screens and Activity must not own the engine lifecycle. The new playback API is not considered integrated until a production adapter is wired and lifecycle tests pass.

**Reason:** Preserve the proven engine while separating its implementation from UI and domain contracts.

### ED-005 — Library and storage ownership

**Decision:** Keep MediaStore and SAF access behind platform storage adapters; keep indexing, identity, reconciliation and repository policy in the library/data layer. Do not promise unrestricted access to every device directory. Preserve unavailable/revoked access as an explicit state rather than silently deleting indexed records.

**Reason:** Respect Android scoped-storage and permission behavior while keeping library behavior testable.

### ED-006 — AI and subtitles

**Decision:** Keep provider-neutral AI contracts and a local-first pipeline. Local inference and cloud providers remain separate implementations. Cloud use requires an explicit consent action at the provider boundary. AI work must be lower priority than active playback and must not be required for ordinary playback.

**Unresolved:** No AI model/runtime/vendor is selected. Model choice requires license, package-size, language quality, diarization, device performance, offline behavior, privacy and cost evaluation.

### ED-007 — Scope and release discipline

**Decision:** Prioritize a stable, complete video-player core over speculative feature breadth. Release-critical behavior includes local playback, reliable library access, playback lifecycle/state, subtitle basics, permissions, orientation and recovery from interruptions. Advanced AI, vault, OCR and other expensive capabilities must not block a validated core release unless a product-critical dependency is demonstrated.

## 3. Current validation facts

At the time this record was created, the baseline commit was `12452df82e05a124d6a0e4bad99771145433a62c`.

- GitHub Actions push workflow runs for that exact SHA: none returned.
- Combined commit statuses for that SHA: none returned.
- Therefore the latest baseline is **not CI-verified**. This is not evidence of either success or failure.
- The configured workflow runs `./gradlew --no-daemon test testDebugUnitTest` and `:app:assembleDebug`.
- The workflow does not run connected Android instrumentation tests.
- No local Gradle build, APK installation, emulator test or physical-device test is claimed by this record.

The working branch push should trigger the configured CI workflow. Its actual run must be inspected before the build gate is marked passed.

## 4. Exit criteria for OS-P4-003

1. A GitHub Actions run for the working branch completes successfully, or its real failure is diagnosed and corrected.
2. Any source/configuration correction is made only on the working branch and is covered by relevant tests.
3. The dependency direction and actual Gradle module graph are checked against the accepted architecture.
4. Playback and library migration gaps are tracked as explicit implementation work, not described as completed.
5. The next feature increment is selected only after the build gate is green.

## 5. Explicit non-claims

This record does not claim that the architecture is fully implemented, the new playback/library contracts are wired, the app is production-ready, or the release APK has been tested on a device. No merge to `main` or to the architecture baseline branch is authorized by this record.
