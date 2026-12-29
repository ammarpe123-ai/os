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

## OS 4.0 foundation (branch `openhands/os-4.0-foundation-20261215`)

- Version identity: `app-version-code = 8`, `app-version-name = 4.0.0` (final completion build).
- `com.path.player.os4` is the capability/experience layer:
  `OsExperienceMode` + `OsExperiencePolicy` (Simple/Advanced/Professional gating, persisted in
  `OsAppearance.experienceMode`), `OsFeatureCatalog` (the single truthful status list rendered
  by `ui/studio/CapabilityMatrixScreen.kt`), `PlaybackEnginePolicy` (speed clamp, frame step,
  decoder preference), `MediaCapabilityReport` + `AndroidMediaCapabilityProbe` (real
  `MediaCodecList` probing; unknown report is conservative).
- Private vault: `com.path.player.security.vault` implements a chunked AES-256-GCM container
  (`VaultCrypto`, format `OSVLT4`), a Keystore-wrapped data key (`VaultKeyProvider`), an
  authenticated index (`VaultRepository`) and a Media3 `DataSource` (`VaultDataSource`) wired
  into `OsPlayerEngine` via `DefaultMediaSourceFactory`. Playback uses `osvault://<id>`.
  UI: `ui/studio/VaultScreen.kt`. Device playback QA is still pending; never call the vault
  "obfuscation" or claim recovery after Keystore loss.
- Learning Mode: `studio/LearningMode.kt` derives cloze flashcards and multiple-choice
  questions deterministically from transcript cues. `ui/studio/LearningScreen.kt` renders them.
- Semantic search: `studio/SemanticTranscriptSearch.kt` is BM25 over cue terms plus a bounded
  one-edit/prefix tolerance, labelled "lexical" in the UI. It is not an embedding model.
- Subtitle intelligence: `subtitles/SubtitleQuality.kt` (overlap/gap/duration/CPS/line/duplicate
  checks + readability score), `SubtitleGlossary.kt` (repeated terms with real context),
  `SpeakerTurnSegmentation.kt` (pause-based positional turns, **not** speaker identity),
  `SubtitleMerger.kt` (bilingual merge with offset), `SubtitleQualityFixer.kt` (safe dedupe and
  overlap repair). UI: `ui/studio/SubtitleQualityScreen.kt`; tests under
  `app/src/test/java/com/path/player/subtitles/*`.
- Media export: `services/MediaTrimExporter.kt` remuxes with MediaExtractor/MediaMuxer
  (lossless trim + audio-only). Video start snaps to the previous keyframe. No transcoder ships,
  so codec/container conversion stays unavailable. UI: `ui/studio/MediaExportScreen.kt`; pure
  range validation: `studio/MediaExportPlan.kt`.
- Android TV: manifest declares optional leanback, a TV banner and `LEANBACK_LAUNCHER`. D-pad
  focus QA on a TV device is still pending.
- Tests: `app/src/test/java/com/path/player/os4/*`, `security/vault/*`,
  `studio/SemanticTranscriptSearchTest.kt`, `studio/LearningModeTest.kt`. Device-only:
  `app/src/androidTest/java/com/path/player/security/vault/*`.
- App lock: `security/lock/AppLockPolicy.kt` is the pure scope/timeout policy,
  `AppLockStore.kt` persists only `scope` + `timeout` in `os_app_lock`, and
  `DeviceCredentialGate.kt` delegates verification to `KeyguardManager`
  (`createConfirmDeviceCredentialIntent`). UI: `ui/AppLockScreen.kt`; the root gate is in
  `MainActivity` and the vault gate is in `VaultScreen`. OS never stores a PIN/biometric.
  A device without a secure lock screen is told the truth and cannot enable the lock.
  The saved lock flag carries a per-process id, so process death restores locked, while
  rotation keeps the session. The keyguard prompt's own stop/start is not counted as
  backgrounding, so an immediate timeout does not relock right after a successful unlock.
- Smart Timeline: `feature/player/SmartTimeline.kt` derives chapters from transcript pauses
  and silence spans from cue gaps (no scene detection). `ui/SmartTimelineBar.kt` draws the
  seekable bar and the chapter transport in the playback sheet. No transcript means no bar.
- Tests: `app/src/test/java/com/path/player/os4/*`, `security/vault/*`, `security/lock/*`,
  `feature/player/SmartTimelineTest.kt`, `studio/SemanticTranscriptSearchTest.kt`,
  `studio/LearningModeTest.kt`. Device-only: `app/src/androidTest/java/com/path/player/security/vault/*`.
- Docs: `docs/OS4.0-PRD-ARCHITECTURE-ROADMAP.md`, `OS4.0-CAPABILITY-MATRIX.md`,
  `OS4.0-PRIVATE-VAULT-SECURITY.md`, `OS4.0-DECISION-LEDGER.md`,
  `OS4.0-COMPLETION-2026-12-15.md`.
- Completion branch: `openhands/os-4.0-completion-20261215` continues the foundation branch;
  PR #7 and its branch must stay untouched.

## OS 4.1 advanced engines (branch `openhands/os-4.0-advanced-engines-ecosystem-20261216`)

- Version identity: `app-version-code = 9`, `app-version-name = 4.1.0`.
- Translation: `services/TranslationLanguages.kt` (59 ML Kit languages incl. `fa`) and
  `services/MlKitTranslationProvider.kt` (implements `SubtitleTranslationProvider`). Each
  language-pair model downloads once with consent and then runs offline; cue timing is preserved.
- Embeddings: `studio/embedding/WordPieceTokenizer.kt`, `VectorMath.kt`, `EmbeddingIndex.kt`,
  `OnnxEmbeddingEngine.kt` (ONNX Runtime Mobile) and `HybridTranscriptSearch.kt` (vector + BM25,
  explicitly labelled). The ONNX model and `vocab.txt` must be supplied locally.
- Diarization: `subtitles/diarization/{MfccExtractor,SpeakerEmbedding,SpeakerClusterer,
  DiarizationEvaluator,DiarizationPipeline,DiarizationService}.kt`. Real MFCC + agglomerative
  clustering; low-confidence windows are labelled «نامشخص», never guessed.
- Vision Q&A: `studio/vision/{FrameSampler,VisionGrounding,OnDeviceVisionQa,RemoteVisionQa}.kt`.
  Real frame extraction + ML Kit labels/Latin OCR; answers cite inspected frames only. No
  generative VLM and no Persian OCR.
- Transcoding: `studio/TranscodePlan.kt` + `services/VideoTranscoder.kt` (Media3 Transformer) +
  `services/TranscodeCapabilities.kt` (real `MediaCodecList` encoder probe). MP4 output only.
- HDR: `feature/player/HdrToneMapping.kt` decision feeds `VideoTranscoder.transformerHdrMode`.
- Sync/remote: `sync/{SyncCrypto,Pairing,SyncProtocol,SyncState,RemoteCommand,
  LocalSyncTransport,SyncDiscovery}.kt`. Shared-secret pairing + 6-digit code, AES-256-GCM with
  anti-replay counter, bounded commands, LWW merge with conflict detection, NSD discovery.
  `OsAppShell` applies commands to the live player. LAN only; no cloud backend.
- Plugins: `plugin/{PluginManifest,PluginSignature,PluginRegistry,PluginRuntime}.kt`. Versioned
  manifest, fixed permission allowlist, ECDSA P-256 trust store, persistent lifecycle, bounded
  declarative transform sandbox. Arbitrary DEX is intentionally not executed in-process.
- Whisper.cpp: UNAVAILABLE in-app (no JNI binding / device validation). Offline ASR ships through
  Vosk. `.github/workflows/whisper-ndk.yml` is an opt-in, checksum-pinned (v1.9.6) NDK build of
  static libs only; it does not wire them into the APK.
- Vector search: engine real and tested but model/vocab are not bundled, there is no install path,
  and it is not wired to live search — catalog reports `search.embedding` UNAVAILABLE. Live search is
  labelled BM25.
- UI: `ui/studio/AdvancedEnginesScreen.kt` (Studio → «موتورهای پیشرفتهٔ OS 4.1»).
- Docs: `docs/OS4.1-ADVANCED-ENGINES-2026-12-16.md`, `docs/OS4.1-RELEASE-STATUS-FA.md`.
- Release gate: CI artifact `os-player-4.1.0-apks` (includes `apk-metadata.txt`). Machine-verifiable
  capability matrix lives at `app/src/test/resources/os4-capability-matrix.json`; regenerate with
  `OS_MATRIX_WRITE=1 ./gradlew :app:testDebugUnitTest --tests '*CapabilityMatrixSnapshotTest'`.
  Release APK is unsigned (no signing key in repo); debug APK is debug-signed.
