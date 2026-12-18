# OS Player for Android

**OS** is a native Android video-player project named in honor of the user's friend. The GitHub repository keeps its original technical slug, `lingoplay-android`, for continuity.

## OS 4.1 — release status

- **App version `4.1.0` (code `9`)**, package `com.path.player`, `minSdk 26`, ABIs `arm64-v8a` + `armeabi-v7a`.
- Installable **debug-signed** APK plus an **unsigned** release APK (no release key is stored in the repository).
- Persian-facing status: [docs/OS4.1-RELEASE-STATUS-FA.md](docs/OS4.1-RELEASE-STATUS-FA.md).
- Machine-verifiable capability matrix: `app/src/test/resources/os4-capability-matrix.json`, checked against `os4/OsFeatureCatalog.kt` by `CapabilityMatrixSnapshotTest`.
- Advanced-engine details and honest limits: [docs/OS4.1-ADVANCED-ENGINES-2026-12-16.md](docs/OS4.1-ADVANCED-ENGINES-2026-12-16.md).

## Product direction
- Premium cinematic dark interface with a restrained violet accent.
- Offline-first playback of user-selected local video files.
- Direct HTTP(S) playback for authorized media URLs.
- Android share/open integration for video files and direct video links from other apps.
- Local external subtitle loading, with subtitle discovery and translation planned.
- The player core remains usable without an internet connection for local files.

## Implemented foundation
- Kotlin + Jetpack Compose
- AndroidX Media3 ExoPlayer 1.11.1
- Android Storage Access Framework for local video and subtitle selection
- Android ACTION_VIEW / ACTION_SEND handling for shared video files and direct links
- Direct HTTP(S) media URL input (not arbitrary website-page extraction)
- External subtitle attachment for SRT, WebVTT, ASS/SSA and TTML extensions
- Media3 PlayerView controls and player release on composable disposal
- Touch gestures: left/right double-tap seeking, left-side vertical brightness control and right-side vertical media-volume control; original window brightness is restored when the player view detaches
- Fullscreen touch lock and Fit/Fill/Zoom resize modes
- Embedded audio/subtitle track selection with per-media remembered preferences, automatic-selection reset, and persisted subtitle-off choice
- Persistent subtitle appearance controls: text size, white/yellow/cyan color, background opacity and vertical placement, applied consistently in embedded and fullscreen playback
- Expandable technical-information panel for reported video/audio codec, resolution, frame rate, bitrate, sample rate, channel count and language (unavailable values are omitted)
- Redesigned OS Player home screen and branding
- Native Compose navigation for Home, Library, Folders, Playlists, History and Settings
- Favorites and local playlists with rename, add/remove, reorder, persisted state and playlist queue playback capped at 100 items
- Persistent recent-media history (up to 200 entries) with provider-resolved display names, five-second playback checkpoints, save-on-switch/disposal, completed-video restart behavior and resume prompts
- Fullscreen-only orientation preference (system, portrait, landscape) that leaves ordinary app screens unaffected
- Per-media and per-subtitle playback-delay persistence, bounded Unicode subtitle reading and validated external subtitle imports
- MediaStore volume-baseline reconciliation that advances after storage-topology changes and records successful legacy-platform scans
- SAF-based local video library: user-selected folder and subfolder scan, persisted folder permission, bounded scan depth/count, filename search, file-size display, manual rescan and folder removal; no broad storage permission
- Local media preview cards: bounded concurrent thumbnail extraction with a small memory cache, actual duration/resolution metadata via Android MediaMetadataRetriever, graceful fallback when a provider/codec cannot generate a preview
- Filename-based movie/series classification: recognizes common SxxEyy, 1x02 and Season/Episode patterns, extracts display title and year, adds library category filters and name/recent sorting; detection is heuristic and does not claim online metadata accuracy
- Series library grouping by normalized title and season, with expandable season sections and episodes sorted numerically (duplicate episode files are retained rather than silently discarded)
- History-aware next-episode suggestions: uses the most recently played episode per series and offers the next available episode in the same or following season; suggestions are based on playback history recency, not an assumed completion state
- Local SRT/WebVTT parsing, timestamp offset transformation and SRT export core
- Unit tests for subtitle parsing, dialogue preservation, timing offsets and export
- Android online subtitle search/download client and Persian Compose UI, with configurable gateway URL
- Network hardening: bounded JSON/download responses, redirects disabled, download content-type checks and SRT timestamp validation
- Downloaded subtitles saved through Android Storage Access Framework and attached to the active video
- Provider interfaces defined for translation and speech recognition
- Lossless translation orchestration core: bounded cue/character batches, language-tag validation, strict cue-count checks, and preservation of both cue start/end timestamps
- Format-aware translation pipeline: parses SRT/WebVTT, translates dialogue text, preserves cue timing/identifiers/settings and WebVTT NOTE/STYLE/REGION blocks, then exports the original format
- Secure Android translation client and Persian Compose UI; calls only the OS backend and never embeds translation provider credentials
- Timestamped speech-to-subtitle workflow for selected audio files, with optional language hint and SRT export
- Secure Android multipart transcription client and server-side OpenAI-compatible `verbose_json` adapter; provider credentials remain server-only
- Server-side LibreTranslate-compatible translation adapter with HTTPS-only configured endpoint, bounded batches, limited upstream concurrency and timing-preserving responses
- Translated SRT/VTT export through Android Storage Access Framework
- GitHub Actions debug APK build workflow

