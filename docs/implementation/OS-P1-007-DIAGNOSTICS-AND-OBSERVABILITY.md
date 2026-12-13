# OS-P1-007 — Diagnostics and observability foundation

## Objective
Add a platform-neutral, privacy-safe diagnostics contract that can correlate operational events without collecting media content or blocking critical playback work.

## Repository inspection
- Confirmed `:core:common` contains the platform-neutral `OsError`, `OsResult`, `OsClock` and `OpaqueId` primitives.
- Confirmed `OsAppGraph` is the immutable manual composition root and `:app` did not yet declare a direct dependency on `:core:common`.
- Kept diagnostics in `:core:common` rather than adding a fifth core module: the current contract is small, platform-neutral, and has no separate persistence/provider implementation boundary yet.

## Changes committed
- Added `DiagnosticLogger` and `NoOpDiagnosticLogger`.
- Added stable enums for severity, component and event code.
- Added an explicit attribute-key allowlist and structured values (non-negative numeric values, booleans, stable error codes and resource-limit enums); free-form strings are not accepted.
- Added `DiagnosticEvent` with epoch timestamp, optional opaque operation ID, defensive attribute copying, unique-key validation and a six-attribute bound.
- Added bounded, process-local `InMemoryDiagnosticLogger` for JVM tests/development. It is not persistent telemetry.
- Injected the logger through `OsAppGraph` and exposed optional injection at `OsAppContainer`, with a no-op default.
- Added the direct `:core:common` dependency to `:app`.
- Added JVM tests for no-op behavior, bounded retention, defensive copying, duplicate/oversized attributes, stable error-code attributes, buffer clearing and graph injection/default binding.
- Added `docs/DIAGNOSTICS-AND-OBSERVABILITY-PRIVACY-CONTRACT.md`.

## Privacy and reliability constraints
- No arbitrary message or string field exists in the event model.
- Do not log paths, URIs, filenames, media bytes, transcripts, subtitle text, credentials, exception messages or stack traces in ordinary diagnostics.
- Implementations must be best-effort, bounded, non-blocking and non-throwing. Diagnostics must never alter playback or other feature outcomes.
- The in-memory implementation is bounded and process-local; there is no remote telemetry, persistent logging, crash reporting or dashboard in this task.
- Core contracts remain Android-free.

## Validation status
- Changed source, tests, Gradle file, graph and policy/report files were fetched again from the branch after writing.
- Repository compare against `main` was requested to confirm branch state and changed-file inventory.
- Unit tests were authored but **not executed**.
- No Gradle build, CI workflow, APK build, emulator run or physical-device test was performed.
- Runtime emission and fault-isolation behavior remain future adapter/integration work; this task establishes the safe contract only.

## Acceptance checklist
- [x] Platform-neutral diagnostic API.
- [x] Stable event/severity/component identifiers.
- [x] Opaque operation correlation.
- [x] Structured allowlisted attributes with bounds.
- [x] No free-form sensitive payload field.
- [x] No-op default and bounded in-memory implementation.
- [x] Manual dependency injection through application graph.
- [x] App-to-common Gradle dependency.
- [x] Focused JVM tests authored.
- [x] Privacy and runtime contract documented.
- [ ] Execute JVM tests and Gradle build.
- [ ] Add production platform adapter and verify non-blocking behavior.
- [ ] Add integration/device verification for playback-critical isolation.