- Delivery build (2026-12-16): GitHub Release `os-4.1.0-delivery-20261216` publishes
  `os-player-4.1.0-debug.apk` (debug-signed) and `os-player-4.1.0-release-unsigned.apk`,
  built by Android CI from `144bd69`. No physical-device QA was performed; Vault, app lock,
  HDR, transcoding, LAN sync, diarization and vision Q&A remain device-untested.

## OS 4.1 audit remediation (branch `openhands/os-4.0-advanced-engines-ecosystem-20261216`)

- Ledger: `docs/OS4.1-AUDIT-REMEDIATION-2026-12-17.md` (IDs, severity, reproduction, root cause, fix, tests).
- Vault-origin playback is app-level gated: `vaultPlaybackLocked` in `MainActivity` is saved with
  `ProcessSession.id`, re-arms on timeout/background, pauses on notification resume, and blocks
  `startPlayback` unless the item came straight from an authenticated `VaultScreen`. Vault media is
  excluded from PiP (`PlayerUiState.pipAvailable = false`).
- App lock never unlocks when the device has no secure lock screen. The gate explains the
  requirement and offers Android security settings plus an explicit "disable OS lock" action.
- Library is folder-first through `ui/LibraryHubScreen.kt` (folders default, optional all-videos).
  Studio is an overflow management hub, not a primary tab; `FOLDERS` deep links resolve to Library.
- Player has one authoritative overlay state and one floating tools chevron in portrait and
  fullscreen. The unified sheet includes subtitle generation bound to the active media URI, with
  English ASR source models and multiple ML Kit target languages (not Persian-only).
- Library identity is volume + relative path (`LibraryVideo.volumeName`). API 26–28 derive both
  from `DATA`; API 29+ use `RELATIVE_PATH`/`VOLUME_NAME`.
- Transcript storage is no longer capped at 500 on read/replace; backup still enforces a 5,000
  transcript count and a 25 MiB serialized limit.
- Vault isolation is enforced at storage boundaries: history/favorites/playlists, `StudioStore`
  metadata/transcripts/watch events and subtitle attachments reject `osvault://`; every
  `startPlayback` requires a vault item to come directly from an authenticated `VaultScreen`,
  and pending imported subtitles are never attached to vault media.
- Folder identity uses volume + full path; null-volume SAF entries use their provider URI source
  so they cannot merge with MediaStore paths. Folder selections reset on navigation and are
  pruned after rescans; folder scans and device scans cancel stale jobs and gates, including on
  permission loss.
- Verification (2026-12-17): `:app:compileDebugKotlin`, `:app:testDebugUnitTest` (849 tests,
  0 failures), `:app:lintDebug`, `:app:assembleDebug` all BUILD SUCCESSFUL. Debug APK:
  `app/build/outputs/apk/debug/app-debug.apk`, SHA-256
  `8f0ace2e3f4bb6de93dda95a3224331eda36e81d450a226b6d2750faa9f9d31e`, debug-signed
  (`CN=Android Debug`). No physical-device QA was performed; vault/app-lock/PiP/gesture and
  provider-failure paths remain device QA pending.

## OS 4.1 Part 2: subtitle workflow and in-player tools (branch `openhands/os-4.0-advanced-engines-ecosystem-20261216`)

- Ledger: `docs/OS4.1-PART2-SUBTITLE-TOOLS-AUDIT-2026-12-17.md`.
- Async subtitle attach is gated by `feature/player/SubtitleAttachTargetPolicy.kt`. The live player
  identity is re-read **after** the IO, immediately before `startPlayback`, so a media switch during
  generation or import can never restart the old video or attach a subtitle to the wrong item.
- Transcription progress is per-media: `studio/asr/TranscriptionPresentationPolicy.kt` keeps a
  single-slot service honest. A job for video A is shown as "another video is transcribing" under
  video B, never as B's progress.
- Remote vision responses are bounded by `studio/vision/BoundedHttpBody.kt` (1 MiB body, 8k answer).
- Studio is the **management** hub (models, vault, backup, storage, plugins, advanced engines).
  Playback-time tools live only behind the single floating chevron. `ui/studio/StudioCapabilityInventory.kt`
  records the action-to-home mapping and is enforced by `OsCapabilityInventoryTest`.

## AURORA UI 2.0 (2026-12-18)

- Presentation-only redesign on the OS 4.1 branch. No package, version, schema, engine or
  capability changes.
- Tokens: `OsColors.auroraIce` / `auroraViolet`; brushes `auroraIceVioletBrush`,
  `auroraHeroBrush`, `auroraMediaScrimBrush` in `designsystem/AuroraSurfaces.kt`.
- Shared UI: `ui/components/Aurora2Components.kt` (`AuroraPageHeader`, `AuroraHeroCard`,
  `AuroraStatStrip`, `AuroraEmptyState`, `AuroraNotice`, ...). Prefer these over one-off
  headers so RTL and contrast stay consistent.
- Pure models: `ui/aurora2/{AuroraHomeModel,AuroraLibraryModel,AuroraPlayerChromeModel,
  AuroraSettingsModel,AuroraNavigationModel}.kt`; tests in `app/src/test/.../ui/aurora2/`.
- Home sections render only from real data; smart collections are deterministic
  (resume/recent/series/unseen) and never invent URIs.
- Library header lives in `LibraryHubScreen`; `LibraryScreen` owns search/filter/sort/
  selection. Folder detail keeps volume + relative-path semantics.
- Player overlay and tools are driven by `AuroraPlayerChromeModel`; unavailable tools are
  disabled with a reason.
- Settings has Persian section search; navigation switches to a rail at the shared
  breakpoint and lists history in “more” only when history exists.
- Report: `docs/OS4.2-AURORA-UI-2.0-2026-12-18.md`. Device/emulator QA still pending.

## OS 4.3 AURORA subtitle intelligence (branch `openhands/os-4.0-advanced-engines-ecosystem-20261216`)

- One-tap flow: `TranscriptionService.startAuto` → `LanguageDetectionCoordinator` (container
  tag + bounded Vosk probe + ML Kit language-id) → `SpokenLanguageDetector` (evidence,
  hysteresis, code-switch evidence, unknown stays unknown) → `LanguageRoutingPolicy` (never
  runs an English model on Persian audio or the reverse) → Vosk ASR → optional ML Kit
  translation with per-job consent → `TranslatedCueAligner` → `PersianSubtitleFormatter` →
  `TranslationQualityGuard` → SRT attachment.
- Target language defaults to Persian via `studio/SubtitleLanguagePreference.kt`
  (`os_subtitle_language`) and is independent of the source. UI: `ui/studio/AutoSubtitlePanel.kt`
  (source override, target chips, Persian style, real stages, pause/cancel, consent dialog).
- Translation model downloads are never silent. Cloud translation is not used automatically.
  ASR/translation run on-device; after speech models are installed, the only network step is
  the consented ML Kit model download.
- Provenance persists in `VideoTranscript.sourceLanguageTag`, `detectionEvidence`, and
  per-cue `TranscriptCue.sourceText`; the source transcript is saved before translation.
- Pause is checkpointed during ASR; after ASR the checkpoint is removed and the source
  transcript is durable, so pause during translation re-runs ASR on resume.
- Whisper.cpp remains unavailable and is not routed to. No dependency versions changed.
- Tests: `SpokenLanguageDetectorTest`, `LanguageProbePlannerTest`, `LanguageRoutingPolicyTest`,
  `TranslatedCueAlignerTest`, `PersianSubtitleFormatterTest`, `SubtitleEvaluationHarnessTest`
  (synthetic fixtures in `app/src/test/resources/subtitle-eval/`),
  `SubtitleLanguagePreferenceTest`, `SubtitleTranslationConsentTest`,
  `TranscriptionStatePolicyTest`, plus provenance/quality-guard tests.
- Doc: `docs/OS4.3-AURORA-SUBTITLE-INTELLIGENCE.md`. Device audio/playback QA still pending.

## OS — Effortless Experience 2.0 (2026-12-21)

- Presentation/IA increment on the OS 4.1 branch. No version, schema, permission, dependency or
  engine change.
- `ui/aurora2/EffortlessHomeModel.kt` is the single Home plan: hero mode (reuses
  `AuroraHomeModel.hero`), exactly one primary action (open player / resume / open video),
  quiet secondary actions, empty-library next steps, and the two real shelves. Tool visibility
  comes from `OsNavigationModel.overflowFor`.
- `ui/HomeScreen.kt` is now a player home: no statistics, folders, favourites or playlists
  shelves. "Open video" (SAF) is always reachable, and the continue shelf excludes the hero
  item. `ui/LibraryHubScreen.kt` also exposes an open-video action in its header.
