# OS Time and Asynchronous Execution Contract

**Status:** Accepted foundation contract  
**Owner:** `:core:common`  
**Scope:** Platform-neutral time measurement, deadlines and task-dispatch boundary. No concrete thread pool or coroutine runtime is introduced here.

## Time domains
- `OsClock` / `SystemOsClock` represent wall-clock UTC epoch milliseconds. Use for dates, event timestamps and persisted calendar times only.
- `OsMonotonicClock` / `SystemOsMonotonicClock` represent an arbitrary monotonic nanosecond timeline. Use for elapsed durations, performance measurements, timeout/deadline checks and retry timing.
- Never subtract wall-clock timestamps to measure duration. Device time can be changed or synchronized while the app runs.
- Monotonic values are process/runtime-relative and must not be persisted, serialized as dates or compared across devices/process restarts.
- A deadline must be created and checked against the same monotonic time domain. Timeouts must be positive and fit the supported nanosecond range.
- Wall-clock time may move backwards; monotonic clock regressions or impossible elapsed intervals are invariant failures, not silently clamped values.

## Execution lanes
- `OsTaskDispatcher` is a platform-neutral port. It does not own threads or Android lifecycle.
- `dispatch` must return promptly and must never execute the task inline on the caller thread.
- Implementations must use bounded queues and reject overload promptly; queue saturation maps to `OsError.ResourceLimit(PROCESSING_CAPACITY)`. Never block the caller waiting for queue capacity.
- `PLAYBACK_CONTROL` is reserved for short, bounded control operations; it is not a lane for decoding, file scans, AI inference or other long-running work.
- `INTERACTIVE_IO` is for user-visible short I/O, `CPU_INTENSIVE` for bounded compute, and `BACKGROUND` for deferrable work such as scanning, thumbnails and AI.
- Active playback has priority over background work. Platform adapters must prevent CPU/IO saturation by background work from starving playback.
- `OsTaskHandle.cancel()` requests cooperative cancellation; it does not promise to interrupt a running task. Tasks must check cancellation at safe boundaries in their implementation.
- Cancellation is not an operational failure. Do not translate cancellation into `OsError.Internal`.
- Expected task failures should be converted at the owning boundary to typed `OsResult` outcomes. Do not blanket-catch `Throwable`; programmer defects remain visible to the owning uncaught-error policy.
- Tasks must not capture Activity/View references or outlive the lifecycle owner unless explicitly designed as application/service work.

## Threading and UI
- Core/domain APIs remain platform-neutral and must not depend on Android main-thread classes.
- UI/main-thread dispatch is owned by presentation/platform adapters, not this generic task port.
- Blocking file/database/model work must not run on the main thread.
- Do not use the playback-control lane as a general high-priority executor; its work must be short enough not to delay audio/video state transitions.

## Implementation boundary
This increment defines contracts and deterministic JVM tests only. A later platform adapter must select bounded executors/dispatchers, map lanes, implement cancellation handles and prove queue-rejection/non-blocking behavior under load before production use.
