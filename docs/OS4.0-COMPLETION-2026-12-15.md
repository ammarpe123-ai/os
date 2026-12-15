# OS 4.0 Completion Slice — 2026-12-15

Continuation of the OS 4.0 foundation. Branch
`openhands/os-4.0-completion-20261215`, based on
`openhands/os-4.0-foundation-20261215` @ `b02dca858131e10387a2f9ed13e48ee9da96629b`.
PR #7 and its branch are untouched. This document is the gap ledger for the approved OS 4.0
scope: what is real, what this slice added, and what remains blocked.

Status legend matches `os4/OsFeatureCatalog.kt`: **IMPLEMENTED**, **PARTIAL**,
**EXPERIMENTAL**, **PLANNED**, **UNAVAILABLE**. The Studio capability matrix renders the
catalog verbatim, so the UI cannot claim more than this table.

## 1. Delivered in this slice

| Feature | Status | Dependency | Evidence | Acceptance test |
|---|---|---|---|---|
| App lock — whole app | PARTIAL | Android keyguard with a secure lock screen | `security/lock/AppLockPolicy.kt`, `AppLockStore.kt`, `DeviceCredentialGate.kt`, `ui/AppLockScreen.kt`, `MainActivity` root gate | `AppLockPolicyTest`, `AppLockStoreTest`; device: cold start and background return show the system prompt |
| App lock — vault only | PARTIAL | Same keyguard; vault page gate | `VaultScreen(vaultLock = …)` | JVM policy tests; device: vault opens only after keyguard success |
| Lock grace window | IMPLEMENTED | — | `AppLockTimeout` (immediate/30s/1m/5m), `AppLockPolicy.shouldLockOnReturn` | `AppLockPolicyTest` grace-window cases |
| Lock settings UI | PARTIAL | Secure device to enable | `SettingsScreen` security section, `DeviceCredentialGate.isDeviceSecure()` | Manual: no secure lock screen shows a warning and opens Android security settings |
| Smart Timeline | IMPLEMENTED | Existing transcript cues | `feature/player/SmartTimeline.kt`, `ui/SmartTimelineBar.kt`, `PlayerScreen`, `MainActivity` | `SmartTimelineTest`; player bar appears only when a transcript exists |
| Chapter transport | IMPLEMENTED | Smart Timeline | `SmartTimelinePanel` (previous/next, chapter chips) | `SmartTimelineTest` next/previous semantics |
| Catalog truth sync | IMPLEMENTED | — | `OsFeatureCatalog` app-lock entry, smart-timeline entry, subtitle-size entry | `OsFeatureCatalogTest` |
| Subtitle-size suggestion | IMPLEMENTED | Screen width only | `OsLayoutMetrics.subtitleScaleForWidth`, Settings subtitle card | `OsLayoutMetricsTest`; manual: tapping «اعمال» changes the live scale |

### App lock design

- OS never stores a PIN, pattern, password or biometric template. `KeyguardManager`
  verifies the device credential in the system process and returns `RESULT_OK`.
- Only two non-secret values are persisted (`os_app_lock`: `scope`, `timeout`).
- `AppLockPolicy` is pure: cold start locks, background return relocks after the selected
  grace window, and enabling the lock on an insecure device is rejected.
- If no secure lock screen exists, the UI says so, blocks the promise, and offers the
  Android security settings. It does not pretend the app is protected.
- The saved `appLocked` flag carries a per-process id (`ProcessSession`): configuration
  changes keep the unlocked session, process death restores locked. The keyguard prompt's
  own ON_STOP/ON_START is skipped by `lockScreenShownAtStop`, so an immediate timeout does
  not relock immediately after a successful unlock.
- The lock gates the UI. Library metadata is not encrypted; the Private Vault remains
  encrypted separately with AES-256-GCM and a Keystore-wrapped key.

### Smart Timeline design

- Chapters come from `TranscriptInsights.chapters` (long cue gaps); silence spans come from
  `TranscriptInsights.silences`. No scene detection, frame analysis or model is implied.
