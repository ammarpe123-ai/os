# OS-P1-005 — Dependency injection decision and foundation

## Objective
Resolve ADR-006 and establish a small, explicit, testable dependency-composition foundation without adding premature framework/build complexity.

## Repository evidence reviewed
- The target branch currently has one Android app module and four Kotlin/JVM core modules: common, media-model, playback-api and library-api.
- The version catalog has no Hilt, Koin, KSP or DI framework/plugin entries.
- The current app container constructs one SharedPreferences-backed media-library repository.
- The playback service currently constructs its playback engine at the Android service boundary. It is not yet migrated to the new core playback contract.
- The planned future module graph is materially larger, but those feature/platform implementations and component scopes are not yet present.

## Decision
Accept manual dependency injection for the current foundation:
- Constructor injection for ordinary Kotlin classes.
- One explicit composition root in :app.
- Immutable graph object; no mutable global singleton or service locator.
- Android Context stays at the Android-facing composition boundary.
- Android components that cannot use constructor injection directly will later receive dependencies through explicit factory seams.
- Reassess Hilt when component scopes, assisted injection, multibinding, dynamic features or manual factory boilerplate create measurable maintenance cost.

Hilt remains a valid future migration option, not a rejected technology. Koin was considered but is not selected because the current graph does not justify adding runtime framework behavior.

## Implementation
- Added OsAppGraph, an immutable graph that receives the media-library repository through its constructor.
- Refactored OsAppContainer to build the graph at the Android boundary and preserve its existing mediaLibraryRepository property for current callers.
- Added a JVM unit test proving the graph exposes the exact explicitly supplied repository instance.
- Updated ADR-006 in the architecture baseline with options, rationale, constraints, risks and migration triggers.

## Boundaries and known limitations
- This is a minimal foundation, not a complete graph for future playback, scanner, subtitle or AI modules.
- The current legacy playback service still constructs its engine directly. Do not treat it as migrated; introduce a service-owned factory when the redesigned playback implementation is added.
- Manual DI has no generated compile-time graph validation. Centralized construction and unit tests mitigate wiring mistakes.
- No new third-party dependency, plugin or KSP configuration was added.

## Validation
- Source and Gradle configuration were read from the target branch before editing.
- Changed files are re-fetched after commit and compared against the target branch.
- A JVM unit test was added but has not been executed.
- No Gradle sync/build, unit test run, CI run, APK build, emulator or physical-device test was performed. Build correctness is therefore not yet verified.

## Acceptance checklist
- [x] ADR-006 resolved for the current foundation.
- [x] Explicit app composition root retained.
- [x] Immutable, JVM-testable graph introduced.
- [x] Existing container API preserved for current Activity caller.
- [x] No global mutable singleton or service locator introduced.
- [x] No DI framework/compiler/plugin added.
- [x] Focused unit test authored.
- [ ] Gradle build and unit test execution.
- [ ] Future playback/scanner/AI bindings added only with concrete implementations and lifecycle contracts.
