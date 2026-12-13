# OS-P1-003 — Core primitives

## Scope
Add small, platform-neutral contracts shared by OS modules: typed operation results, an injectable wall clock, and an opaque correlation identifier.

## Changes
- Added `OsResult<out T>` with explicit success/failure variants and `map` / `flatMap` helpers.
- Reused the existing `OsError` taxonomy for expected failures. Unexpected programming errors are not silently converted into domain failures.
- Added `OsClock` returning UTC Unix epoch milliseconds and a system implementation; deterministic clocks can be injected in tests.
- Added `OpaqueId` for request/operation correlation. Existing domain-specific IDs remain distinct and are not replaced.
- Added JVM unit tests for result transformations and deterministic time.

## Contracts and constraints
- Core remains Kotlin/JVM and Android-free.
- No exception swallowing, global mutable clock, random ID generation, persistence, or logging of media paths/content.
- Callers choose ID generation strategy at the boundary; this module only validates and carries opaque identifiers.
- Wall-clock time is not a monotonic timer. Duration/timeout measurement must use a monotonic source at the platform boundary.

## Validation
- Source and Gradle dependency declarations were reviewed statically.
- Unit tests were authored but have not been executed.
- Gradle build, CI workflow, and device tests were not run as part of this change.

## Follow-up
Use these primitives in subsequent API contracts without coupling domain modules to Android or choosing a DI/database framework prematurely.
