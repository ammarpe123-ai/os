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
| HDR | PARTIAL | `HdrToneMappingPolicy` decides keep-HDR / MediaCodec tone-map (API 31+) / OpenGL tone-map / labelled SDR fallback; the decision drives Media3 Transformer `hdrMode`. Device HDR QA pending. |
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
| Metadata/posters | PARTIAL | `MediaPreviewExtractor`, `LocalMetadata`; thumbnails are local, no online poster service. |
| Smart Resume | IMPLEMENTED | `PlaybackResumePolicy` + series progress. |
| URI permission persistence | IMPLEMENTED | `persistReadPermission`. |

## 3. AI & subtitle intelligence

| Capability | Status | Blocker / evidence |
|---|---|---|
| On-device STT (Vosk) | IMPLEMENTED when runtime loads + model installed | `AsrEngineRegistry`; models are opt-in downloads. |
| Whisper.cpp STT | UNAVAILABLE | Exact blocker: no NDK/CMake in this environment, so `whisper.cpp`/`ggml` cannot be compiled for Android ABIs and no trusted prebuilt is in the repo. Offline ASR ships through Vosk instead. |
| Language detection | PARTIAL | Script/stop-word hint only (`TranscriptInsights`). |
| Audio decode/downmix/resample | IMPLEMENTED | `AudioPcmDecoder`, `VideoAudioExtractor`. |
| Timestamps/confidence | IMPLEMENTED | ASR cue builder. |
| Diarization (speaker identity) | PARTIAL | Real pipeline: `AudioPcmDecoder` → MFCC → speaker embedding → agglomerative clustering; short/low-confidence windows are labelled «نامشخص». Lightweight (not a DNN speaker model); device QA pending. |
| Persian normalization/punctuation/numbers | IMPLEMENTED | `PersianTextNormalizer`. |
| Subtitle editor / SRT/VTT import-export | IMPLEMENTED | Subtitle Studio + `SubtitleDocument`. |
| Timing/readability checks | IMPLEMENTED | `subtitles/SubtitleQuality.kt`: overlap, gap, duration, CPS, line length, duplicate/empty text, readability score. `SubtitleQualityFixer` safely repairs duplicates/overlaps. Unit-tested. |
| Glossary / key terms | IMPLEMENTED | `subtitles/SubtitleGlossary.kt` extracts repeated words and two-word phrases with real cue context; no generated definitions. |
| Speaker turns (pause-based) | PARTIAL | `subtitles/SpeakerTurnSegmentation.kt` alternates positional labels across long pauses; not voice identification. |
| Subtitle merge (bilingual) | IMPLEMENTED | `subtitles/SubtitleMerger.kt` + Subtitle Quality screen; offset shift, identical-row dedupe, time-sorted output. |
| WER/CER evaluation | IMPLEMENTED | `PersianWerEvaluator`. |
| Versioning/attachment | IMPLEMENTED | `SubtitleAttachmentStore`. |
| Translation | IMPLEMENTED | `MlKitTranslationProvider` performs real neural translation for 59 languages incl. Persian; each language pair model is downloaded once with consent, then runs offline. Cue timing is preserved. |

## 4. AI media assistant

| Capability | Status | Evidence |
|---|---|---|
| Q&A grounded in transcript | IMPLEMENTED | `studio/AiProviders.kt` + transcript retrieval (lexical). |
| Summary/chapters | IMPLEMENTED (extractive) | `TranscriptInsights` (cue frequency + gaps). |
| Glossary | IMPLEMENTED | `subtitles/SubtitleGlossary.kt` + Subtitle Quality screen; repeated terms with real context, no generated definitions. |
| Quizzes / flashcards | IMPLEMENTED (deterministic derivation) | `studio/LearningMode.kt`. |
| Semantic transcript search | PARTIAL | `studio/SemanticTranscriptSearch.kt` BM25 + one-edit/prefix tolerance, labelled lexical; embeddings unavailable. |
| Frame/audio understanding | PARTIAL | `FrameSampler` extracts real frames and `OnDeviceVisionQa` runs ML Kit image labelling + Latin OCR, grounding answers only in inspected frames. No generative VLM and no Persian OCR. |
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
| Audio extraction / thumbnails | IMPLEMENTED | `VideoAudioExtractor`, `MediaPreviewExtractor`. |
| Lossless trim / audio export | PARTIAL | `services/MediaTrimExporter.kt` + `ui/studio/MediaExportScreen.kt`; MediaExtractor/MediaMuxer remux, start snaps to keyframe, device QA pending. |
| Format/codec conversion | PARTIAL | `VideoTranscoder` re-encodes with Media3 Transformer (H.264/HEVC/AV1/VP9 where the device encodes), changes resolution and tone-maps HDR; output is validated and written through SAF. Container output is MP4; device QA pending. |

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
| Low-end/flagship test plan | PLANNED | Automated unit/lint/build coverage exists; physical low-end/flagship QA needs devices. |

## 10. OS ecosystem

| Capability | Status | Evidence |
|---|---|---|
| Backup/restore | IMPLEMENTED | `BackupScreen`, `BackupModels`. |
| Migration | IMPLEMENTED | Backup restore path. |
| Android TV / tablet | PARTIAL | Tablet layouts implemented. Leanback feature flag, TV banner and `LEANBACK_LAUNCHER` added; D-pad/focus QA on a TV device pending. |
| Network storage | PARTIAL | SAF folders can point at an installed SMB/WebDAV DocumentsProvider; no built-in network client. |
| Second-device control | PARTIAL | Real LAN protocol: shared-secret pairing + 6-digit code, AES-256-GCM with anti-replay counter, bounded commands applied to the live player, versioned state merge with conflict detection, NSD discovery. Two-device QA pending; no cloud backend. |
| Plugin API | PARTIAL | Versioned manifest, fixed permission allowlist, ECDSA P-256 signature + trusted-key store, persistent install/enable/disable/remove, and a bounded declarative transform sandbox. Arbitrary DEX is intentionally not executed in-process. |
| Settings sync | PARTIAL | Versioned snapshot exchange and last-writer-wins merge with conflict detection over the encrypted LAN channel. No cloud backend, so sync is local-network only. |
| AI Model Center | IMPLEMENTED | `ModelCatalog` / `ModelInstaller`. |


## 11. OS 4.1 advanced engines (2026-12-16)

| Capability | Status | Evidence |
|---|---|---|
| Neural translation (fa + 59 languages) | IMPLEMENTED | `services/MlKitTranslationProvider.kt`, `TranslationLanguages.kt` |
| Vector semantic search (ONNX) | PARTIAL | `studio/embedding/OnnxEmbeddingEngine.kt`, `HybridTranscriptSearch.kt`; model user-installed |
| Speaker diarization (MFCC + clustering) | PARTIAL | `subtitles/diarization/*`; lightweight acoustic path |
| Visual video Q&A (on-device) | PARTIAL | `studio/vision/*`; labels + Latin OCR, no generative VLM |
| Real transcoding | PARTIAL | `services/VideoTranscoder.kt` (Media3 Transformer), `TranscodeCapabilities.kt` |
| HDR tone mapping | PARTIAL | `feature/player/HdrToneMapping.kt` + Transformer `hdrMode` |
| Local-network sync / remote | PARTIAL | `sync/*` (crypto, protocol, transport, NSD, state merge) |
| Secure plugin system | PARTIAL | `plugin/*` (manifest, ECDSA signature, registry, sandbox) |
| Whisper.cpp | UNAVAILABLE | No NDK/CMake; Vosk covers offline ASR |