## OS 4.0 — AURORA UI and Persian-first experience

- **AURORA Refined Spatial Design** replaces the previous visual layer across the whole app:
  matte layered surfaces, restrained ambient light, soft multi-layer shadows, hairline edge
  highlights and a single accent sweep. There is no neon, decorative animation loop, heavy
  blur or realtime 3D.
- **Semantic tokens for dark and light themes** cover background, surface, elevated surface,
  text, subtle text, border, accent, success, warning, error, overlay, focus and disabled
  roles. Light mode is a separately tuned pearl theme, not an inversion of the dark palette.
  Contrast is unit-tested at WCAG 4.5:1 for text and status colors.
- **Persian is the default internal language.** `fa-IR` is pinned in `MainActivity`, declared
  first in `res/xml/locales_config.xml`, and RTL is forced at the Compose root. Human counts,
  percentages, steps and file sizes use Persian digits; clocks, codecs, bitrates and URLs stay
  in Latin digits inside bidi-isolated runs.
- **Shared component system**: spatial surfaces, glass panels, primary/secondary buttons,
  icon actions, toolbars, inputs, switch/selectable rows, badges, dialogs, bottom sheets,
  section headers, empty/loading/error/success states, media cards and settings rows.
- **Every existing OS 4.0 screen** was migrated, including Home, Library, Folders, Playlists,
  History, Settings, Player overlays and sheets, Smart Timeline, Studio hub and all Studio
  sub-screens, Subtitle Studio, AI Model Center, Learning Mode, transcript search, Processing
  Queue, Analytics, Backup, Collections, Storage, Health, Metadata, Private Vault, app lock,
  capability matrix and onboarding.
- **Responsive layout**: bottom navigation on phones, rail on expanded windows, content
  centred and capped at 1240 dp, 48 dp touch targets and visible focus rings.
- Read the full specification in
  [docs/OS4.0-AURORA-DESIGN-SYSTEM.md](docs/OS4.0-AURORA-DESIGN-SYSTEM.md), the per-screen
  matrix in [docs/OS4.0-AURORA-SCREEN-AUDIT.md](docs/OS4.0-AURORA-SCREEN-AUDIT.md), and the
  verification report in
  [docs/OS4.0-AURORA-VERIFICATION.md](docs/OS4.0-AURORA-VERIFICATION.md).

## OS 3.0 — Effortless Experience