- Settings: `AuroraSettingsModel.disclosure(mode, query, expanded)` drives one collapsed
  "پیشرفته" group (online tools + diagnostics); a matching search auto-expands it, Simple mode
  shows a truthful notice with a one-tap switch to Advanced.
- Onboarding card is `OnboardingModel.homePlan` (one sentence, open video, choose folder,
  skip). Step list and `os_onboarding` persistence are unchanged; replay stays in Settings.
- Tests: `EffortlessHomeModelTest`, `AuroraSettingsModelTest` (disclosure),
  `OnboardingModelTest` (home plan), `AuroraPlayerChromeModelTest` (subtitle hint).
- Increment 2 (player): `feature/player/PlayerQuickControls.kt` is the pure plan for the
  overlay's frequent actions (rewind / play-pause / forward + speed and subtitle chips) and
  `PlayerTouchTarget` keeps tappable height ≥ `MIN_TOUCH_TARGET_DP` across control scales.
  `ui/PlayerScreen.kt` renders one shared quick-control row in portrait and fullscreen; the
  progress panel drops its duplicate play-pause in the overlay (`showPlayPause`), and the
  portrait top overlay gains a direct fullscreen button. Tests: `PlayerQuickControlsTest`.
- Doc: `docs/OS4.4-EFFORTLESS-EXPERIENCE-2.0.md`. Device/emulator QA still pending.

## OS 4.5 — device-feedback polish (2026-12-21)

- Increment on the OS 4.1 branch for three real-device reports. No version, package, schema,
  permission, dependency, engine or network change. PR #11 stays draft/open/unmerged.
- Player controls: `OsGesturePlayerView` now consumes its own touch stream while forwarding to
  the existing `GestureDetector`. The previous `super.onTouchEvent` returned false on DOWN
  because Media3 `PlayerView` is non-clickable with `useController=false`, so the detector
  never saw UP and `onSingleTapConfirmed` never revealed the Compose overlay. Confirmed taps go
  through `performClick()` and `onSurfaceTap`; locked controls/sheets consume the tap.
- `feature/player/PlayerControlsVisibility.kt` owns `PlayerControlsState`; a valid surface tap
  always reveals, every interaction increments `interactionNonce` to restart the timer, and
  auto-hide is suppressed while paused, locked, under a sheet/menu, with accessibility enabled,
  or while not resumed. Default timeout is 7 s; `PlayerBehaviorPreferences.autoHideDelaySeconds`
  persists 4/7/10 s (`auto_hide_seconds`) and is exposed in Settings.
- Theme: `OsTheme.kt` has a deliberately tuned light palette and `OsSystemBars` (background
  color + icon polarity for both themes; API 29+ nav contrast scrim disabled). `OsTokens.kt`
  depth elevations are 2/4/10 dp; `AuroraSurfaces.kt` adds light-only surface gradients,
  borders, shadows and glass lift; shared setting/switch/segmented/chip components use
  `accentContainer`/`textPrimary` for readable selected states. `OsPaletteTest` covers
  system bars and muted/accent-container contrast.
- Subtitles: `SubtitleAppearance` defaults are 10 % bottom inset, 62 % background, bold and
  outline; new persisted edge-style (outline/shadow/none) and bold controls. Pure
  `SubtitleStyleSpec` is tested; `PlayerView.applySubtitleAppearance` remains the single
  renderer path for embedded and external SRT/WebVTT/ASS/SSA tracks. Track selection, timing
  and sync are untouched; user appearance overrides embedded ASS/SSA styling.
- Tests: `PlayerControlsVisibilityTest`, `PlayerBehaviorPreferencesTest`,
  `SubtitleStyleSpecTest`, `OsPaletteTest`. Verification: `:app:testDebugUnitTest`,
  `:app:lintDebug` (0 errors), `:app:compileDebugAndroidTestKotlin`, `:app:assembleDebug`.
- Doc: `docs/OS4.5-DEVICE-FEEDBACK-POLISH-2026-12-21.md`. **NOT DEVICE-VERIFIED**; no emulator
  or physical-device QA in this environment. This is not completion of Effortless Experience 2.0.

## OS 5.0 bug-fix rounds (2026-12-21, same branch)

- Ledger: `docs/OS5.0-BUGFIX-LEDGER-2026-12-21.md` (five rounds: defects, root cause, fix,
  tests, verification, residual risk). Not a bug-free claim.
- `engine/playback/PlaybackAccessGate.kt` is the process-wide gate shared by the Activity
  (writer) and `OsPlaybackService` (reader). `PlaybackAccessPolicy` decides which commands are
  mutating; `OsPlaybackSessionCallback.onPlayerCommandRequest` rejects them and a player
  listener pauses if a gated item still becomes `playWhenReady`. `COMMAND_STOP` and read-only
  commands are always allowed. The service seeds the gate from `AppLockStore` on start.
- Sleep timer: the deadline is armed in `OsPlaybackService` (`SleepTimerScheduler`,
  handler + `setAndAllowWhileIdle` backup, no extra permission). The Activity only renders the
  label and keeps a fallback pause. A late alarm still pauses; an early one re-arms.
- Subtitle timing offset: `SubtitleAttachmentStore.applyTimingOffset` recomputes from an
  immutable `<digest>.origin.<ext>` copy, records `originFileName` + `appliedOffsetMs`, and is
  idempotent. Never re-apply an offset to an already shifted attachment.
- `TranslationQualityGuard` has `blockingIssues` (correctness) and `advisoryIssues`
  (CPS/layout). An unusable cue is returned as `TranslatedCue.untranslated = true`; the
  transcription job repairs only those cues with the source line plus a warning. The manual
  translation pipeline rejects any untranslated cue.
- Vault URIs: `MediaIdentity.isVault` is true for every `osvault:` URI (well-formed or not),
  `MediaIdentity.vaultItemId` parses ids canonically, `MediaIdentity.vaultUri(id)` builds them.
  `VaultDataSource` rejects malformed vault URIs instead of falling through.
- Edge-to-edge: the player insets itself (status bar for the top overlay, navigation bar for
  content/sheet/error card). `OsSystemBarsOverlay` makes `OsTheme` use black bars with light
  icons while the player is composed. History and the expanded rail use `safeDrawing`.
- Device QA still pending for the session gate, sleep-timer alarm, insets and status-bar
  polarity; `OsPlaybackSessionGateInstrumentedTest` compiles and must run on a device.

## OS 5.0 — five-round bug-fix audit (2026-12-21)

- Ledger: `docs/OS5.0-BUGFIX-LEDGER-2026-12-21.md` (rounds 1–5, IDs, root cause, fix, tests).
- No version, package, schema, permission, dependency, signing or release-setting change.
- Player: overflow menu is closed by any chrome hide; Back is handled below the PiP early
  return; portrait player and the navigation rail consume real system insets; the status bar
  uses light icons over the black player.
- Vault/app lock: playback gating lives in `engine/playback/PlaybackAccessGate` and is enforced
  inside `OsPlaybackService` command policy, not only in the Activity. `vaultPlaybackSuspended`
  is derived from the restored lock state, so rotation never re-arms it. The vault screen keeps
  an unlocked session across rotation (per-process saver) and re-gates on background.
- Sleep timer: `feature/player/SleepTimerScheduler` is a service-side wall-clock alarm, so it
  fires with the screen off; expiry pauses through a trusted service action.
- Subtitles: the displayed offset is absolute to the original source
  (`SubtitleAttachmentStore` rebases on a lost origin instead of double-applying), export
  sanitises blank lines/CRLF (`SubtitleCueTextExport`), and `SubtitleDelayPolicy.step` keeps the
  ±250 ms buttons inside the supported range.
- Translation: one bad cue no longer discards a file. `SubtitleTranslationPipeline` returns
  `SubtitleTranslationOutcome(text, untranslatedCues)` and keeps the source line for rejected
  cues; only a fully failed translation is refused.
- Media identity: `MediaIdentity.parseVaultUri` is the single canonical `osvault://` parser used
  by `isVault` and `VaultDataSource`.
- Tests: 1199 JVM tests green, lint 0 errors. Device QA still pending for vault, app lock, PiP,
  MediaSession gating and rotation.

## OS 5.1 integration & behavior audit (branch `integration/os-5.1-full-behavior-audit-20261223`)

- Base: `openhands/os-4.0-advanced-engines-ecosystem-20261216` @ `2a94486`; six OS 5.1 unit
  branches were cherry-picked onto it and verified with `git patch-id` (see
  `docs/OS5.1-INTEGRATION-BEHAVIOR-AUDIT.md`). Do not modify the shared source branch, `main`, PR #11,
  signing or release config; push only this integration branch.
