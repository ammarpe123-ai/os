# Repository guide

## Project

Offline-first Android video player (`com.path.player`). Kotlin + Jetpack Compose,
Material 3, Media3, Gradle 8.13, Kotlin 2.2.20, Compose BOM 2025.10.01, media3 1.11.1,
`minSdk 26`. Modules: `:app`, `:core:common`, `:core:media-model`, `:core:playback-api`,
`:core:library-api`, `:platform:execution`.

## Build and verify

Requires JDK 17 and an Android SDK (build-tools 35). Example environment:

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon :app:assembleDebug
./gradlew --no-daemon test testDebugUnitTest :app:lintDebug :app:assembleRelease :app:assembleDebugAndroidTest
```

There is no emulator in the default environment (`/dev/kvm` absent); UI changes are verified
by compilation, unit tests and lint, and must be flagged for device QA.

## Architecture notes

- `MainActivity.kt` is large and owns playback, library state, persistence and navigation.
  Keep state hoisted there; screens stay stateless and callback-driven.
- `designsystem/` holds the OS design system: `OsTheme.kt` (colors, typography, shapes),
  `OsAppearance.kt` (persisted appearance model + pure store), `OsMotion.kt`,
  `OsLayoutMetrics.kt`, `OsBidiText.kt`.
- `OsPalette` is a `@Composable` façade; read colors inside composables only. In light mode
  `onAccent` is white, in dark mode it is near-black — never use `background` as a content
  color on accent surfaces.
- `ui/` holds screens, the shell and pure browse models (`LibraryBrowseModel`,
  `FolderBrowseModel`) that are unit-tested.
- `ui/studio/` holds the Studio suite. Shared `StudioCard`/`StudioSubHeader` live in
  `StudioScreen.kt`; restyling there propagates to the sub-pages.
- Model center: `studio/ModelCatalog.kt` (definitions) → `studio/ModelInstaller.kt`
  (download/validate/install orchestration) → `studio/MediaTools.kt`
  `LocalModelPackageStore` (private storage). `studio/ModelDownload.kt` is the pure install
  state machine. Vosk models are **not** bundled; the app downloads official HTTPS ZIPs
  opt-in and validates structure via `studio/asr/VoskModelArchive.kt`. Vosk is ASR only —
  never claim translation. UI entry point: `ui/studio/AutoSubtitlePanel.kt`.
- OS 3.1 subtitle intelligence: engine availability is truthful in `studio/asr/AsrEngine.kt`
  (Whisper.cpp is experimental/unavailable, never runnable). Language/model mismatch guards live
  in `AsrLanguagePolicy.kt`, Persian orthographic normalization in `PersianTextNormalizer.kt`,
  WER/CER evaluation in `PersianWerEvaluator.kt`, and the GGML header boundary in
  `WhisperGgmlModelProbe.kt`. Full status, limitations and verification:
  `docs/OS3.1-PERSIAN-SUBTITLE-INTELLIGENCE.md`. The 2026-12-15 cross-cutting bugfix
  ledger is `docs/OS3.1-COMPREHENSIVE-BUGFIX-2026-12-15.md`.
- Persian strings are inline and the app is RTL. Use `OsBidiText` for clocks, sizes and
  technical values so LTR runs stay intact.
- OS 3.0 personalization lives in `feature/player/PlayerBehaviorPreferences.kt` (control
  scale, gesture mode, one-hand, auto-hide, keep-screen-on; SharedPreferences
  `os_player_behavior`), `PlaybackProfile.kt` (movie/series/learning/custom) and
  `SleepTimer.kt` (pure policy + wall-clock countdown in `MainActivity`). First-run guidance
  is `feature/onboarding/OnboardingModel.kt` (`os_onboarding`). Every toggle is applied to
  real `PlayerView`/`OsGesturePlayerView` behavior in `ui/PlayerScreen.kt`.
- Library duplicate detection is `library/DuplicateDetector.kt`; the library filter,
  reclaimable-size summary and group actions consume it in `ui/LibraryScreen.kt`.
- Subtitle attachments keep a bounded previous-revision history in
  `subtitles/SubtitleAttachmentStore.kt`; Subtitle Studio restores or deletes revisions
  through the same store.
- `studio/TranscriptInsights.kt` derives chapters, silence spans, an extractive summary and
  a script/stop-word language hint only from existing cue timing and text. Do not describe
  the summary as generative or the hint as translation.

## Conventions

- Do not upgrade dependencies casually; follow the versions in `gradle/libs.versions.toml`.
- Do not add controls that are not wired to real behavior.
- Preserve `com.path.player`, `minSdk 26`, backup schema and storage behavior.
- Version lives in `gradle/libs.versions.toml` (`app-version-code`, `app-version-name`).