- **App version `3.1.0` (code `6`).** Package `com.path.player`, `minSdk 26`, backup schema and existing storage layout are unchanged.
- **Sleep timer** with 5–60 minute presets and “until end of video”, armed from the player menu, compact player or fullscreen sheet. The countdown uses the monotonic clock and stops playback when it expires.
- **Persisted player behaviour** in `os_player_behavior`: control scale, gesture mode (all / seek-only / volume-brightness-only / none), one-hand layout, auto-hide controls, keep-screen-on and a default sleep timer. Gesture toggles are applied to the real `OsGesturePlayerView`, never shown as decorative switches.
- **Playback profiles** for movie, series, learning and custom viewing. Profiles apply a real default speed and ± seek step; custom keeps the viewer's current settings.
- **Smart resume** restarts a video that was saved within 15 seconds (or 5%) of its end instead of dropping the viewer on the credits.
- **First-run guidance** on Home with reopen support from Settings, including a plain-language gesture and subtitle explainer.
- **Simplified navigation**: Home, Library and Studio remain primary; Folders, Playlists and Settings live in the overflow menu.
- **Conservative duplicate finder** in Library. A pair is reported only when the normalized name and exact byte size match. Nothing is deleted automatically; the filter shows reclaimable size and the top groups offer playback.
- **Subtitle version history** for attached subtitle files. Replacing an attachment keeps the outgoing revision; Subtitle Studio can restore or delete revisions without losing the current file.
- **Offline transcript insights** in AI Model Center and Subtitle Studio: chapters, silence spans, extractive summary and a script/stop-word language hint. The UI states that the summary is extractive and that no translation engine is implied.
- Existing OS 2.2 playback, library, subtitle and AI Model Center features are preserved.

## OS 2.2 — premium UX and AI Model Center

- **App version `2.2.0` (code `4`).** Package `com.path.player`, `minSdk 26`, backup schema and storage layout are unchanged.
- Shared design tokens (`designsystem/OsTokens.kt`) and adaptive layout metrics; wide screens use a centred max-width content frame instead of stretching like a web page.
- **Compact Home dashboard**: continue watching, quick actions, active processing and recent media. Smart collections and stat tiles moved out of Home to keep it short.
- **Video-first Player**: transient Media3 controller with a mirrored compact Compose overlay, ±10 s, speed, tracks and subtitle quick actions. Speed/tracks/subtitle/audio/technical panels open in bottom sheets instead of a permanent card stack.
- **Focused Studio hub**: Subtitle Studio, AI Model Center, Transcript Editor and Processing Queue are visible without scrolling. No Translation Studio is shown because no real local translation engine exists.
- **AI Model Center**: official Persian and English Vosk small models can be downloaded, resumed, validated and installed in-app (opt-in, HTTPS, app-private storage, no API keys). See [docs/OS2.2-PREMIUM-UX-AI-MODEL-CENTER.md](docs/OS2.2-PREMIUM-UX-AI-MODEL-CENTER.md).
- **Automatic subtitles in one path**: Studio → Subtitle Studio → choose language → download/install if needed → transcription starts for the same video. Vosk is speech-to-text only; the UI never claims translation.

## Build
Requirements: JDK 17, Android SDK platform 36, build-tools 36.0.0, Gradle 8.13.

```bash
./gradlew :app:assembleDebug
```

GitHub Actions builds a debug APK on pushes to `main`, pull requests to `main`, and manual workflow dispatch. The workflow artifact is named `os-player-4.1.0-apks` and includes `apk-metadata.txt` (package, version, minSdk, ABIs, SHA-256).

## Current limitations
- The app builds locally with JDK 17, Android SDK 36 and Gradle 8.13, and its JVM tests pass. Physical-device playback, codec coverage and OEM-specific behavior still need confirmation; a successful build is not a substitute for device testing.
- Direct stream support depends on a supported media resource (for example progressive MP4, HLS or DASH), server MIME/headers, codecs and device support. A normal webpage URL is not a media stream URL.
- Online sources requiring custom authentication headers, cookies, DRM licenses or website extraction are not implemented.
- In-player external SRT/VTT timing adjustment is implemented and CI-tested. The Android UI searches through the server-side OpenSubtitles gateway, lists normalized results, downloads SRT files, and saves them through the Storage Access Framework. The gateway is not deployed yet, so online search requires a deployed HTTPS gateway URL entered in the app. Translation and speech-to-subtitle UI/backend integrations are implemented but require a deployed HTTPS OS gateway and configured provider endpoints/credentials before end-to-end use. Speech recognition accepts audio files up to 20 MB and can also accept a video URI. AAC audio tracks are remuxed losslessly to temporary M4A; other audio codecs are decoded with Android MediaCodec and encoded to AAC-LC when the device has a compatible decoder. The conversion is bounded to 20 MB output, supports mono/stereo PCM output and removes temporary files after processing. Device-level codec coverage and long-file behavior still require validation.
- Subtitle extension and actual file contents must match; malformed tracks may fail to load.
- The local library scans only the folder tree explicitly selected by the user. Android document providers may restrict protected/system folders; very large libraries are capped at 1,000 indexed videos and depth 8.
- Local video thumbnails and metadata are extracted on demand for the displayed library entries. Unsupported codecs, remote document providers or protected media may not yield a preview; the video remains playable if the player itself supports it.
- This is a development build, not a signed production release.

