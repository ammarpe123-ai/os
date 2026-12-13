# OS P4-001 — Build and CI Readiness Audit

Date: 2026-12-02
Branch: `redesign/phase-0-architecture`

## Scope

Read-only inspection of the Gradle project structure and Android CI workflow, followed by one targeted CI correction. No application runtime code was changed.

## Repository configuration observed

- Gradle Wrapper distribution: Gradle 8.13, with SHA-256 verification configured.
- Android Gradle Plugin: 8.13.2.
- Kotlin: 2.2.20.
- JDK / Kotlin target: 17.
- Android compile / target SDK: 36.
- Minimum SDK: 26.
- Included modules: `:app`, `:core:common`, `:core:media-model`, `:core:playback-api`, `:core:library-api`, and `:platform:execution`.
- The five non-app modules use Kotlin/JVM and declare JUnit dependencies.

## Finding and correction

The previous CI workflow ran only `:app:testDebugUnitTest`. That task does not execute the independent JVM unit-test tasks in the five Kotlin/JVM modules. As a result, CI could report success while those module tests were never run.

Updated `.github/workflows/android-ci.yml` to execute:

```bash
./gradlew --no-daemon test testDebugUnitTest
```

This selects JVM `test` tasks across the project and the Android app's `testDebugUnitTest` task. Added a 45-minute job timeout to bound stalled CI runs.

The workflow still builds the debug APK and uploads it as an artifact after unit tests pass.

## Validation status

- Gradle configuration files and module declarations: inspected.
- Workflow YAML change: committed; source read-back / CI execution still required.
- Gradle build: NOT run in this audit.
- Unit tests: NOT run in this audit.
- APK: NOT built in this audit.
- Emulator / physical device: NOT tested.
- The GitHub Actions connector available in this session can inspect runs and rerun failed jobs, but does not expose a workflow-dispatch action. A push-triggered run is therefore the available validation path.

## Remaining risks

1. A successful CI run is still required to establish Gradle configuration, Kotlin compilation, test, and APK assembly success.
2. Instrumentation tests are not executed by the unit-test command; device/emulator validation remains separate.
3. APK installation and playback, library scanning, rotation, subtitles, history, and recovery behavior still require runtime testing.
4. This audit does not claim release readiness.

## Decision

P4-001 closes the CI test-coverage gap at source level. Do not mark build validation complete until a workflow run on this branch succeeds and its test/build jobs are inspected.