- Integration fixes: `feature/player/IncomingMediaPolicy.kt` stops a recreated Activity from
  consuming the launch intent twice; `feature/player/SubtitleSaveTargetPolicy.kt` stops a completed
  subtitle save from restarting a video the user already switched away from;
  `RemoteVisionQa` runs on `Dispatchers.IO` and rejects redirects; `AppLockStore` commits its two
  security keys synchronously; sync sealed-frame reads use `MAX_SEALED_FRAME_BYTES`, `REVOKE` closes
  the listening socket, and pairing codes require exactly six digits.
- Translation terminology memory: `subtitles/TranslationGlossary.kt` + `TranslationGlossaryStore.kt`
  (local JSON, 200 entries) are enforced by `SubtitleTranslationEngine` in both the one-tap ASR path
  and `SubtitleTranslationPipeline`; `ui/studio/TranslationGlossaryEditor.kt` is embedded in the
  auto-subtitle and manual translation panels. It verifies/repairs names deterministically; it does
  not force ML Kit to choose a term and never invents a translation.
- Model decision: no portable Persian↔English model is bundled. HF metadata evidence (NLLB-200
  600M: CC-BY-NC-4.0, ~2.46 GB fp32; M2M100 418M: MIT, ~1.94 GB fp32; OPUS-MT licence/size not
  verified) is recorded in `docs/OS5.1-TRANSLATION-AND-UX-ROADMAP.md`. ONNX Runtime exists but has
  no translation model/tokenizer/install path. Do not claim offline translation beyond ML Kit.
- Verification for this branch: 1259 JVM tests, 0 failures; lint 0 errors; `compileDebugAndroidTestKotlin`
  and `assembleDebug` pass; debug APK SHA-256 `3155503b2f83acb6077a38c8e2dba6a5b0e06e2ea09206f83be639aa91e2ec36`.
  No emulator/device QA.

## OS 5.2 translation & experience (branch `feature/os-5.2-translation-and-experience-20261223`)

- Base: `integration/os-5.1-full-behavior-audit-20261223` @ `c5c5cd3`. Isolated feature branch;
  never modify `main`, the shared OS 4.1 branch, the OS 5.1 integration branch or PR #11.
- Provider contract: `services/OnlineFeatureContracts.kt` adds `TranslationCapabilities`
  (`contextWindowCues`, offline/network requirements, download size, notes); ML Kit reports
  `contextWindowCues = 1`. `services/TranslationEngineCatalog.kt` is the truthful candidate list
  (ML Kit ready; NLLB-200 CC-BY-NC and M2M100 MIT recorded, not integrated; OPUS unverified).
- Engine: `services/TranslationCache.kt` keys on source/target/provider/model/glossary/text/context;
  `services/ContextualTranslation.kt` bounds groups and refuses an unsafe split;
  `services/TranslationQualityGuard.kt` now accepts only acronym phrases as multi-word Latin
  output for a Persian target. `TranslationGlossary` supports pair-scoped entries, deterministic
  removal and reported conflicts while keeping legacy unscoped entries.
- UI: bilingual two-line SRT export with configurable order (`subtitles/BilingualSubtitleComposer.kt`),
  provider capability/offline/context status in `ui/studio/AutoSubtitlePanel.kt`, consent and
  progress in `services/OsSubtitleTranslationPanel.kt`, and a translation-engine status card in
  `ui/studio/AdvancedEnginesScreen.kt`. Per-line font sizing is not claimed.
- Player: `feature/player/PlayerQueuePolicy.kt` validates persisted repeat mode and shuffle
  availability; repeat/shuffle are applied to the real player and persisted in
  `os_player_behavior`. `feature/player/DialogueSearch.kt` folds Arabic/Persian letter and digit
  forms; the player sheet can seek to a stored transcript cue. No global search index.
- Benchmark: `services/TranslationBenchmark.kt` + `app/src/test/resources/translation-eval/`
  (18 samples). Harness checks only; ML Kit quality is not measured without a device.
- Verification: 1,323 debug and 1,323 release JVM tests, 0 failures; lint 0 errors;
  `compileDebugAndroidTestKotlin`, `assembleDebug`, `assembleRelease` pass. No device/emulator QA.
- Doc: `docs/OS5.2-TRANSLATION-AND-EXPERIENCE-2026-12-23.md`.

## OS 6.0 — PRISM media intelligence (branch `development/os-6.0-media-intelligence-20261223`)

- Base: OS 5.2 @ `cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c`. Isolated development branch; never modify
  `main`, shared OS 4.1, OS 5.1 integration, OS 5.2 feature, PR #11, release branches/tags or signing.
  Installed `app-version-name` stays `4.1.0`; OS 6.0 is the program/design generation until a release step.
- Identity: `designsystem/OsIdentity.kt` (`OsPrismMark`, `osPrismBrush`, `osPrismEdgeBrush`, shared
  Persian eyebrows). Shared header/command bar/status pill: `ui/components/Os6Components.kt`.
- Intelligence search: `ui/os6/MediaIntelligence.kt` is a pure lexical search over normalized library
  titles and stored transcript cues (Arabic/Persian folding, all-token matching, vault excluded,
  bounded results, missing-media rows unplayable). Caption says lexical, not semantic.
- UI: `ui/MediaIntelligenceScreen.kt` (Home/Library entry, honest transcript-coverage pill, dialogue
  hits show real cue time). Home and Library hub use PRISM headers; Settings About separates the
  installed version from the OS generation.
- Jump to line: `MainActivity` passes `onPlayAt(uri, startMs)` into `startPlayback(resumeAtMs)`.
  Transcripts are loaded from `StudioStore.transcripts()` only when the search screen opens.
- Capability catalog: `assistant.library.intelligence` = IMPLEMENTED; snapshot regenerated with
  `OS_MATRIX_WRITE=1 ./gradlew :app:testDebugUnitTest --tests '*CapabilityMatrixSnapshotTest'`.
- Verification: 187 classes / 1334 tests, 0 failures; lint 0 errors; `compileDebugAndroidTestKotlin`
  and `assembleDebug` pass. Debug APK SHA-256
  `7bb18efa6c278a1c670f556e2a232c46898c9bcb2624d93bf3361ddb49bf41d2`. No emulator or device QA.
- Docs: `docs/OS6.0-PRODUCT-AND-DESIGN-SPEC.md`, `OS6.0-BASELINE-AUDIT.md`,
  `OS6.0-IMPLEMENTATION-ROADMAP.md`, `OS6.0-VERIFICATION.md`, `OS6.0-IMPLEMENTATION-REPORT.md`.

### OS 6.0 Phase 1 — player and audio cohesion (2026-12-23)

- `feature/player/AudioSurfaceModel.kt` is the pure audio-surface policy: device-type → route,
  external-route priority, focus from `PLAYBACK_SUPPRESSION_REASON_*`, volume clamp/Persian percent,
  per-effect availability with reasons. `canChangeRouteInApp` is always false — Android has no
  supported API for an app to select the media output route.
- `engine/playback/AudioRouteMonitor.kt` (`rememberAudioRouteSnapshot`) reads
  `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` and updates on `AudioDeviceCallback` while the
  player is composed.
- `ui/AudioPlayerScreen.kt`: `AudioStage` is an audio-only visual layer with no pointer input, so
  the existing Media3 gesture host still receives taps/swipes; `AudioSurfacePanel` is the AUDIO sheet
  (route status, focus, real app volume, effect rows, existing `AudioStudioPanel`).
- `PlayerScreen`: PRISM eyebrow in the portrait top overlay, mark in the info card/stage, status pills from
  `AuroraPlayerChromeModel.statuses`, taller portrait canvas for audio-only, PiP disabled for
  audio-only. `PlaybackUiState` now carries `volume` + `suppressionReason`; `MainActivity` wires
  `onVolume` to the real player.
- Tests: `AudioSurfaceModelTest` (10), status tests in `AuroraPlayerChromeModelTest`, robustness
  tests in `PlayerQuickControlsTest`, URI-normalization regressions in `MediaIntelligenceTest`.
  Suite 188 classes / 1353 tests, 0 failures; lint 0 errors; debug APK SHA-256
  `97883043f57849cfe0f7bb6baa0dff2784dff0bfd69a1a7f4305365882ca911e`. Device QA pending.

### OS 6.0 Phase 2 — library resilience and scale (2026-12-23)

- `ui/os6/MediaIntelligenceIndex.kt`: immutable snapshot index. `build(videos, transcripts)`
  precomputes normalized title/path/URI and folded cue text once; `query(...)` folds only the query
  and does all-token substring checks. `MediaIntelligenceSearch.search` is now a one-shot wrapper
  over it. Rebuild is keyed by `remember(videos, transcripts)`; `snapshotKey(...)` exposes the same
  idea for tests. Watched state is a query parameter. Vault excluded on both sides. Still lexical.
