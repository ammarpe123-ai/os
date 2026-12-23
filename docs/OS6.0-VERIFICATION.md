# OS 6.0 — Verification Record

Date: 2026-12-23
Branch: `development/os-6.0-media-intelligence-20261223`
Base: `cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c` (OS 5.2)

## Environment

| Item | Value |
| --- | --- |
| OS | Linux container |
| JDK runtime | 21 (`/usr/lib/jvm/java-21-openjdk-amd64`) |
| Gradle Java toolchain | 17 (`/workspace/tools/jdk17`, passed via `-Porg.gradle.java.installations.paths`) |
| Android SDK | `/workspace/tools/android-sdk` (build-tools 35) |
| Gradle user home | `/workspace/tools/gradle-home` |
| Emulator / KVM | **absent** — `/dev/kvm` does not exist; `adb`/`emulator` not installed |

All commands below were run from `/workspace/project/os` with:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
export PATH=$JAVA_HOME/bin:$PATH
```

The JDK is pinned to 17 because a pure JDK 21 toolchain fails `:core:common:compileJava` in this
project.

## Baseline (before changes)

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:testDebugUnitTest
→ 185 classes, 1323 tests, 0 failures, 0 errors, 0 skipped
```

## After the implementation

### 1. Compilation

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:compileDebugKotlin
→ BUILD SUCCESSFUL
```

Two pre-existing warnings remain in `MainActivity.kt` (deprecated `unappliedRotationDegrees`,
`UnstableApi` without `@RequiresOptIn`); neither is introduced by this increment.

### 2. Unit tests

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:testDebugUnitTest
→ BUILD SUCCESSFUL
→ 187 classes, 1334 tests, 0 failures, 0 errors, 0 skipped
```

Delta: +2 classes, +11 tests.

New tests:
- `com.path.player.ui.os6.MediaIntelligenceTest` — 9 tests: Arabic/Persian letter folding, cue timing,
  all-token requirement, missing media, blank-query summaries, result cap, vault exclusion, ranking,
  watched flag.
- `com.path.player.designsystem.OsIdentityTest` — 2 tests: product identity constants, unique Persian
  eyebrows.

One intermediate failure was caused by a wrong expected string in `OsIdentityTest`; the test was
corrected and the whole suite re-run green. No production code was changed to satisfy it.

### 3. Capability matrix snapshot

```
OS_MATRIX_WRITE=1 ./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 \
  :app:testDebugUnitTest --tests '*CapabilityMatrixSnapshotTest'
→ regenerated app/src/test/resources/os4-capability-matrix.json (+11 lines: assistant.library.intelligence)

./gradlew ... --tests '*CapabilityMatrixSnapshotTest'
→ BUILD SUCCESSFUL
```

If the write run is the only run, JUnit may execute the consistency test before the write test and
report a stale snapshot. The committed snapshot is regenerated and the follow-up run is green.

### 4. Lint

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:lintDebug
→ BUILD SUCCESSFUL
→ 0 errors, 94 warnings, 14 hints
```

No lint issue is located in any file created or modified by this increment (checked by filtering the
XML report by path).

### 5. Android test compilation

```
./gradlew ... :app:compileDebugAndroidTestKotlin
→ BUILD SUCCESSFUL
```

This compiles instrumented tests. It does **not** run them.

### 6. Debug APK

```
./gradlew ... :app:assembleDebug
→ BUILD SUCCESSFUL

app/build/outputs/apk/debug/app-debug.apk
size   179,385,362 bytes (~171 MiB)
sha256 7bb18efa6c278a1c670f556e2a232c46898c9bcb2624d93bf3361ddb49bf41d2
signing debug-signed (CN=Android Debug)
```

The size is dominated by native libraries for all ABIs (`libonnxruntime`, `libvosk`,
`libmlkit*`, `libjnidispatch`, `libandroidx.graphics.path`). No dependency was added in this increment.

## What was not run

- No emulator or physical device. Layout, RTL wrapping, IME, back handling and jump-to-cue playback are
  not device-verified.
- No release unit tests, release lint or release assembly. The deliverable requested debug; the release
  path is unchanged by this increment.
- No instrumented tests (vault, app lock, playback session gate).
- No performance profiling on device. The search is pure JVM logic with a linear scan; the budget in the
  spec is a target, not a measurement.

## Honest status

Phase 0 of OS 6.0 is implemented and verified at the compile/unit/lint level. It is **not** a complete
OS 6.0 product and it is **not** device-verified. See `docs/OS6.0-IMPLEMENTATION-ROADMAP.md` for the
next phases.
