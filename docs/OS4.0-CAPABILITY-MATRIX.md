# OS 4.0 Capability Matrix

Status legend: **IMPLEMENTED** (wired, tested), **PARTIAL** (real but bounded),
**EXPERIMENTAL** (code path exists but not runnable/validated), **PLANNED** (designed, not
built), **UNAVAILABLE** (cannot run without a missing dependency; blocker stated).

This matrix is the single source of truth mirrored by `os4/OsFeatureCatalog.kt`. The Studio
"قابلیت‌های OS 4.0" screen renders the same data, so the UI can never claim more than the
code does.

## 1. Professional playback engine

| Capability | Status | Evidence / dependency |
|---|---|---|
| Container breadth (MP4/MKV/MOV/WebM) | PARTIAL | Media3 extractors + device codecs. AVI is not advertised; the report is probed, not promised. |
| Codec H.264/H.265/HEVC/AV1 | PARTIAL | `AndroidMediaCapabilityProbe` reads `MediaCodecList`; AV1 only when the device lists it. |
| Decoder selection (hardware→software fallback) | IMPLEMENTED | `PlaybackEnginePolicy.decoderPreference` + `DefaultRenderersFactory.setEnableDecoderFallback(true)`. |
| Speed 0.25×–4.0× | IMPLEMENTED | `PlaybackEnginePolicy.clampSpeed`; `MainActivity` persists clamped value. |
| Precise seek / frame step | PARTIAL | Frame step duration derived from frame rate; UI step exists, device QA pending. |
| Brightness/volume gestures | IMPLEMENTED (OS 3.0) | `SeekGesturePolicy` / `OsGesturePlayerView`. |
| Resize / aspect modes | IMPLEMENTED | `AspectRatioFrameLayout` modes in player + settings. |
| Portrait/landscape + PiP + background audio | IMPLEMENTED (device QA pending) | Manifest + `PipController` + MediaSessionService. |
| Screen lock | IMPLEMENTED | Player lock control. |
| Multi audio + internal/external subtitles + delay | IMPLEMENTED | `TrackSelectionPanel`, `SubtitleAttachmentStore`. |
| HDR | PARTIAL | Reported from codec capabilities; no tone-mapping UI. |
| Large-file resume + clear errors | IMPLEMENTED | `PlaybackResumePolicy`, `PlaybackErrorClassifier`, recovery history. |
| Smart Timeline (chapters/silence/resume) | IMPLEMENTED | `feature/player/SmartTimeline.kt` derives chapters from transcript pauses and silence spans from cue gaps; seekable bar in the player. Empty without a transcript. |

## 2. Smart media library

| Capability | Status | Evidence |
|---|---|---|
| MediaStore + SAF + folder scanning | IMPLEMENTED | `MediaStoreVideoScanner`, `MediaFolderScanner`. |
| Incremental scans | IMPLEMENTED | `MediaStoreSyncPolicy`. |
| Categories/collections/favorites/watchlist/history | IMPLEMENTED | Studio collections, favorites, history coordinator. |
| Duplicate detection | IMPLEMENTED | `DuplicateDetector` + library filter. |
| Sorting/filtering/search | IMPLEMENTED | `LibraryBrowseModel`, `LibrarySearchNormalizer`. |
| Batch actions | IMPLEMENTED | `LibraryScreen` multi-select. |
| Hidden / invalid / incomplete detection | IMPLEMENTED | `MediaFileAvailability`, hidden folders. |
| Playlists | IMPLEMENTED | `LocalPlaylist`, `PlaylistQueuePolicy`. |
| Metadata/posters | PARTIAL | `MediaPreviewExtractor`, `LocalMetadata`; no online poster service. |
| Smart Resume | IMPLEMENTED | `PlaybackResumePolicy` + series progress. |
| URI permission persistence | IMPLEMENTED | `persistReadPermission`. |

## 3. AI & subtitle intelligence

| Capability | Status | Blocker / evidence |
|---|---|---|
| On-device STT (Vosk) | IMPLEMENTED when runtime loads + model installed | `AsrEngineRegistry`; models are opt-in downloads. |
| Whisper.cpp STT | EXPERIMENTAL / UNAVAILABLE | No NDK build target, no GGML model, no device. |
| Language detection | PARTIAL | Script/stop-word hint only (`TranscriptInsights`). |
| Audio decode/downmix/resample | IMPLEMENTED | `AudioPcmDecoder`, `VideoAudioExtractor`. |
| Timestamps/confidence | IMPLEMENTED | ASR cue builder. |
| Diarization | UNAVAILABLE | No diarization model; not claimed. |
| Persian normalization/punctuation/numbers | IMPLEMENTED | `PersianTextNormalizer`. |
| Subtitle editor / SRT/VTT import-export | IMPLEMENTED | Subtitle Studio + `SubtitleDocument`. |
| Timing/readability checks | PARTIAL | Timing checks exist; readability heuristic documented. |
| WER/CER evaluation | IMPLEMENTED | `PersianWerEvaluator`. |
| Versioning/attachment | IMPLEMENTED | `SubtitleAttachmentStore`. |
| Translation | UNAVAILABLE unless a real provider is configured | `OsTranslationProvider`; never claimed offline. |

