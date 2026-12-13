# OS-P1-008 — Time and asynchronous execution contracts

## Objective
Prevent wall-clock misuse in duration/timeout logic and establish a platform-neutral asynchronous execution boundary that protects playback from blocking and background-work overload.

## Repository inspection
- Confirmed `OsClock` exposed UTC epoch milliseconds and was already used as an injectable wall-clock boundary.
- Confirmed `:core:common` is a Kotlin/JVM module with no coroutine or Android dependency.
- Kept the new contracts in `:core:common`; no coroutine runtime, Android Handler, WorkManager or thread-pool implementation was added prematurely.

## Changes committed
- Clarified `OsClock` as wall-clock-only for calendar/event timestamps and persistence.
- Added `OsMonotonicClock` and `SystemOsMonotonicClock` backed by `System.nanoTime()`.
- Added `OsElapsedTimer` for elapsed-duration measurement and explicit detection of invalid monotonic regressions/overflow.
- Added `OsDeadline` for positive, bounded millisecond deadlines measured exclusively on a monotonic timeline.
- Added `OsTaskLane` values: PLAYBACK_CONTROL, INTERACTIVE_IO, CPU_INTENSIVE and BACKGROUND.
- Added `OsTask`, cooperative `OsTaskHandle` and `OsTaskDispatcher` contracts.
- Defined prompt non-inline dispatch, bounded queue, overload rejection and playback-priority rules.
- Added deterministic JVM tests for elapsed time, deadline remaining/expiry, invalid timeout values, monotonic regression, lane propagation, handle delivery and overload mapping.
- Added `docs/TIME-AND-ASYNC-EXECUTION-CONTRACT.md`.

## Important design constraints
- Wall-clock values are never used for duration, retry delay or timeout measurement.
- Monotonic values are not persisted or treated as calendar timestamps.
- Dispatchers must not run work inline or block callers waiting for capacity.
- Saturation maps to `OsError.ResourceLimit(PROCESSING_CAPACITY)`.
- Playback-control work must be short and bounded; AI/scanning/thumbnail work belongs in lower-priority lanes.
- Cancellation is cooperative and remains distinct from operational failure.
- No blanket catch of `Throwable`; programmer defects remain visible.

## Validation status
- Changed source and test files were fetched from the branch after writing and reviewed.
- Unit tests were authored but **not executed**.
- No Gradle build, CI workflow, APK build, emulator run or physical-device performance test was performed.
- There is no production task-dispatcher adapter yet. The new port does not itself create threads or guarantee runtime scheduling until a platform adapter is implemented and tested.

## Acceptance checklist
- [x] Wall-clock and monotonic clock responsibilities separated.
- [x] Production monotonic clock provided.
- [x] Elapsed timer and monotonic deadline added.
- [x] Timeout range and monotonic regression checks added.
- [x] Platform-neutral task dispatcher contract added.
- [x] Scheduling lanes and playback-priority policy defined.
- [x] Cooperative cancellation handle defined.
- [x] Queue saturation and non-blocking dispatch behavior specified.
- [x] Focused JVM tests authored.
- [x] Time and execution policy documented.
- [ ] Execute JVM tests and Gradle build.
- [ ] Implement bounded platform dispatcher and verify cancellation/rejection.
- [ ] Load-test playback isolation on low-, mid- and high-tier devices.