- `library/SeriesModel.kt`: `detect(fileName)` is strict (single unambiguous `SxxEyy`/`1x03`/
  `Season N Episode M`, folds Persian/Arabic-Indic digits, returns null on conflict/out-of-range).
  `refine(...)` upgrades a Persian-digit movie parse. `groupSeries(...)` is deterministic and keeps
  original `LibraryVideo` identity; `MediaLibraryGrouping.groupSeries` delegates here.
- Integration: `LibraryScreen` refines + groups via `SeriesModel`; `LibraryHubScreen` shows a
  read-only "N سریال • M قسمت" `Os6StatusPill` when unambiguous series exist;
  `MediaIntelligenceScreen` builds the index once.
- Persistence: **no schema change**; grouping and the index are runtime-only. `LibraryMigrationTest`
  proves legacy/forward-compatible/malformed/vault transcript JSON still loads without reset.
- Tests: `MediaIntelligenceIndexTest` (18), `SeriesModelTest` (19), `LibraryMigrationTest` (7),
  `MediaIntelligenceIndexBenchmarkTest` (1, correctness only). 5k-cue JVM benchmark median
  ~0.36 ms query / ~28 ms build (not asserted). Suite 192 classes / 1398 tests, 0 failures; lint 0
  errors; debug APK SHA-256 `e611659843ade0df4242fd328a259fec8657503b21f9088b033bfa08472fb46e`.
  Device QA pending.

### OS 6.0 Phase 2 — additive completion (2026-12-23)

- `library/SeriesModel.kt` now also detects folder-derived series: `detect(fileName, relativePath)`
  and `refine(parsed, fileName, relativePath)` require exactly one season segment
  (`Season 2`/`S02`/`فصل ۲`), an explicit episode marker in the file name, and a parent folder title.
  `ambiguousEntries`/`looksEpisodic` report unresolved episodic files; they are never guessed.
- `ui/LibraryBrowseModel.kt`: `LibraryBrowseIndex` (`LibraryBrowseModel.index(entries)`) precomputes
  normalized search text and narrows with character 3-gram postings; results are parity-tested
  against `LibraryBrowseModel.apply`. `LibraryScreen` uses it per keystroke.
- `ui/LibraryHubScreen.kt`: `SERIES` tab backed by `SeriesOverviewScreen` (season cards, counts,
  loading/error/empty, ambiguous count). `SeriesGroupCard` is `internal` for reuse.
- Tests: `SeriesModelFolderTest` (7), `LibraryBrowseIndexTest` (3). Suite 194 classes / 1408 tests,
  0 failures; lint 0 errors; debug APK SHA-256
  `39c6447ac609b77d5229a29e396664b62afcb2e14ef9b0178656c22646b17196`. Benchmark median 0.247 ms,
  p95 0.498 ms. Device QA pending.

### OS 6.0 Phase 4 — media AI that is real (2026-12-24, authoring only)

- Branch `development/os-6.0-media-intelligence-20261223`, base `0df688a` (Phase 3). Report:
  `docs/OS6.0-PHASE4-MEDIA-AI-REPORT.md`.
- Search: `ui/os6/CueFullTextIndex.kt` is an immutable folded snapshot (DialogueSearch folding) with
  character 3-gram postings as a *candidate filter*; every candidate is verified with the unchanged
  all-token-substring predicate and legacy scoring, so results/ranking are identical to the old scan.
  Short-token queries fall back to scanning. Hits carry `cueIndex` and `cueId`
  (`<normalized uri>#<cue index>`) plus real cue timing; vault media/transcripts are excluded at build.
  `MediaIntelligenceIndex` delegates cue matching here and reuses `CueFullTextIndex.tokenize`.
- Chapters: `feature/player/ChapterEditing.kt` (`ChapterPlan`, `ChapterEditor.fromCues/rename/split`,
  `ChapterEditResult`, `ChapterEditIssue`) only renames or splits on real cue boundaries; invalid,
  empty, duplicate-start and stale-transcript splits are rejected. Plan keeps source cue timing and is
  session-scoped — chapter edits are **not persisted** (catalog entry is PARTIAL). UI is the existing
  Studio chapter page `ui/studio/SearchAndChapters.kt` (`StudioPage.CHAPTERS`); it now builds the plan
  with `ChapterEditor` instead of the read-only `ChapterDetector` list.
- Summary: `studio/SummaryGrounding.kt` re-resolves every summary line against the exact transcript
  (timing and whitespace-collapsed text must equal a cue), emits sentences with cue ids, drops
  unsupported lines and reports unavailable when nothing survives. UI in `ui/studio/AiStudioScreen.kt`.
- Catalog: `search.cue.fulltext` IMPLEMENTED, `assistant.summary.grounded` IMPLEMENTED,
  `playback.chapters.edit` PARTIAL; `os4-capability-matrix.json` regenerated. Semantic/embedding
  search stays UNAVAILABLE with enabling requirements documented in the Phase 4 report.
- **No tests, lint, Gradle build, instrumentation or device QA were run** (explicit user decision to
  defer until the complete OS 6.0 build). Test sources authored: `CueFullTextIndexTest`,
  `ChapterEditingTest`, `SummaryGroundingTest`. No schema change.

### OS 6.0 Phase 5 — privacy and recovery hardening (2026-12-24)

- Branch `development/os-6.0-media-intelligence-20261223`, base `290a292` (Phase 4). Report:
  `docs/OS6.0-PHASE5-PRIVACY-RECOVERY-REPORT.md`.
- Vault export: `VaultRepository.exportChecked(id, output)` returns `VaultExportOutcome`
  (`EXPORTED/NOT_FOUND/UNAVAILABLE/INTEGRITY_FAILED/IO_FAILED`) and authenticates every chunk before
  the first plaintext byte, so a corrupt/tampered container never yields a partial export; an invalid
  header/length reports `INTEGRITY_FAILED`, not "missing". `export` keeps its streaming contract.
  `ui/studio/VaultScreen.kt` exports through app-private staging and distinguishes the outcomes.
- App lock: `AppLockPolicy.enforceDeviceSecure` + `MainActivity.updateAppLock` never persist an
  enabled lock on a device without a secure lock screen. `security/lock/AppLockSessionState.kt` is the
  saved-state codec (per-process id): rotation keeps an unlocked session, process death discards it.
  `PlaybackAccessGate` is now published synchronously on `ON_STOP`/`ON_START`/unlock/disable/settings
  change, so a media notification cannot resume gated media in the recomposition gap.
- Backup: `BackupCodec.decodeReporting` → `BackupDecodeReport` skips malformed records with a
  `BackupSkipReason` code (never record text/URIs) and keeps valid ones; checksum, schema version and
  section limits still reject the whole file; a transcript is skipped whole. Strict `decode` (restore
  journal) unchanged. `BackupScreen` shows the Persian per-section skip breakdown.
- Catalog: `security.vault.export`, `security.playback.gate`, `ecosystem.backup.recovery` = PARTIAL;
  snapshot regenerated. Semantic search remains UNAVAILABLE. No schema/permission/dependency change.
- **No tests, lint, Gradle build, instrumentation or device QA were run** (explicit user decision).
  Test sources authored: `VaultExportIntegrityTest`, `BackupCodecReportingTest`,
  `AppLockDevicePolicyTest`, `VaultCorruptChunkExportInstrumentedTest`,
  `AppLockMatrixInstrumentedTest`, `BackupRecoveryInstrumentedTest`, plus cases in
  `PlaybackAccessGateTest` and `OsPlaybackSessionGateInstrumentedTest`. Phase 5 is NOT verified and
  OS 6.0 is NOT complete (Phase 6 and the full-build verification gate remain).

### OS 6.0 Phase 7 — AURORA 3.0 slice 1 (2026-12-24, authoring only)

- Branch `development/os-6.0-media-intelligence-20261223`, base `b3df09a` (Phase 6 docs), slice-1
  HEAD `ce3dcd0`. Report: `docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md`.
  **PARTIAL and NOT verified.**
- One header body: `Os6PageHeader` is the single implementation; `AuroraPageHeader` and
  `OsAuroraToolbar` delegate to it. `AuroraSectionHeading` renders through `OsSectionHeader`.
  `OsEmptyState` → `AuroraEmptyState`, `OsStatusPill(Boolean)` → `Os6StatusPill` (new `WARNING` tone),
  `OsMessageCard` → `AuroraNotice`, `OsConfirmDialog` → `Aurora3Dialog`. No caller had to change.
