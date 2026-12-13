# OS Task Dispatcher Runtime Policy

**Status:** Implemented JVM foundation  
**Owner:** `:core:common` contract; `:platform:execution` JVM implementation; `:app` composition root

## Runtime topology
- `BoundedOsTaskDispatcher` uses four isolated `ThreadPoolExecutor` instances, one per `OsTaskLane`.
- Each executor uses a fixed worker count and an `ArrayBlockingQueue`; no unbounded task queue is permitted.
- Defaults: playback control 1 worker / 16 queued; interactive I/O 2 / 32; CPU-intensive 1–2 / 16; background 1 / 32.
- Background saturation cannot consume playback-control queue capacity because the lanes do not share an executor.
- Saturation and dispatch-after-close return `OsError.ResourceLimit(PROCESSING_CAPACITY)`; callers are never asked to wait for queue space.
- Worker threads are daemon threads with stable, non-user-derived names.

## Task lifecycle
- States: QUEUED, RUNNING, CANCELLATION_REQUESTED, SUCCEEDED, FAILED, CANCELLED.
- Queued cancellation atomically marks the task cancelled and removes it from the executor queue to release capacity.
- Running cancellation atomically enters CANCELLATION_REQUESTED and sets a cooperative token. Tasks must poll `isCancellationRequested` at safe boundaries; cancellation does not interrupt the worker thread.
- A task that returns after observing cancellation is marked CANCELLED.
- Task exceptions mark the handle FAILED and are rethrown to the executor's uncaught-error policy; programmer defects are not silently converted to success.
- `close()` stops new submissions while allowing already accepted tasks to finish. The owning application/service lifecycle must call it.

## Application wiring
- `OsAppGraph` receives the dispatcher as an explicit dependency.
- `OsApplication` lazily owns one process-scoped `OsAppContainer`; `MainActivity` resolves that shared instance instead of creating an Activity-scoped dispatcher. `OsAppContainer.close()` remains available for explicit owner-controlled teardown, but ordinary Activity recreation must not close the process-scoped dispatcher.
- Do not create a dispatcher per screen, view model or media item. It is an application/service-scoped resource.

## Resource policy
- Playback-control tasks must remain short and bounded; decoding, scanning, thumbnail extraction and AI inference must not use that lane.
- CPU worker defaults are capped at two to avoid unbounded thread growth on high-core devices. Device profiling may justify lower values.
- Queue capacities are conservative defaults, not proven optimal values. Profile memory, responsiveness and throughput on API 26 low-end, mid-range and high-end devices before tuning.
- The dispatcher is JVM-backed and platform-neutral, but Android lifecycle ownership and workload policy still require device integration tests.