- The bar is seekable, shades silence, marks chapters, shows the resume point, and exposes
  previous/next chapter actions in the playback sheet.
- Without a transcript the timeline is empty and the player keeps its normal seek bar.

## 2. Gap ledger for the full approved scope

| Pillar | Capability | Status | Dependency / blocker | Evidence | Acceptance test |
|---|---|---|---|---|---|
| Playback | Containers MP4/MKV/MOV/WebM | PARTIAL | Media3 extractors + device codecs; AVI not advertised | `Media3`, capability probe | Play a sample of each container on device |
| Playback | Audio/subtitle track selection, delays | IMPLEMENTED | — | `TrackSelectionPanel`, `SubtitleAttachmentStore` | Device track switch + delay |
| Playback | External/internal subtitle flows | IMPLEMENTED | — | Subtitle picker + attachment store | Import SRT/VTT, attach, remove |
| Playback | Seek, aspect, gestures, orientation | IMPLEMENTED | — | `PlaybackEnginePolicy`, `PlayerScreen`, `OsGesturePlayerView` | Device gesture/aspect matrix |
| Playback | Frame step | PARTIAL | Frame duration derived from frame rate | `PlaybackEnginePolicy` | Device frame-step check |
| Playback | PiP, background audio, lock controls | IMPLEMENTED | Device QA pending | Manifest, `PipController`, MediaSessionService | Device PiP and background audio |
| Playback | Resume/recovery/errors | IMPLEMENTED | — | `PlaybackResumePolicy`, `PlaybackRecoveryPolicy` | Kill/restart and retry a failing stream |
| Playback | HDR only when supported | PARTIAL | Per-device `MediaCodecList` | `AndroidMediaCapabilityProbe` | Report on HDR and SDR devices |
| Playback | **Smart Timeline** | IMPLEMENTED | Transcript | This slice | `SmartTimelineTest` + device seek |
| Library | Incremental scan, SAF/USB, permissions | IMPLEMENTED | — | `MediaStoreVideoScanner`, `MediaFolderScanner`, `MediaStorageLifecycleReceiver` | Unplug/replug USB and rescan |
| Library | Categories/collections/favorites/watchlist/history | IMPLEMENTED | — | Library + Studio collections | Manual flows |
| Library | Duplicates, search/sort/filter, batch, hidden | IMPLEMENTED | — | `DuplicateDetector`, `LibraryBrowseModel` | JVM model tests + UI |
| Library | Playlists, posters, metadata | PARTIAL | No online poster service | `LocalPlaylist`, `MediaPreviewExtractor` | Poster extraction on device |
| Library | Safe migrations | IMPLEMENTED | — | Additive preference keys | Upgrade from OS 3.1 install |
| Subtitles | On-device ASR (Vosk) | IMPLEMENTED when runtime+model installed | Model is an opt-in download | `AsrEngine`, `ModelInstaller` | Install model, transcribe a clip |
| Subtitles | Whisper.cpp | EXPERIMENTAL | No native ggml/whisper.cpp or GGML model | `AsrEngine` | Blocked: NDK build + model |
| Subtitles | Language selection, Persian normalization | IMPLEMENTED | — | `AsrLanguagePolicy`, `PersianTextNormalizer` | WER/CER tests |
| Subtitles | Editing, SRT/VTT import/export, sync/merge/split | IMPLEMENTED | — | `SubtitleStudioScreen`, `SubtitleDocument` | Round-trip tests |
| Subtitles | Timing checks, versioning | PARTIAL | Timing checks exist; readability heuristic is documented, not a model | `SubtitleAttachmentStore`, Studio checks | Revision restore/delete; readability review on device |
| Subtitles | Real translation | UNAVAILABLE | No translation engine in the build | `OsTranslationProvider` status | Blocked until a real provider is configured |
| Assistant | Transcript Q&A, summary, chapters, metadata notes, quizzes | IMPLEMENTED | Existing transcript only | `AiProviders`, `TranscriptInsights`, `LearningMode`, `LocalMetadata.notes` | Grounded answers on a transcript |
| Assistant | Glossary | PLANNED | No term extraction/builder | — | Not shipped; must not be claimed |
| Assistant | Semantic/lexical search | PARTIAL | TF-IDF, no embedding model | `SemanticTranscriptSearch` | Labelled "lexical" in UI |
| Assistant | Frame/audio understanding | UNAVAILABLE | No multimodal model | — | Blocked |
| UX | Responsive phone/tablet, RTL/bidi, accessibility, themes | IMPLEMENTED | — | `OsLayoutMetrics`, `OsBidiText`, `OsAppearance` | Tablet + RTL manual QA |
| UX | Experience levels, onboarding, navigation | IMPLEMENTED | — | `OsExperiencePolicy`, `OnboardingModel` | Manual flows |
| Studio | Subtitle Studio, inspector, audio tools, thumbnails | IMPLEMENTED | — | `SubtitleStudioScreen`, `MediaFileAnalyzer`, `VideoAudioExtractor` | Device extraction/thumbnail |
| Studio | Trim/conversion | PARTIAL / UNAVAILABLE | Bounded trim exists; no transcoder | `Trim` path | Conversion blocked without a transcoder |
| Adaptive | Movie/Series/Learning/Custom profiles | IMPLEMENTED | — | `PlaybackProfile` | Profile switch persists |
| Adaptive | Sleep timer, continue watching | IMPLEMENTED | — | `SleepTimer`, history | Timer countdown on device |
| Adaptive | Subtitle-size suggestions | IMPLEMENTED | Screen width only, user applies it | `OsLayoutMetrics.subtitleScaleForWidth` | `OsLayoutMetricsTest` |
| Security | Vault crypto/Keystore/DataSource | IMPLEMENTED | Device playback QA pending | `security/vault/*` | Crypto tamper/truncation tests |
| Security | **App lock** | PARTIAL | Device with secure lock screen | This slice | `AppLockPolicyTest` + device prompt |
| Security | No plaintext temp, no consentless upload | IMPLEMENTED | — | Vault DataSource, local-first design | Code review + device inspection |
| Performance | API 26–36, lifecycle, cancellation, memory | IMPLEMENTED | Large-library device QA pending | `OsTaskDispatcher`, bounded caches | Device stress run |
| Performance | ANR/crash/DB migration/battery | PARTIAL | Needs device profiling | Additive prefs, no DB | Device profiling |
| Ecosystem | Backup/restore, migration | IMPLEMENTED | — | `BackupScreen`, `BackupModels` | Restore a backup |
| Ecosystem | Android TV / network storage | PLANNED | No TV device/network backend | — | Blocked |
| Ecosystem | Plugin/engine interfaces, model center | PARTIAL | Model center shipped; plugin runtime not | `ModelCatalog`, `ModelInstaller` | Install/uninstall model |

## 3. Verification in this environment

- JVM: `:app:testDebugUnitTest` (all app tests, including the new lock and timeline tests).
- Build: `:app:assembleDebug`, `:app:assembleRelease`, `:app:assembleDebugAndroidTest`
  (compilation of instrumentation tests).
- Static: `:app:lintDebug`.
- No emulator or `/dev/kvm`, so the system keyguard prompt, vault playback, PiP, gestures and
  TV behaviour are **not** runtime-verified. They are flagged, not claimed.

## 4. Residual risks

- App lock protects the UI. It does not encrypt library metadata, and it cannot recover a
  vault key after Keystore loss. This is stated in the settings copy.
- `KeyguardManager` prompts are unavailable on devices without a secure lock screen; the UI
  refuses to enable the lock there.
- Smart Timeline quality depends on transcript timing; a bad transcript yields poor chapters.
  The bar is absent rather than invented when no transcript exists.
- AVI is not advertised. Media3 extractor coverage still depends on the device codec set.
