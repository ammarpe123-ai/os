# OS 6.0 validation campaign — report (2026-12-25)

Branch: `development/os-6.0-media-intelligence-20261223`
Preflight HEAD: `d75aa3a095875f4ecdc2db29eff88b6272ac4234`

**Bottom line: the branch does not compile at HEAD. Two production-source errors block the entire
`:app` module, so none of the 1,663 app JVM tests can run at HEAD and the app cannot be built or
launched from this branch.** Both are one-line defects. Per the task rules (validation only, no
production edits) they are reported here, not fixed.

Behind that blocker, measured in a throwaway clone with a two-line compile fix and the repository's
test fixes: **1,663 JVM tests execute and all pass** in both debug and release variants, lint reports
0 errors, and debug/release/androidTest APKs build. No device or emulator exists on this machine, so
**the app was never launched** and no runtime/UI evidence is claimed.

## 1. Preflight

| Check | Result |
| --- | --- |
| Repository root | `/workspace/project/os` (`git rev-parse --show-toplevel` matches) |
| Branch | `development/os-6.0-media-intelligence-20261223` |
| `git status --porcelain -uall` | empty (clean, no untracked files) |
| Local HEAD | `d75aa3a095875f4ecdc2db29eff88b6272ac4234` |
| Remote HEAD (`origin/...`) | `d75aa3a095875f4ecdc2db29eff88b6272ac4234` |
| Ahead / behind | `0 0` (`git rev-list --left-right --count`) |
| Latest commit | `docs(security): record domain 5 audit commit and push status` |
| Clone type | shallow (`git rev-parse --is-shallow-repository` → `true`) |
| Instructions read | `AGENTS.md`, `.github/workflows/android-ci.yml`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties` |

Preflight passed: correct branch, clean tree, no divergence, no remote advance.

## 2. Environment

Nothing was preinstalled: no JDK, no Android SDK, no Gradle, no `adb`. The toolchain was provisioned
locally (outside the repository) to match CI:

| Component | Version / path | Source |
| --- | --- | --- |
| JDK | Temurin 17.0.21.1 | `/workspace/tools/jdk17` (Adoptium API) |
| Gradle | 8.13 (wrapper, SHA-256 pinned in wrapper properties) | `./gradlew` |
| Android SDK | platform `android-36`, build-tools `36.0.0`, platform-tools 37.0.3 | `/workspace/tools/android-sdk` |
| Gradle user home | `/workspace/tools/gradle-home` | — |

This matches the versions in `gradle/libs.versions.toml` (`compile-sdk = 36`, `java = 17`) and the
CI workflow's SDK setup. No repository file was changed to make the build work.

## 3. Findings

Severity: P0 = blocks all validation, P1 = blocks a test layer, P2 = incorrect test,
RISK = unverified concern. None of the production findings were fixed.

### F-1 (P0, production) — `SeriesModel.kt` does not compile

- File: `app/src/main/java/com/path/player/library/SeriesModel.kt:122`
- Code: `seasonFolderPattern.matchEntire(trimmed)?.let { return it.toIntOrNull() }`
- Error: `e: ...SeriesModel.kt:122:67 Unresolved reference 'toIntOrNull'.`
- Cause: `matchEntire` returns `MatchResult`, which has no `toIntOrNull()`. The pattern
  `^(?:season|s)[ ._\-]*(\d{1,2})$` captures the number in group 1, so the intent was
  `it.groupValues[1].toIntOrNull()`.
- Impact: the whole `:app` module fails to compile, therefore **all** app unit tests, lint, APKs and
  instrumentation are blocked. Beyond compilation, the folder-derived season path (`Season 2`,
  `S02`) could never have worked.
- Reproduced: `./gradlew --no-daemon :app:compileDebugKotlin` (and `compileReleaseKotlin`).
- Confirmed: yes, twice (debug and release compile tasks), on a clean tree.
- Recommended fix (not applied): `it.groupValues[1].toIntOrNull()`, plus a regression test for
  `SeriesModel.detect(fileName, relativePath)` with a `Season 2/` parent folder.

### F-2 (P0, production) — duplicate `@Composable` in `StudioScreen.kt`

- File: `app/src/main/java/com/path/player/ui/studio/StudioScreen.kt:631`
- Error: `e: ...StudioScreen.kt:631:1 This annotation is not repeatable.`
- Cause: `VideoSelector` is annotated with `@Composable` twice.
- Impact: same as F-1 — `:app` does not compile.
- Confirmed: yes.
- Recommended fix (not applied): delete the duplicated annotation line.

### F-3 (P1, test source) — `OsAccessibilityLabelsTest` used a `String` range

- File: `app/src/test/java/com/path/player/designsystem/OsAccessibilityLabelsTest.kt:22`
- Code: `private val persianBlock = "\u0600".."\u06FF"`
- Error: `Argument type mismatch: actual type is 'Char', but 'String' was expected.`
- Cause: `"...".."..."` builds a `ClosedRange<String>`, so `label.any { it in persianBlock }` compares
  a `Char` against strings.
- Impact: `:app:compileDebugUnitTestKotlin` fails, so even with F-1/F-2 fixed the app test suite
  cannot compile.
- Status: **fixed in this task** (test source only): `'\u0600'..'\u06FF'`.

### F-4 (P1, test source) — instrumented test calls a non-existent API

- File: `app/src/androidTest/java/com/path/player/engine/playback/OsPlaybackSessionGateInstrumentedTest.kt:143`
- Code: `runCatching { connected.getTimeline() }`
- Error: `Unresolved reference 'getTimeline'` (+ `Cannot infer type for type parameter 'R'`).
- Cause: Media3 exposes the timeline as the Kotlin property `currentTimeline`; there is no
  `getTimeline()` method on the controller interface used here.
- Impact: `:app:compileDebugAndroidTestKotlin` fails, so the instrumentation layer cannot be built.
- Status: **fixed in this task** (test source only): `connected.currentTimeline`.

### F-5 (P2, test defect) — wrong expected count in the cue full-text index

- File: `app/src/test/java/com/path/player/ui/os6/CueFullTextIndexTest.kt` (`short queries fall back…`)
- Symptom: `expected:<1> but was:<2>`.
- Verified by probing the real index: query «قی» matches cue 3 («قیمت ۱۲۳ تومان») and cue 4
  («موسیقی آرام»). It is not a substring of «قدیمی» (the yeh does not follow the qaf). Production
  behaviour is correct.
- Status: **fixed** — asserts the exact matching cue indices, with the reason recorded.

### F-6 (P2, test defect) — dedupe test used another model's JSON keys

- File: `app/src/test/java/com/path/player/data/library/SharedPreferencesMediaLibraryRepositoryTest.kt`
- Symptom: `expected:<[content://video/other, content://video/dup]> but was:<[...dup, ...other]>`.
- Cause: the payload used `displayName` / `positionMs` / `durationMs` / `lastPlayedAt` (the **backup**
  model's schema). The history store reads `name` / `position` / `duration` / `playedAt`
  (`FIELD_*` constants), so every row parsed with zeroed timestamps, the descending sort became a
  no-op and `distinctBy` kept the oldest duplicate. The store's behaviour is correct.
- Status: **fixed** — payload now uses the store's schema, so the test really proves "keep the newest
  row per URI".

### F-7 (P2, test defect) — partial-export premise did not hold at 12 KB

- File: `app/src/test/java/com/path/player/security/vault/VaultExportIntegrityTest.kt`
- Symptom: `assertTrue(output.bytesWritten > 0L)` fails (0 bytes written).
- Cause: `copyPlaintext` reads in 64 KiB blocks; a 12,000-byte container is decrypted in a single
  read that spans the corrupt chunk, so `export` throws before the first write. The documented risk
  (legacy streaming can emit partial plaintext) only appears once the payload exceeds the copy
  buffer.
- Status: **fixed** — payload raised to 200,000 bytes with the corrupt chunk last, which reproduces
  the real risk and keeps the checked-export contract (0 bytes on failure) in the sibling test.

### F-8 (RISK, unverified) — history-store "legacy schema" claim

`SharedPreferencesMediaLibraryRepository` documents that its serialized schema "intentionally matches
the legacy store". This snapshot cannot verify what the legacy store wrote. If any real installation
persisted `displayName`/`lastPlayedAt` rows, the current reader would parse position/duration/timestamp
as 0 and silently lose resume data. Needs an upgrade test with pre-existing app data on a device.
Not a confirmed defect.

### F-9 (RISK, process) — CI never ran on this branch

`.github/workflows/android-ci.yml` triggers on `main`, `redesign/**` and `openhands/**` only. This
branch (`development/**`) has **no** check runs (`GET /repos/.../commits/d75aa3a/check-runs` →
`total_count: 0`), which is why F-1/F-2/F-3/F-4 sat undetected. Recommended (requires approval, not
changed): extend the trigger list to the active development branch patterns.

## 4. Commands actually run and their results

All commands ran with `JAVA_HOME=/workspace/tools/jdk17`, `ANDROID_HOME=/workspace/tools/android-sdk`,
`GRADLE_USER_HOME=/workspace/tools/gradle-home`.

| # | Command | Where | Result |
| --- | --- | --- | --- |
| 1 | `./gradlew --no-daemon -q projects` | repo HEAD | BUILD SUCCESSFUL (configuration OK) |
| 2 | `./gradlew --no-daemon test testDebugUnitTest --continue` | repo HEAD | **BUILD FAILED** 1m13s — F-1, F-2 (`:app:compileDebugKotlin`, `:app:compileReleaseKotlin`) |
| 3 | `./gradlew --no-daemon :core:common:test :core:media-model:test :core:playback-api:test :core:library-api:test :platform:execution:test` | repo HEAD | BUILD SUCCESSFUL — **35 tests, 0 failures** |
| 4 | `./gradlew --no-daemon test testDebugUnitTest --continue` | `/tmp/os-diag` (2-line compile fix) | BUILD FAILED — F-3 (test compile) |
| 5 | same, after F-3 fix | `/tmp/os-diag` | Tests ran: **1,585 app tests per variant, 3 failures** (F-5, F-6, F-7) |
| 6 | same, after F-5/F-6/F-7 fixes | `/tmp/os-diag` | **BUILD SUCCESSFUL — 1,628 app + 35 module = 1,663 tests per variant, 0 failures** |
| 7 | `./gradlew --no-daemon :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest` | `/tmp/os-diag` | FAILED at `:app:compileDebugAndroidTestKotlin` — F-4; debug APK and release APK already produced |
| 8 | `./gradlew --no-daemon :app:assembleDebugAndroidTest :app:lintDebug :app:assembleRelease` | `/tmp/os-diag` | **BUILD SUCCESSFUL** — lint **0 errors, 95 warnings, 15 hints**; all three APKs built |
| 9 | `adb devices -l` | host | empty device list |
| 10 | `/workspace/tools/android-sdk/emulator/emulator -accel-check` | host | `accel: 3` / `KVM requires a CPU that supports vmx or svm` |

Test result totals (from Gradle XML, not from expectation):

| Run | Tests | Failures | Errors | Skipped |
| --- | --- | --- | --- | --- |
| App unit tests, debug variant | 1,628 | 0 | 0 | 0 |
| App unit tests, release variant | 1,628 | 0 | 0 | 0 |
| Library modules (`test`) | 35 | 0 | 0 | 0 |
| Instrumented (`androidTest`) | 0 executed | — | — | 43 blocked |

## 5. Build artefacts (diagnostic clone only)

| Artefact | Size | SHA-256 |
| --- | --- | --- |
| `app-debug.apk` | 179,532,818 B | `bf61cc1b574725ac88f05855e4c80e81a692c1dcd23aa5a2c55f8012f344276b` |
| `app-release-unsigned.apk` | 170,623,651 B | `f9b80646a49befb09601781243a9ab41041d967955347571bc0c6afd6fccf7f7` |
| `app-debug-androidTest.apk` | built | (instrumentation APK) |

These APKs come from the patched `/tmp` clone, **not** from branch HEAD. They are evidence that the
build is otherwise healthy, not a release.

## 6. Device / emulator evidence — app NOT launched

| Probe | Output |
| --- | --- |
| `adb devices -l` | `List of devices attached` (no entries) |
| `/dev/kvm` | `ls: cannot access '/dev/kvm': No such file or directory` |
| CPU virtualisation flags | `grep -oE 'vmx|svm' /proc/cpuinfo` → no matches |
| `emulator -accel-check` | `accel: 3` — `KVM requires a CPU that supports vmx or svm` |
| Host arch | `x86_64` |

Conclusion: no connected device, and the Android emulator cannot run because the host exposes no
hardware virtualisation. **The app was not installed, launched or exercised.** No logcat, no smoke
scenario, no runtime evidence of any kind is claimed. All UI, playback, vault, app-lock, ASR/ML Kit,
sync and TV behaviour remains unverified on hardware.

## 7. What is verified, and what is not

Verified (JVM, patched diagnostic clone):
- 1,663 JVM test cases pass in both variants; 0 failures, 0 errors, 0 skipped.
- Lint completes with 0 errors (95 warnings, 15 hints) — warnings were not triaged in this task.
- `assembleDebug`, `assembleRelease`, `assembleDebugAndroidTest` succeed.
- The 35 library-module tests also pass at branch HEAD.

Not verified (any of these statements would be false today):
- That the branch builds or passes tests at HEAD (it does not — F-1, F-2).
- Any runtime behaviour, UI rendering, insets, RTL, playback, vault playback, app lock, PiP,
  notifications, sleep-timer alarm, transcoding, HDR output, LAN sync, ASR/translation, vision Q&A.
- Performance. No measurement was taken; do not quote frame times or index timings from this report.
- The 43 instrumented cases. They compile now, but were never executed.

## 8. Limitations

1. The executed numbers depend on a two-line production fix that is **not** in the repository. Until
   F-1/F-2 are fixed, CI and any fresh clone will fail exactly as command #2 did.
2. Shallow clone: no historical comparison, no bisect of when F-1/F-2 were introduced.
3. Lint warnings (95) were not triaged; only the error count is reported.
4. The test-suite fixes in F-5/F-6/F-7 change assertions. Each was justified against production code
   and, for F-5, against an executed probe — but they are test changes, so review them as such.
5. No dependency, permission, manifest, schema, version, signing, tag, PR or branch change was made.

## 9. Next steps (in order)

1. Fix F-1 and F-2 (two lines), then run command #2 on HEAD to confirm 1,663 green tests at HEAD.
2. Extend CI triggers (F-9) so a `development/**` branch cannot break silently again.
3. Run `./gradlew :app:connectedDebugAndroidTest` on a device with `/dev/kvm` or hardware for the 43
   instrumented cases (Stage 2 in the plan).
4. Execute Stage 3 device smoke and Stage 4 performance protocol from
   `docs/OS6.0-VALIDATION-PLAN-2026-12-25.md`.
5. Investigate F-8 with real pre-existing app data.
6. Author the Stage 5 gap tests once HEAD compiles.