- Dialogs: `ui/components/Aurora3Dialog.kt` with `OsDialogTone` (CONFIRM / WARNING / DESTRUCTIVE) and
  pure `OsDialogTones.spec/icon`; destructive confirm is filled with `error`, never the accent. Zero raw
  `AlertDialog` call sites remain in `app/src/main/java`.
- Menus: `ui/components/Aurora3Menu.kt` (`Aurora3Menu`, `Aurora3MenuItem`, `Aurora3DestructiveMenuItem`);
  the player overflow uses it.
- Player chrome tokens: `designsystem/OsPlayerChrome.kt` (`osPlayerChrome()`, `OsPlayerChromeContrast`).
  `PlayerScreen`, `AudioPlayerScreen` and `PlaybackOverlayActions` contain no raw colour literals; chrome
  is light-on-dark in both themes by design and only the accent step differs.
- Accessibility: `designsystem/OsAccessibility.kt` (`OsActionId` → Persian label, `Modifier.osIconAction`,
  `OsA11y.MIN_TOUCH_TARGET_DP = 48`).
- Keyboard: `designsystem/OsKeyboardShortcut.kt` (pure `intent`/`hints`). Wired to the player only:
  Space = play/pause, F = fullscreen, Esc = close sheet/menu (never exits). The `/` search intent is
  defined but **not wired** and not advertised.
- Settings → About isolates the version name and app id with `OsBidiText.isolateLtr`.
- Still open: raw `.dp` literals across screens, `StudioSubHeader` removal, non-player menus, a shared
  sheet component, `/` shortcut, D-pad/TV focus, icon-set unification, performance measurement, and the
  four gates (`:app:testDebugUnitTest`, `:app:lintDebug`, `:app:compileDebugAndroidTestKotlin`,
  `:app:assembleDebug`). Tests authored, not run: `OsKeyboardShortcutTest`,
  `OsAccessibilityLabelsTest`, `OsPlayerChromeContrastTest`, `OsDialogToneTest`. No package/version/
  permission/dependency/schema change; capability matrix unchanged.

### OS 6.0 Phase 7 — AURORA 3.0 design foundation (2026-12-24, implementation only)

- Branch `development/os-6.0-media-intelligence-20261223`; commits `74a24b6` (tokens), `89ab61a`
  (wrapper collapse), `4c46314` (shell keys + D-pad), `5ecb569` (iconography), `d02b5e6` (content
  states/spacing). Ledger: `docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md` §10–§22.
- **Status: implementation scope complete — verification pending. No build, lint, test,
  instrumentation, emulator or device run was executed. OS 6.0 is NOT complete.**
- One body per concept: `Os6PageHeader` is the only header (all other header wrappers are deleted and
  `StudioSubHeader` is gone — call `Os6PageHeader(eyebrow = OsIdentity.EYEBROW_STUDIO, …)`);
  `Aurora3Dialog`, `Aurora3Menu`, `Aurora3Sheet` are the only dialog/menu/sheet;
  `designsystem.OsContentFrame` is the only content frame.
- Tokens: `OsSpacing` (2/4/8/12/16/20/24/32/40 dp), `OsRadius`, `OsStroke`, `OsDepth`, `OsSizing`.
  Convert only literals that exactly equal a step — do not round a value to make it fit a token.
- Icons: always `designsystem.OsIconography`. Rule: transport over media is filled, everything else
  outlined; RTL-sensitive glyphs use AutoMirrored. `chevronForward` is not a back affordance.
- Content states: `OsInlineTone`/`OsInlineState` (NEUTRAL/LOADING/ERROR) and page-level
  `AuroraEmptyState`; an empty list, a read in progress and a failure must never look alike.
- Keyboard: `designsystem/OsKeyboardShortcut.kt` is pure. The shell listens in the **bubble** phase so
  a focused text field always wins; the player listens in the preview phase. `/` opens media
  intelligence search only from a clean browsing surface; `Esc` never exits the player.
- D-pad: `feature/player/PlayerDpad.kt` (`PlayerDpadPolicy`) is the only TV/remote policy — player
  only. There is no app-wide focus graph and no `tv-material`/leanback dependency; do not add one
  without explicit authorisation and TV QA.
- Performance: `docs/OS6.0-PERFORMANCE-PROTOCOL.md` defines how to measure. Nothing has been
  measured; never write frame times that did not come from that protocol on a real device.

## Static audit — playback/audio/controls/format pass (2026-12-25)

- Independent six-domain audit, domain 1 only. Base `b716ea5`, HEAD moved forward by one docs
  commit (`8e4c89f`); no build, lint, test, instrumentation, emulator or device run was executed.
- Fixed: `feature/player/PlaybackServiceLifecyclePolicy.kt` — `OsPlaybackService.onTaskRemoved` used
  `isPlaying`, which is false while buffering, so a task swipe during buffering destroyed the media
  service and stopped playback the user asked for. The service now stops only when there is no
  playing intent (`playWhenReady`, non-empty queue, not ENDED).
- Fixed: `feature/player/ScreenBrightnessPolicy.kt` — the vertical brightness gesture started from a
  hard-coded 0.5 when the window had no brightness override, so the first swipe jumped the display.
  It now starts from `Settings.System.SCREEN_BRIGHTNESS` (0..255) and keeps 0.5 only when that
  setting is unreadable. The volume gesture already read the real stream volume.
- Reviewed and intentionally not changed: `MediaSession` has no `setSessionActivity`, so the media
  notification may not open the app (needs device QA); `OsGesturePlayerView.targetPlayer` is frozen
  at construction while `PlayerView.player` is updated (unreachable today because the player screen
  unmounts whenever the controller is released); the ±1 frame buttons are a documented ~33 ms
  approximation; `PlayerScreen` hides the smart-timeline bar in fullscreen although the sheet keeps it.
- Tests authored, not run: `PlaybackServiceLifecyclePolicyTest`, `ScreenBrightnessPolicyTest`.

## Static audit — UI, AURORA, navigation & accessibility pass (2026-12-25, domain 4)

- Independent six-domain audit, domain 4 only. Base/HEAD `e5e35c9`; no build, lint, test,
  instrumentation, emulator or device run was executed. Report:
  `docs/OS6.0-DOMAIN4-UI-AURORA-NAV-A11Y-AUDIT-2026-12-25.md`.
- Fixed: `ui/OsNavigation.kt` — `OsMoreSheet` is a full-window overlay outside the `Scaffold` and
  consumed no inset, so its last row sat under the navigation bar on edge-to-edge devices
  (targetSdk 36). It now uses `navigationBarsPadding()` like `Aurora3Sheet`. Any new full-window
  overlay must consume its own insets; the `Scaffold` only insets its content.
- Fixed: `ui/LibraryScreen.kt` + `ui/aurora2/AuroraLibraryModel.kt` — the library empty-state
  button chose its action by substring-matching the Persian label. Routing now uses
  `AuroraLibraryEmptyAction`. Never route behaviour on display copy.
- Fixed: `ui/SettingsScreen.kt` — the accent picker swatch was an unlabelled 40 dp colour circle
  (no name/role/state); it is now `selectable(role = RadioButton)` with a Persian
  content description inside a `selectableGroup`, and the «پیشرفته» disclosure row reports
  `stateDescription` and toggles from the effective state, not the stored flag.
- Fixed: `ui/MediaIntelligenceScreen.kt` states "reading transcripts" instead of "no transcript"
  while the first read runs; `AuroraHeroCard` progress track follows the light/dark decision of
  its text; `ui/studio/AdvancedEnginesScreen.kt` was the last page without `Os6PageHeader`.
- Still open (risk, device-needed): shell/player keyboard shortcuts are attached to
  non-focusable containers and there is no `FocusRequester` anywhere, so Space/F/Esc/`/` are
  likely unreachable without prior focus; D-pad remains player-only; `StudioScreen` parses every
  transcript on the main thread during composition (needs a load state, not a `LaunchedEffect`
  swap).
- Tests authored, not run: `AuroraLibraryModelTest.empty state names its action with a typed kind
  instead of its label`.

## OS 6.0 validation campaign (2026-12-25)

- Report: `docs/OS6.0-VALIDATION-REPORT-2026-12-25.md`; plan and inventory:
  `docs/OS6.0-VALIDATION-PLAN-2026-12-25.md` plus `docs/validation/os6-test-inventory-2026-12-25.csv`
  (1,706 rows, one per test method, with `VAL-nnnn` ids and executed status).
- **The branch does not compile at HEAD `d75aa3a`.** Two production defects block all of `:app`:
  `library/SeriesModel.kt:122` calls `toIntOrNull()` on a `MatchResult` (should be
  `groupValues[1]`), and `ui/studio/StudioScreen.kt:631` repeats `@Composable` on `VideoSelector`.
  Fix both before trusting any build or test claim on this branch.
