# OS-P1-010 — Stage 1 integration audit and infrastructure baseline

## Scope
Final structural audit of the stage-1 foundation: Gradle module inclusion, version catalog, JVM/Android boundaries, core contracts, dispatcher implementation, application composition root, error/time/diagnostic primitives, tests and CI entry points.

## Final module graph
- `:app`: Android application and current legacy UI/player integration.
- `:core:common`: platform-neutral result, error, ID, time, diagnostics and task-dispatch contracts.
- `:core:media-model`: platform-neutral media entities and stable identifiers.
- `:core:playback-api`: playback commands, snapshots and controller port.
- `:core:library-api`: media repository and scan-controller ports.
- `:platform:execution`: bounded JVM task-dispatch implementation.
- `:app` depends directly on `:core:common` and `:platform:execution`; the execution module exports its `:core:common` API dependency.

The execution adapter was moved out of `:core:common` during this audit so that contracts and runtime implementation have a real Gradle module boundary.

## Findings and corrections
1. **Public contract ownership:** `OsCancellationToken` and `OsTaskState` were moved into `OsTaskDispatcher.kt` in `:core:common`. The implementation no longer owns types required by its public port.
2. **Execution module boundary:** created `:platform:execution`, registered it in `settings.gradle.kts`, added the Kotlin/JVM module build file and connected it to the app.
3. **Test separation:** time and dispatcher-port tests remain in `:core:common`; bounded executor concurrency, cancellation, saturation and lifecycle tests moved into `:platform:execution`.
4. **Deadline test arithmetic:** corrected the fake clock observation to account for the initial 1,000 ns timestamp; the expected remaining duration is now mathematically consistent.
5. **Queued cancellation determinism:** the test now waits for a replacement task to finish before asserting that the cancelled queued task did not execute.
6. **Application lifetime:** introduced `OsApplication` and registered it in the manifest. `MainActivity` now reuses the process-scoped container rather than constructing an Activity-scoped dispatcher. Activity recreation therefore does not create a new set of executors.
7. **Injected resource ownership:** `OsAppContainer` closes only the dispatcher it creates itself. An injected dispatcher remains owned by the caller.
8. **CI coverage:** Android CI now also triggers on pushes to `redesign/**`, in addition to main and pull requests targeting main. The workflow runs app unit tests and assembles a debug APK.

## Structural audit results
- All six included Gradle modules have matching module directories/build files.
- Kotlin/JVM core and execution modules use the centralized Java 17 toolchain.
- Android app retains minSdk 26, compile/target SDK 36 and JVM target 17.
- Version catalog remains the central source for plugin and dependency versions.
- Core contracts do not import Android framework types.
- `:platform:execution` depends inward on `:core:common`; `:core:common` does not depend on the execution implementation.
- Dispatcher uses bounded queues and separate executors per lane; overload is mapped to a stable resource-limit error.
- The process-level Application owns the shared app container.
- Existing legacy app code remains in `:app`; no claim is made that the new playback/library ports are already wired into all legacy features.

## Known integration gaps — intentionally not hidden
- The legacy app's synchronous `com.path.player.domain.library.MediaLibraryRepository` is still used by the current UI. The new suspend-based `ir.masir.os.core.library.MediaLibraryRepository` contract is not yet backed by a production adapter.
- The new `PlaybackController` port is not yet wired to the existing Media3 service/engine. Media3 continues to own its current playback thread/session lifecycle.
- The new `MediaScanController` contract is not yet wired to the existing scanner.
- The legacy activity still contains HTTP/HTTPS media-input pathways. Network media playback is outside the approved offline-first product scope and must be removed or explicitly re-approved during the player/UI migration before release. This audit preserves legacy behavior rather than silently treating it as compliant.
- The dispatcher is available through the application graph but scanning, playback and AI workloads have not yet been migrated to use it.
- Queue sizes and worker counts are starting defaults; they are not device-benchmarked.

## Validation truth
- Source files, Gradle configuration, manifest, CI workflow and tests were fetched again from the target branch for static review.
- Tests are authored and separated by module, but **were not executed in this audit**.
- No Gradle build, APK build, emulator test, physical-device test, stress test or benchmark has been performed by this audit.
- CI has been configured to run on redesign branch pushes, but no successful workflow result is claimed here. The first run must be inspected before treating the build gate as passed.

## Stage 1 exit status
- Structural implementation plan: **10/10 planned commands completed**.
- Infrastructure code and module boundaries: structurally in place.
- Build/test/device validation: **open gate**, not passed.
- Legacy adapters: intentionally deferred to their owning feature stages.

Stage 1 is structurally complete, but it is not production-validated. The next development stage may proceed with the explicit requirement that CI/build failures are fixed before feature work is treated as integrated.