## Roadmap
1. Playback core and device compatibility.
2. Direct online playback and local external subtitle loading.
3. Extend the local media library with online metadata matching, persistent thumbnail indexing and stronger large-library indexing; improve subtitle track management and in-player timing controls.
4. Deploy the OpenSubtitles gateway with a server-side API key and configure the HTTPS URL in the app.
5. Deploy and configure the translation provider gateway, then verify real translations on device.
6. Validate the multi-codec MediaCodec decode/AAC-LC encode path on real devices, expand channel-layout handling and long-file segmentation, then improve subtitle segmentation.
7. Accessibility, performance, security, QA, release signing and distribution.

## Security and content access
The app must only play media the user is authorized to access. It does not bypass DRM, paywalls, access controls or provider restrictions. Do not put provider API keys or secrets in the Android package; private translation services require a controlled backend.

### Subtitle timing controls

- External SRT and WebVTT files can be shifted by up to ±10 seconds in 250 ms increments. Positive values delay captions; negative values advance them.
- Applying an offset creates a temporary adjusted copy in the app cache and resumes playback at the current position. SRT stays SRT; WebVTT stays WebVTT, including cue identifiers, cue settings, and STYLE/REGION/NOTE blocks. The original selected subtitle file is retained.
- Embedded subtitles and ASS/SSA/TTML external files are not offset by this control yet. External subtitle files larger than 10 MB are rejected to limit memory use.

## Subtitle search gateway

The `backend/` directory contains a Node.js gateway for the official OpenSubtitles REST API. It keeps the provider API key on the server, validates search filters and download IDs, checks provider download URLs and redirects, caps downloaded files at 10 MB, and includes HTTP/provider tests. The Android app now includes the search/download UI and stores selected SRT files with the Storage Access Framework. The gateway still needs a real OpenSubtitles consumer API key and a protected HTTPS deployment before end-to-end online search works. Enter the deployed base URL in the app's subtitle-search panel; never put the provider API key in the app. See [backend/README.md](backend/README.md).


## Playback resilience and diagnostics

- ExoPlayer is configured with Media3 decoder fallback enabled. If initialization of a preferred decoder fails, Media3 may try a lower-priority decoder available on the device; this does not add missing codecs or guarantee playback of every format.
- Playback failures are mapped to Persian, actionable guidance for common network, HTTP, file-permission, container parsing, decoder, audio-output, live-window, and timeout errors.
- The UI displays the Media3 numeric error code for support diagnostics without exposing raw exception messages.
- Unit tests cover representative network, missing-file, unsupported-decoder, and unknown-error cases.
- CI validates JVM tests and APK compilation. Actual codec compatibility and fallback behavior still require testing on physical Android devices with different hardware decoders.


## Device decoder inventory

- The Android app now inspects the device's installed decoder components using `MediaCodecList.ALL_CODECS`, excluding encoders and retaining audio/video MIME types.
- On Android 10 and newer, entries are classified using the platform's hardware-accelerated and software-only flags; older versions are marked unknown rather than guessed.
- The diagnostics panel reports audio/video decoder counts, hardware/software/unknown counts, and a compact list of decoder names and MIME types. It can be refreshed from the UI.
- Inventory results describe platform-reported codec components only. They do not prove that every profile, resolution, bit depth, frame rate, or media container is playable. Real-device sample playback remains necessary.