- Measured in a throwaway `/tmp` clone carrying that two-line fix: 1,663 JVM tests (1,628 app +
  35 module) pass in debug and release variants; lint 0 errors / 95 warnings; `assembleDebug`,
  `assembleRelease` and `assembleDebugAndroidTest` succeed. Those numbers are **not** HEAD state.
- Test sources fixed (test-only): `OsAccessibilityLabelsTest` used a `String` range instead of
  `CharRange`; `OsPlaybackSessionGateInstrumentedTest` called the non-existent `getTimeline()`
  (Media3 exposes `currentTimeline`); `CueFullTextIndexTest` expected one «قی» match where two cues
  genuinely match; `SharedPreferencesMediaLibraryRepositoryTest` used the backup model's JSON keys
  (`displayName`/`lastPlayedAt`) instead of the history store's (`name`/`position`/`playedAt`);
  `VaultExportIntegrityTest` assumed partial plaintext from a 12 KB payload although the 64 KiB copy
  buffer reads every chunk in one call (now 200 KB).
- No device and no emulator: `adb devices` is empty, `/dev/kvm` is absent, the CPU exposes no
  `vmx`/`svm`, and `emulator -accel-check` returns `accel: 3`. The app was never launched here; all
  UI, playback, vault, app-lock, ASR/ML Kit, sync and TV behaviour is still unverified on hardware.
- `.github/workflows/android-ci.yml` triggers only on `main`, `redesign/**` and `openhands/**`, so
  this `development/**` branch has no check runs — that is why the compile breakage went unnoticed.

### OS 6.0 validation blocker remediation (2026-12-26)

- Branch `development/os-6.0-media-intelligence-20261223`, base `eeafa50`. The two P0 compile
  blockers are fixed, so the numbers below are measured on this branch HEAD itself (not a clone).
- `library/SeriesModel.kt` `folderSeason` parses the captured group
  (`it.groupValues[1].toIntOrNull()`); `ui/studio/StudioScreen.kt` declares `@Composable` once on
  `VideoSelector`. Nothing else in production code changed.
- `SeriesModelFolderTest` gained 3 cases: zero-padded `S02`/`Season 02`/`S.02`/`S۰۲`, zero-padded
  `فصل ۰۲`/`فصل ٠٢`, and near-miss folders (`Season 123`, `S2x`, `Season`, `S02 E05`, `فصل`) that
  must stay unresolved.
- Measured: `:app:compileDebugKotlin` and `:app:compileReleaseKotlin` succeed; JVM unit tests
  1,631 app (debug and release, 220 classes) + 35 module = 1,666 executed per variant, 0 failures,
  0 errors, 0 skipped; `:app:lintDebug` 0 errors / 95 warnings / 15 hints; `assembleDebug`,
  `assembleRelease` (unsigned) and `assembleDebugAndroidTest` succeed. Debug APK SHA-256
  `cbad7546f6bbe981585ceb0e949ac2356082643729da95d5da0a50edbb543ed3` (debug-signed), release
  `0023c6fb248785504cdc2e49d5549783fd667be76a89c5c3e0085e5c8a74c17f`, androidTest
  `8520ec7bff8754e6983415ea3b52680c4b95c29f74e068cba764760dc0df11aa`.
- Executed test count (1,666 per variant) is not the inventory size (1,706 authored cases incl.
  instrumented/device cases that cannot run here).
- Open P2 (not fixed, needs a product decision): folder-derived detection has no season range guard,
  so `Anime/Season 0` and `Anime/S00` resolve to season 0 while the file-name parser rejects
  `S00E05` (`season !in 1..MAX_SEASON`). Verified by execution, not changed.
- Still no device/emulator (`adb devices` empty, no `/dev/kvm`, no `vmx`/`svm`): every UI, playback,
  vault, app-lock, ASR/ML Kit, sync and TV path remains device-unverified.

## OS 6.0 deep audit and remediation (2026-12-26, same branch)

- Ledger: `docs/OS6.0-DEEP-AUDIT-2026-12-26.md` (all six domains, IDs F-1…F-16, root cause, fix,
  test, residual risk, lint triage). Preflight HEAD `80ad336`; no manifest/permission/schema/
  dependency/version/signing/CI change, no PR.
- App lock now fails closed: `AppLockScope.fromStorageFailClosed` is the only parser — absent value is
  `OFF`, an unrecognised value is the most protective scope. `MainActivity` re-applies
  `AppLockPolicy.enforceDeviceSecure` to the loaded value so a corrupted scope on a device without a
  secure lock screen cannot trap the user.
- Vault privacy: `designsystem/OsWindowPrivacy.kt` (`shouldSecure` rule + reference-counted
  `OsSecureWindow`) sets `FLAG_SECURE` only while a secret surface is composed — the vault screen, the
  sync pairing card while a secret is shown, and vault playback in the player (`isVaultMedia`).
  Ordinary playback/casting is untouched; refcounting matters because the vault screen can stay
  composed under the player it launched.
- Main-thread IO removed from composition: `StudioScreen` loads one `StudioData` snapshot through
  `produceState` + `Dispatchers.IO` and shows a loading state; `AiStudioScreen`,
  `SubtitleWorkspaceScreen` (`AttachmentSnapshot`) and `SubtitleStudioScreen` load transcripts and
  attachment revisions off the main thread. Same store calls, same keys.
- Keyboard/remote reachability: the shell and player roots are `focusable()` with a
  `FocusRequester`; without focus a key handler receives nothing, so `/`, `Esc`, `Space`, `F` and the
  D-pad policy were dead. Shell still listens in the bubble phase, player in preview.
- Media session: `OsPlaybackService.setSessionActivity(ACTION_MAIN, singleTop, IMMUTABLE)` so the
  notification/system media controls can reopen the app; a data-less intent is a no-op for
  incoming media.
- `SeriesModel.folderSeason` enforces the 1-based season range, matching the file-name parser.
- Corrupt-payload quarantine redaction matches the full vault grammar (`osvault:` opaque, `//`, `///`).
- Metric: 1,640 app tests per variant (221 classes, +9 new) + 35 module, 0 failures; lint 0 errors /
  95 warnings / 15 hints (baseline unchanged); debug/release/androidTest APKs build.
- Blocked pending approval: sleep-timer actions reachable by any app on the exported
  `OsPlaybackService` (needs a non-exported channel or signature permission), `dataExtractionRules`,
  and MediaSession controller scoping. Device QA still impossible (no adb device, no emulator, no KVM).

## OS 6.0 — AGS native graphics & spatial control center (branch `feature/ags-native-graphics-control-center`)

- Isolated feature branch from `development/os-6.0-media-intelligence-20261223` @ `bad62c2`.
  Do not merge to the development branch, `main`, PR #11, release branches/tags or signing.
- AGS is a first-class phone-first native area (Settings → «گرافیک AGS»), **not** a webview or
  fake system-settings clone. Full-window and inset-aware via an early-return branch in `OsAppShell`.
- `designsystem/OsGraphicsTuning.kt` (`OsGraphicsTuning` + `LocalOsGraphics`) is the only runtime
  effect surface: `OsAmbientBackground` scales its glow by `ambientScale`, `OsGlassPanel` scales
  its opacity by `glassScale`, and `reduceMotion` is OR-ed with `OsAppearance.reducedMotion`
  (AGS can only reduce motion, never force it). `OsTheme(graphics = …)` defaults to identity.
- `graphics/AgsConfig.kt` (enums, `AgsConfiguration`, per-profile `AgsProfiles` defaults),
  `AgsStore.kt` (`AgsState` + `os_ags` prefs; missing/unknown keys fall back to the **profile's**
  default), `AgsTuning.kt` (pure config→effect map), `AgsCapabilities.kt` +
  `AgsCapabilityProbe.kt` (real EGL/GLES/Vulkan/ABI probe off the main thread), `AgsControlCatalog.kt`.
- Applied controls: animation quality, ambient lighting, glass translucency, surface depth,
  edge vignette. AA / scene shadows / lighting / shaders / blur / colour / render quality are
  listed `NOT_APPLIED` with reasons — never dead toggles. Video fit is **not** an AGS control
  (see the isolation section below).
- Profiles: Classic, Aurora, Spatial, Cinematic, Performance, Custom — each independently persisted;
  activating a different profile confirms first and never mutates other profiles. Aurora default =
  identity tuning, so first run looks unchanged.
- Diagnostics: device capabilities are real; the UI frame meter (`rememberUiFrameStats`, Choreographer)
  measures **interface** frames only. Decoder FPS / GPU load / thermals / telemetry are declared not
  collected. No fabricated metrics.
