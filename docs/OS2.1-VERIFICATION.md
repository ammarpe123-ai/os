# OS 2.1 — Verification Record

Local run on 2026-12-14, branch `openhands/os-2.1-ui-redesign-20261214`, base `6ee143c`.

## Environment

| Item | Value |
|---|---|
| JDK | OpenJDK 17.0.21.1 |
| Gradle | 8.13 (wrapper) |
| AGP | 8.13.2 |
| Kotlin | 2.2.20 |
| Compose BOM | 2025.10.01 |
| compileSdk / targetSdk | 36 |
| Build tools | 36.0.0 |
| Emulator | **none** — `/dev/kvm` absent |

## Command

```bash
./gradlew --no-daemon clean test testDebugUnitTest \
  :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

Result: **BUILD SUCCESSFUL in 3m 20s**, 166 actionable tasks (94 executed, 71 from cache,
1 up-to-date), exit code 0.

## Unit tests

| Task | Tests | Failures |
|---|---|---|
| `:app:testDebugUnitTest` | 332 | 0 |
| `:app:testReleaseUnitTest` | 332 | 0 |
| `:core:common:test` (debug + release) | 20 | 0 |
| `:core:library-api:test` | 4 | 0 |
| `:core:media-model:test` | 2 | 0 |
| `:core:playback-api:test` | 3 | 0 |
| `:platform:execution:test` | 6 | 0 |
| **Total executions** | **699** | **0** |

Unique tests: 367 (app 332 + other modules 35). New OS 2.1 tests cover appearance
parsing/persistence mapping, layout metrics, motion decisions, bidi isolation, library
browse (search/filter/sort/selection), folder grouping/sorting and the navigation model.

## Lint

`lintDebug`: **0 errors, 62 warnings, 6 hints**.

| Warning | Count | Note |
|---|---|---|
| `UseKtx` | 47 | pre-existing `SharedPreferences.edit()` style suggestions |
| `NewerVersionAvailable` / `GradleDependency` / `AndroidGradlePluginVersion` | 10 | dependency-update suggestions; deliberately not applied |
| `UsableSpace`, `ObsoleteSdkInt`, `ExportedService`, `DataExtractionRules`, `ChromeOsAbiSupport` | 5 | pre-existing manifest/SDK advisories |

No Compose correctness warnings remain (hardcoded color, modifier ordering, composable
naming were fixed in this branch).

## AndroidTest compilation

`:app:assembleDebugAndroidTest` succeeded and produced
`app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` (1,019,388 bytes).
Instrumentation **execution** was not possible: no emulator/KVM, and the APK ships only
`arm64-v8a` and `armeabi-v7a` native libraries.

## APKs (local build, not CI)

| APK | Size | SHA-256 | Signature |
|---|---|---|---|
| `app-debug.apk` | 43,134,322 B (41.1 MiB) | `170b151d885c3bd07a15f044e25a495d113ae4a2c7d572cb43e9d35ae8c23fa8` | debug key, verifies (`CN=Android Debug`) |
| `app-release-unsigned.apk` | 35,422,097 B (33.8 MiB) | `41758534a6997e62537e7e09a40aacddc2c4b1b3787b0633e2c9933debe049e3` | unsigned (no release keystore in repo) |
| `app-debug-androidTest.apk` | 1,019,388 B | not recorded | debug key |

`aapt2 dump badging`: `package='com.path.player' versionCode='3' versionName='2.1.0'`,
`minSdkVersion='26'`, `targetSdkVersion='36'`. ABIs: `arm64-v8a`, `armeabi-v7a`.

## CI

- Run: https://github.com/ammarpe123-ai/os/actions/runs/49192890599 — **completed / success**
- Job: https://github.com/ammarpe123-ai/os/actions/runs/49192890599/job/151331990715
- Head SHA: `1d917f6e9ab5d71bfffe27b466e8b080b12024c9`
- Artifact: `os-player-2.1.0-apks`, ID `16709401992`, 51,585,710 B zip, not expired,
  created 2026-12-14T01:44:01Z
  (`https://api.github.com/repos/ammarpe123-ai/os/actions/artifacts/16709401992/zip`)

The artifact was downloaded and its contents checked against the uploaded `.sha256` files:

| CI APK | Size | SHA-256 |
|---|---|---|
| `app-debug.apk` | 43,134,322 B | `881bce70a2b5e95b9f24421beb06606a3f0fbb58f3632f7275135288722bd0e2` |
| `app-release-unsigned.apk` | 35,422,097 B | `2f45501f31cfc98f286e622eea15a4cececa35f6bb055dbf25b47b8134ec183a` |

CI debug APK verifies with the runner's debug key (`CN=Android Debug`, cert SHA-256
`451977553ea782f8bdc7e6936179dad90cfd828602bd4edeadba23364b553221`); the hash differs from
the local debug build only because the debug signing key/timestamp differs. CI release APK
is unsigned. CI `aapt2`: same package/version/minSdk/targetSdk and ABIs as the local build.
