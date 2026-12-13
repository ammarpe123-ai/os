# OS-P1-009 — Bounded task dispatcher implementation

## Objective
Turn the P1-008 task-dispatch port into a real asynchronous runtime with bounded queues, cooperative cancellation, observable task state and isolation between playback-control and background workloads.

## Implementation
- Added `:platform:execution` and placed `BoundedOsTaskDispatcher` there, using four independent fixed-size `ThreadPoolExecutor` instances and `ArrayBlockingQueue` queues. The public contract remains in `:core:common`.
- Added separate lanes for playback control, interactive I/O, CPU-intensive work and background work.
- Added cooperative `OsCancellationToken`; tasks receive the token and can poll cancellation at safe boundaries.
- Added task lifecycle states: QUEUED, RUNNING, CANCELLATION_REQUESTED, SUCCEEDED, FAILED and CANCELLED.
- Queued cancellation removes the task from its queue to release capacity. Running cancellation atomically enters CANCELLATION_REQUESTED and signals the token without interrupting the worker.
- Queue saturation and submissions after shutdown are mapped to `ResourceLimit(PROCESSING_CAPACITY)`.
- Task failures are marked FAILED and rethrown; they are not swallowed or mislabeled as success.
- Added graceful shutdown: accepted work is allowed to finish; new submissions are rejected.
- Added application graph injection and default ownership through `OsAppContainer`; added `OsApplication` as the process-scoped owner and changed `MainActivity` to reuse that shared container.
- Added tests for off-caller-thread execution, completion state, queued cancellation and capacity release, cooperative running cancellation, overload, playback-lane isolation and post-close rejection.
- Added `docs/TASK-DISPATCHER-RUNTIME-POLICY.md`.

## Resource defaults
- Playback control: 1 worker, queue 16.
- Interactive I/O: 2 workers, queue 32.
- CPU intensive: 1–2 workers, queue 16.
- Background: 1 worker, queue 32.
- These are conservative starting values and still require device profiling. Queues are bounded and lane executors are isolated.

## Validation status
- Updated source, tests, graph and container were fetched again from GitHub for review.
- Tests were authored but **not executed**.
- No Gradle build, CI workflow, APK build, emulator test or physical-device load test was performed.
- Runtime correctness under stress, lifecycle shutdown behavior and low-end device resource usage remain unverified.
- The dispatcher is process-scoped through `OsApplication`; no screen or ViewModel should create its own dispatcher. Process termination reclaims daemon workers; explicit close remains available to a future controlled owner.

## Acceptance checklist
- [x] Concrete asynchronous dispatcher implementation.
- [x] Bounded queues for all task lanes.
- [x] Isolated playback-control capacity.
- [x] Prompt overload rejection contract.
- [x] Cooperative cancellation token.
- [x] Observable task lifecycle state.
- [x] Queued cancellation releases queue capacity.
- [x] Task failures remain visible and are rethrown.
- [x] Application dependency graph wiring.
- [x] Container lifecycle close hook.
- [x] Focused concurrency and isolation tests authored.
- [x] Runtime policy documented.
- [x] Implementation separated from core contract into `:platform:execution`.
- [ ] Execute JVM tests and Gradle build.
- [x] Wire container ownership to the process-level Application composition root.
- [ ] Verify on API 26+ devices and profile memory/latency under concurrent playback, scan and AI load.