## 4. AI media assistant

| Capability | Status | Evidence |
|---|---|---|
| Q&A grounded in transcript | IMPLEMENTED | `studio/AiProviders.kt` + transcript retrieval (lexical). |
| Summary/chapters | IMPLEMENTED (extractive) | `TranscriptInsights` (cue frequency + gaps). |
| Glossary | PLANNED | No glossary/term builder exists; not claimed in the UI. |
| Quizzes / flashcards | IMPLEMENTED (deterministic derivation) | `studio/LearningMode.kt`. |
| Semantic transcript search | PARTIAL | `studio/SemanticTranscriptSearch.kt` TF-IDF; embeddings unavailable. |
| Frame/audio understanding | UNAVAILABLE | No multimodal model; never claimed. |
| Offline/online status | IMPLEMENTED | Provider status surfaced truthfully. |

## 5. Premium UX

| Capability | Status | Evidence |
|---|---|---|
| Simple/Advanced/Professional modes | IMPLEMENTED | `OsExperienceMode` + nav/settings gating. |
| Light/dark/auto + accents + density | IMPLEMENTED | `OsAppearance` / `OsTheme`; AURORA semantic roles, contrast unit tests. |
| Responsive phone/tablet | IMPLEMENTED | `OsLayoutMetrics`, rail vs bottom bar, `OsContentFrame` 1240 dp cap. |
| Persian-first UI (default `fa-IR`) + RTL + bidi technical values | IMPLEMENTED | `MainActivity.attachBaseContext`, `locales_config.xml`, `OsTheme(forceRtl = true)`, `OsBidiText`, `OsNumbers`. |
| Accessibility / touch targets | IMPLEMENTED | `MIN_TOUCH_TARGET_DP`, content descriptions. |
| Onboarding | IMPLEMENTED | `OnboardingModel`. |

## 6. Media Studio

| Capability | Status | Evidence |
|---|---|---|
| Subtitle Studio | IMPLEMENTED | `SubtitleStudioScreen`. |
| Audio Studio | IMPLEMENTED | `AudioStudio`, equalizer. |
| Video/metadata/track inspector | IMPLEMENTED | `MediaFileAnalyzer`, `MetadataScreen`, `DeviceCodecInventory`. |
| Audio extraction / thumbnails / trim | IMPLEMENTED (trim bounded) | `VideoAudioExtractor`, `MediaPreviewExtractor`. |
| Format conversion | UNAVAILABLE | No transcoder library; not claimed. |

## 7. Adaptive experience

| Capability | Status | Evidence |
|---|---|---|
| Movie/Series/Learning/Custom profiles | IMPLEMENTED | `PlaybackProfile`. |
| Sleep timer | IMPLEMENTED | `SleepTimer`. |
| Subtitle-size suggestions | IMPLEMENTED | `OsLayoutMetrics.subtitleScaleForWidth` + Settings "اعمال" button; heuristic from screen width only, never auto-applied. |
| Transparent opt-out | IMPLEMENTED | Every adaptive toggle is user-controlled. |

## 8. Security & privacy

| Capability | Status | Evidence |
|---|---|---|
| Private Media Vault (real AES-256-GCM) | IMPLEMENTED (device playback QA pending) | `security/vault/*` + tests. |
| Keystore key management | IMPLEMENTED | `AndroidKeystoreVaultKeyProvider`. |
| App lock (whole app or vault) | PARTIAL | `security/lock/*` + `ui/AppLockScreen.kt` delegate verification to `KeyguardManager`; no secret is stored. Real prompt needs a device with a secure lock screen. |
| Data clearing | IMPLEMENTED | Studio health/storage screens. |
| No media upload without consent | IMPLEMENTED | Local-first; vault is local-only. |

## 9. Performance & compatibility

| Capability | Status | Evidence |
|---|---|---|
| API 26–36 | IMPLEMENTED | `minSdk 26`, `compileSdk 36`, version guards. |
| Coroutine lifecycle protection | IMPLEMENTED | `OsTaskDispatcher`, cancellations. |
| Safe migrations | IMPLEMENTED | Additive preferences only. |
| Low-end/flagship test plan | PLANNED | Documented, needs devices. |

## 10. OS ecosystem

| Capability | Status | Evidence |
|---|---|---|
| Backup/restore | IMPLEMENTED | `BackupScreen`, `BackupModels`. |
| Migration | IMPLEMENTED | Backup restore path. |
| Android TV / tablet | PARTIAL | Tablet layouts implemented; TV focus UI planned. |
| Network storage | PLANNED | — |
| Second-device control | PLANNED | — |
| Plugin API | PLANNED | — |
| AI Model Center | IMPLEMENTED | `ModelCatalog` / `ModelInstaller`. |
