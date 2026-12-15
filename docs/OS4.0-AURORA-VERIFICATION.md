# OS 4.0 AURORA — Verification Report

Date: 2026-12-15
Base branch: `openhands/os-4.0-completion-20261215`
Base commit: `355b890b18bdd4621768b0c72d7352ba6eacbc90`
Working branch: `openhands/os-4.0-aurora-ui-20261215`

## 1. What was verified

| Check | Command | Result |
|---|---|---|
| JVM unit tests | `./gradlew --no-daemon testDebugUnitTest` | **588 tests, 0 failures, 0 errors, 0 skipped** |
| Android lint | `./gradlew --no-daemon lintDebug` | **0 errors, 69 warnings, 7 hints** |
| Debug build | `./gradlew --no-daemon :app:assembleDebug` | **BUILD SUCCESSFUL** |
| Release build | `./gradlew --no-daemon :app:assembleRelease` | **BUILD SUCCESSFUL** (unsigned) |
| Instrumentation compile | `./gradlew --no-daemon :app:assembleDebugAndroidTest` | **BUILD SUCCESSFUL** |

The combined run finished in 2m 49s with 144 actionable tasks.

## 2. New tests

`app/src/test/java/com/path/player/designsystem/OsNumbersTest.kt`

- ASCII-to-Persian digit conversion.
- Persian counts, percentages and step indicators.
- Persian file-size formatting with Persian unit words and the `٫` decimal separator.
- Negative input clamping.

`app/src/test/java/com/path/player/designsystem/OsPaletteTest.kt`

- WCAG contrast of at least 4.5:1 for primary, secondary and muted text, card text,
  `onAccent`, success, warning and error, across all four accent families and both themes.
- Light theme is a pearl surface family with high luminance, not a dark inversion.
- Surface hierarchy keeps distinct steps in both themes.

Existing `OsBidiTextTest`, `OsLayoutMetricsTest`, `OsMotionTest`, `OsAppearanceTest` and
`TranscriptModelsTest` continue to pass, including the rule that timestamps stay Latin/LTR.

## 3. Lint

No errors. The 69 warnings are pre-existing maintenance classes, not AURORA regressions:

| Count | Category | Note |
|---|---|---|
| 46 | `UseKtx` | Suggest KTX extensions for existing platform calls. |
| 7 | `AutoboxingStateCreation` | Suggests `mutableIntStateOf` etc. |
| 5 | `InlinedApi` | API-level constants already guarded by version checks. |
| 4 | `NewerVersionAvailable` | Dependency upgrades are intentionally not part of this branch. |
| 4 | `GradleDependency` | Same policy: no casual dependency upgrades. |
| 2 | `UsableSpace` | Storage reporting; existing behavior. |
| 2 | `ApplySharedPref` | Existing persistence calls. |
| 2 | `AndroidGradlePluginVersion` | Toolchain version notice. |
| 1 each | `ObsoleteSdkInt`, `ExportedService`, `DataExtractionRules`, `ChromeOsAbiSupport` | Existing manifest/resource notes. |

The `localeConfig` API-level warning and the app-bundle language-split warning were resolved
by `tools:targetApi="33"` and `bundle { language { enableSplit = false } }`.

## 4. APK evidence

| Artifact | Size | SHA-256 |
|---|---|---|
| `app/build/outputs/apk/debug/app-debug.apk` | 44,306,355 bytes | `f57a48bcda8d421f01669f24cb9e682944915b7db751315f7290c829155a664d` |
| `app/build/outputs/apk/release/app-release-unsigned.apk` | 35,783,279 bytes | `54d72ea88693dbcb324f8aae53b7550e830d6ad0ef6f81173cf10fa574c1a756` |

Package metadata: `com.path.player`, versionCode `7`, versionName `4.0.0`, `minSdk 26`,
`targetSdk 36`, `compileSdk 36`.

The release APK is unsigned; this branch does not add signing material. The debug APK is a
build artifact of this environment and is not published to a release page.

## 5. Persian and RTL evidence

- `MainActivity.attachBaseContext` applies `fa-IR` and RTL before any screen is composed.
- `AndroidManifest.xml` declares `android:supportsRtl="true"` and
  `android:localeConfig="@xml/locales_config"`; `locales_config.xml` lists `fa-IR` first.
- `OsTheme(forceRtl = true)` provides `LayoutDirection.Rtl` to every Compose screen.
- `OsBidiText` isolates clocks, filenames, URLs, codecs and mixed tokens; `OsBidiTextTest`
  verifies the isolation characters.
- `OsNumbers` is used for human counts, percentages, steps and sizes; `OsNumbersTest`
  verifies Persian digits and units.
- Back, playlist and search icons use `Icons.AutoMirrored` variants.
- Every visible string introduced or edited in this branch is Persian. Technical tokens
  (MP4, MKV, HEVC, AES-256-GCM, Keystore, Vosk, SRT, URLs) are preserved and surrounded by
  Persian labels.
- There is no `res/values/strings.xml` string catalog to migrate: the app's user-facing copy
  is inline Persian. The audit therefore covered inline strings and interpolations.

## 6. Explicitly not verified

This environment has no emulator and no `/dev/kvm`. The following are **not** claimed as
runtime-verified:

- Visual screenshots in dark and light themes.
- TalkBack traversal, focus order and spoken Persian labels on a device.
- System font scaling at 200% and long Persian string truncation on a real screen.
- Tablet/expanded-window layout on a physical or emulated large screen.
- Playback, codec coverage, HDR, PiP, background audio and gestures.
- Vault decryption and playback through the Media3 `DataSource`.
- Keyguard prompts for app lock and vault lock.
- ASR model download/install and real transcription.
- Release signing and store distribution.

These items are listed as device QA work, not silently marked complete. The AURORA visual
ambition is a design target; no numerical visual score is claimed as measured.
