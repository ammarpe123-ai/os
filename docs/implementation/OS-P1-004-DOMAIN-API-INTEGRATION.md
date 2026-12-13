# OS-P1-004 — Domain API integration

## Objective
Apply the shared `OsResult`, `OsError`, and `OpaqueId` contracts to the media-library and playback API boundaries.

## Changes
- `MediaLibraryRepository.findById` and `search` now return `OsResult`, distinguishing expected operational failures from valid empty results.
- `MediaScanController` operations now return `OsResult`; starting a scan returns its opaque operation identifier.
- `ScanSnapshot` carries the scan operation identifier. Non-idle snapshots must retain that identifier, and counters remain non-negative.
- Added `PlaybackController` with result-based dispatch and snapshot retrieval.
- Updated JVM tests to cover scan identity/invariants and shared playback failure representation.

## Compatibility and design notes
These are API contract changes and will require corresponding adapter/caller migrations when implementations are introduced. The legacy app module is not migrated in this increment. Expected failures should be represented by `OsResult.Failure`; cancellation and programmer errors must not be indiscriminately swallowed. Nullable `findById` success means a valid not-found lookup, distinct from an operational failure.

## Validation
- Updated API files and tests were committed and re-fetched from the target branch.
- Static review confirms both API modules already expose `:core:common` and `:core:media-model` as API dependencies.
- Tests were authored/updated but not executed.
- No Gradle build, CI workflow run, instrumentation test, or device test was performed.

## Follow-up
Implement platform adapters and migrate consumers against these contracts, then run Gradle compilation and unit tests before treating the API as build-verified.