## Local media preflight analysis

- Before starting a locally selected `content://` or `file://` media item, OS inspects its container tracks on `Dispatchers.IO` using Android `MediaExtractor`.
- Per-track diagnostics include MIME type, dimensions, frame rate, bitrate, sample rate, channel count, language, profile/level when exposed by the extractor, and the decoder name returned by `MediaCodecList.findDecoderForFormat`.
- The preflight panel summarizes audio/video tracks and flags tracks for which no matching regular decoder was found. A new selection supersedes an older pending analysis so stale work cannot start the wrong video.
- If preflight fails, playback proceeds and the UI explains that the analysis was unavailable. Direct network streams skip local preflight and rely on playback-time track diagnostics.
- Decoder lookup is a capability hint, not a playback guarantee. Protected content, device-specific quirks, profiles/levels, resolution, permissions, and runtime resource constraints may still prevent playback. No real-device validation is implied by CI.


### Playback readiness and resource-risk advice

- Local preflight results are passed to `PlaybackReadinessAdvisor`, which classifies the inspected media as ready for a playback attempt, caution, or missing a matching decoder.
- The advisor flags high-resolution (above 4K), high-frame-rate (above 60 fps), very high-bitrate (above 80 Mbps), high-channel-count (above 6 channels), and high-sample-rate (above 96 kHz) tracks with targeted alternatives.
- These are conservative heuristics, not measured device benchmarks or guaranteed device limits. A warning does not mean playback will fail, and a ready result does not guarantee playback. OS never silently reduces quality or changes tracks based on this assessment.
- Unit tests cover unsupported decoder, demanding video, ordinary video, and multichannel audio classifications.


### Bounded playback recovery

- Playback errors now retain their Media3 error code and expose a manual retry action only for a small allowlist of potentially transient failures (network timeout/connection, decoder initialization/resource reclamation, and audio output initialization/write failures).
- A retry reuses the active media item, seeks to the last player position, prepares again, and restores the previous play/pause intent. The current subtitle configuration and track preferences remain attached to that media item.
- Only one retry is allowed per selected media item. New media selection resets the limit; permanent failures such as missing files, denied permissions, malformed/unsupported containers, and unsupported decoding formats do not show the retry action.
- The last 20 retry attempts are stored locally for diagnostics. The log stores only the numeric error code, playback position and timestamp; it does not store media URIs or file paths.
- Recovery is user-triggered, not an automatic retry loop. A retry can still fail if the underlying media, network, decoder or device resource problem remains.
- Unit tests cover retryable transient errors, decoder-resource recovery, the per-media retry limit, and permanent failures.


### OS Audio Studio

- A per-media audio studio panel is attached to the active Media3 audio session using Android's optional Equalizer, BassBoost and LoudnessEnhancer effects.
- Equalizer band count, center frequencies and supported gain ranges are read from the device effect implementation; the UI does not assume every phone has the same bands.
- Presets include flat, voice, cinema and bass. Band levels, bass strength, loudness gain and enabled state are stored separately for each media URI using a SHA-256-derived preference key.
- Loudness gain is capped at 600 millibels and defaults to zero. Increasing loudness can still cause clipping/distortion depending on the source and output chain.
- Every effect is optional and initialized independently. If the device or current audio session does not expose an effect, that control is omitted; ordinary playback remains available.
- The effects are session-bound Android platform processing, not a custom DSP engine. Their audible result and availability depend on OEM audio-effect implementations, output route, Bluetooth/headphone processing and device policy.
- Unit tests cover settings bounds, preset tone shapes, flat reset and disabled-state normalization. Physical-device listening tests are still required.


## OS 1.0.0 release baseline

- Android application version name: `1.0.0` (version code `1`).
- Launcher label: `OS`.
- The CI pipeline runs JVM unit tests and produces an installable, debug-signed APK artifact for device testing.
- A public production release must be signed with a private release keystore. Do not distribute a debug-signed APK as the final store release, and do not commit signing keys or passwords to this repository.
- Online subtitle search, translation and transcription still require a deployed HTTPS backend and provider credentials. Until those are configured, the corresponding online features are not production-ready.