- UI: `ui/ags/AgsScreen.kt` (overview / profiles / diagnostics / compatibility), `AgsFrameMeter.kt`,
  `AgsUiState.kt`. Tests: `app/src/test/.../graphics/*` and `ui/aurora2/AgsSettingsModelTest.kt`.
- No manifest/permission/schema/dependency/version/signing change. Doc:
  `docs/OS6.0-AGS-NATIVE-GRAPHICS-CONTROL-CENTER.md`. Device/emulator QA still pending.

### AGS UI renderer & video isolation (2026-12-29, branch `feature/ags-ui-renderer-video-isolation`)

- Branch from the AGS branch @ `7129748`. Never merge to `development/**`, `main`, PR #11,
  release branches/tags or signing. No manifest/permission/dependency/CI/version change, no
  schema migration.
- AGS is **only** the interface graphics/appearance/profile system. It cannot reach video:
  `AgsConfiguration` = `motion`/`ambient`/`glass`/`depth`/`vignette`, `AgsTuning` returns
  `OsGraphicsTuning` (`ambientScale`/`glassScale`/`depthScale`/`vignetteScale`/`reduceMotion`),
  and `AgsUiState`/`AgsActions` carry no player surface. `AgsIsolationTest` fails the build if an
  AGS source references `PlayerView`, `AspectRatioFrameLayout`, `resizeMode`, `MediaItem`,
  `media3`, or if the config/tuning/UI models grow a non-interface member.
- Video fit is the player's own setting: `feature/player/PlayerVideoFit` (`os_player_settings`,
  key `resize_mode`), edited from Settings and the player overlay. `MainActivity` normalises it
  through `PlayerVideoFit.normalize`; no AGS callback writes a player preference.
- Legacy `ags.<profile>.video_fit` keys from the previous AGS build are ignored on read and never
  rewritten or deleted — do not add a destructive migration for them.
- New real UI knobs: `depth` scales shadow/highlight/sheen in `OsSpatialSurface` and the glass
  lift in `OsGlassPanel`; `vignette` draws edge framing in `OsAmbientBackground`. Both are plain
  Compose drawing, clamped in `OsGraphicsTuning` (`normalizedDepth` 0..1.4,
  `normalizedVignette` 0..0.45). Performance = flat + off glow + no vignette + reduced motion,
  interface only; it never lowers video quality or edits user settings.
- Profile defaults: Classic subtle/matte/raised, Aurora balanced (identity), Spatial
  vivid/glass/deep/soft, Cinematic reduced/strong vignette, Performance flat/off, Custom neutral
  (identity until edited). The five presets have pairwise distinct effect signatures
  (`AgsProfilesTest`), and each profile card renders a preview from the applied numbers.
- Compatibility page lists video fit as `AgsControlStatus.PLAYER_OWNED` and states plainly that
  AGS has no custom GPU engine, Vulkan playback backend or shader pipeline.
- Doc: `docs/OS6.0-AGS-NATIVE-GRAPHICS-CONTROL-CENTER.md` § "2026-12-29 — UI renderer & video
  isolation". Device/emulator QA still pending (no adb device, no KVM here).

### AGS AEP 1.0 validation (branch `feature/ags-aep-1.0-validation`, 2026-12-29)

- Base: `feature/ags-ui-renderer-video-isolation` @ `8017158`. Protocol:
  `docs/AURORA-ENGINEERING-PROTOCOL-1.0.md`; acceptance mapping:
  `docs/AGS-ACCEPTANCE-MATRIX.md`. No manifest/permission/dependency/CI/signing/version change,
  no video-pipeline change.
- Isolation seam hardened: `ui/ags/AgsUiState.kt` `agsActions(current, update)` is the only place
  the Activity builds the AGS action surface, so the wiring is covered by `AgsIsolationTest`'s
  source scan instead of living inline in `MainActivity` (a former test blind spot). Guarded by
  `AgsIsolationTest.the AGS action wiring goes through the scanned factory, not inline in the
  activity` and `AgsActionsFactoryTest`.
- Truthfulness fix: the Settings → «گرافیک AGS» entry copy no longer claims AGS manages video
  fit. Copy lives in `ui/ags/AgsSettingsCopy.kt` and is guarded by `AgsSettingsCopyTest`; it now
  states AGS changes the interface only and does not touch the video image.
- Baseline measured on `8017158`: 238 classes / 1,736 tests, 0 failures; lint 0 errors (95
  warnings, 15 hints); `assembleDebug` + `compileDebugAndroidTestKotlin` pass. Re-measured on the
  remediation branch after the fixes (see the branch commit). No device/emulator (adb empty, no
  `/dev/kvm`): all AGS UI/visual/EGL/frame-meter behaviour remains device-unverified.

## APEX BUG HUNTER 360 audit (branch `audit/apex-bug-hunter-360-20261229`, 2026-12-29)

- Isolated audit branch from `feature/ags-aep-1.0-validation` @ `1a1ba3b`. Never merged. Report:
  `docs/APEX-BUG-HUNTER-360-REPORT.md`; ledger: `docs/APEX-BUG-HUNTER-360-LEDGER.md`.
- `subtitles/SubtitleRevisionRestore.kt` is the only path from Subtitle Studio to the attachment
  store's revision APIs: restoring copies a file and deleting commits the index, so both are
  blocking and must run on `Dispatchers.IO`. Guarded by `SubtitleRevisionRestoreTest`, including a
  source scan that fails if `SubtitleStudioScreen` calls `restoreVersion(`/`deleteVersion(`
  directly.
- Every `OsTheme(...)` call site must pass `graphics = AgsTuning.toGraphicsTuning(agsState.active)`;
  the controller-connection frame in `MainActivity` was the one that did not.
- Still open and recorded, not fixed: `MediaExportScreen` deletes/stats its temp file on the main
  thread; `recordWatch` serialises the watch-event log on the main thread every 10 s during
  playback.
- Measured on this branch: 1,747 app tests per variant (241 classes) + 35 module tests, 0 failures;
  lint 0 errors / 95 warnings / 15 hints; `assembleDebug`, `assembleRelease` (unsigned) and
  `assembleDebugAndroidTest` succeed. Debug APK SHA-256
  `fee326f7803ae82a445431256899e176849571b696d977c2a8755163cce2455a`. Run the verification in
  separate Gradle invocations here: tests + lint + both dex merges in one invocation exceeds the
  3 GB worker heap (`mergeExtDexRelease`/`lintAnalyzeDebug` OOM). No device/emulator, so every
  runtime path remains device-unverified.

### APEX-03 sleep-timer channel (2026-12-29, user-approved security fix)

- Same branch `audit/apex-bug-hunter-360-20261229`; report §9 of
  `docs/APEX-BUG-HUNTER-360-REPORT.md`, ledger row APEX-03 (`FIXED`). Only the manifest entry this
  needs was added; no permission, dependency, schema, version, CI or signing change.
- Rule: **`OsPlaybackService` is exported for MediaSession and must never interpret a private
  command from `onStartCommand`.** Its `onStartCommand` only forwards to
  `MediaSessionService`, and any future private playback command goes through
  `feature/player/SleepTimerCommands` (in-process registry, one `Target` registered by the service
  in `onCreate`/`onDestroy`) — not through an intent action.
- The only cross-process sleep-timer entry point is `feature/player/SleepTimerReceiver`,
  declared `android:exported="false"`; it exists for the `AlarmManager` backup, which now uses
  `PendingIntent.getBroadcast` (was `getService` on the playback service). In-app arm/cancel/pause
  call `SleepTimerCommands` directly, so the exported service no longer receives
  `com.path.player.action.SLEEP_TIMER_*` at all.
- Do not "fix" this by putting `android:permission` on the service: that would block every
  external MediaController (Android Auto/Assistant/system components).
- Guards: `SleepTimerCommandsTest` (6), `SleepTimerActionTest` (3),
  `SleepTimerExportBoundaryTest` (4 — parses the real manifest and scans both sources; re-adding
  the old dispatch makes it fail, verified by mutation). `SleepTimerReceiverInstrumentedTest`
  (androidTest, export flags + receiver wiring) is authored, not run.
- Verified on this branch: `:app:compileDebugKotlin`; `:app:testDebugUnitTest` and
  `:app:testReleaseUnitTest` 244 classes / 1,760 tests, 0 failures; `test` 35 module tests;
  `:app:lintDebug` 0 errors / 95 warnings / 15 hints; `assembleDebug`, `assembleRelease`
  (unsigned), `compileDebugAndroidTestKotlin`, `assembleDebugAndroidTest` all succeed. Debug APK
  SHA-256 `82b6e848d0f5ef0cdaf787ab5944b4bbb0f56220a7c4e0669c5e5f47ae22c847`. No device/emulator:
  the live cross-app probe and the screen-off alarm path remain device-unverified.
