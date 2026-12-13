# OS Product Requirements & MX Capability Parity Baseline

**Document ID:** OS-P0-002  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Draft baseline for product-owner review  
**Repository:** `ammarpe123-ai/lingoplay-android`  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Purpose

This document defines the product scope and initial capability baseline for the redesigned OS Android application. It translates product-owner decisions and the previous repository audit into testable product requirements.

It also establishes a capability comparison against MX Player. The intent is not to copy MX Player's interface or implementation. OS must cover relevant local-player capabilities while designing a simpler, more dependable and more coherent experience.

This document is a product baseline, not proof that any capability has been implemented or validated.

## 2. Product vision

OS is a complete, competitive Android local-video player and local-video library.

**Product promise (aspirational):** Find local videos reliably, play them smoothly, and control every important part of the viewing experience without unnecessary complexity.

The product must combine:
- A reliable local video library and folder manager.
- A capable playback engine with adaptive device compatibility.
- Professional subtitle and audio controls.
- AI-generated, translated and speaker-aware subtitles.
- Privacy, safety and user control.
- A minimal, understandable everyday experience with advanced features available when needed.

The promise becomes a market claim only after acceptance testing demonstrates it.

## 3. Approved product decisions

The following decisions are approved by the product owner and are binding unless explicitly changed:

| ID | Decision | Baseline |
|---|---|---|
| DEC-001 | Product category | Complete, competitive local video player and library |
| DEC-002 | Playback scope | Local files; offline playback; no dependency on internet |
| DEC-003 | Subtitle direction | Professional subtitle support plus AI subtitle generation |
| DEC-004 | AI execution | Local-first; optional cloud processing |
| DEC-005 | AI language behavior | Detect spoken language and translate into user's chosen language |
| DEC-006 | Translation fidelity | No automatic censorship, sanitization, euphemizing or softening; preserve meaning and tone |
| DEC-007 | Uncertainty | Unclear speech or uncertain speaker attribution must be marked as uncertain, not invented |
| DEC-008 | Speaker handling | Speaker diarization is required; stable per-video speaker labels |
| DEC-009 | Visual identity | Minimal |
| DEC-010 | Experience priorities | Simple everyday use, high speed, real quality; balanced quality/features/development speed |
| DEC-011 | Minimum Android | Android 8.0 / API 26 |
| DEC-012 | Device range | Low-end through high-end Android phones |
| DEC-013 | Project structure | Real Gradle modules, not package-only separation |
| DEC-014 | Development gate | No redesigned application implementation until Phase 0 architecture and product contracts are approved |

## 4. Scope boundaries

### 4.1 Included in the product

- Local videos from accessible internal and user-authorized external storage locations.
- Local video discovery, library indexing, folders, search, sorting, filtering and organization.
- Playback of supported local media formats and tracks, within Android/device/codec and licensing limits.
- Professional player controls and gestures.
- Embedded and external subtitle support.
- AI speech-to-text, spoken-language detection, translation, speaker diarization, timing alignment and subtitle export.
- Optional cloud AI processing only after clear, affirmative user consent.
- Playback history, resume position, favorites, privacy and parental controls.
- Picture-in-Picture and background audio/video behavior where supported and appropriate under Android platform rules.
- Accessibility, localization, RTL and Persian text support.

### 4.2 Explicitly excluded from current scope

These are not part of the current product baseline:

- Streaming video from HTTP/HTTPS URLs.
- Network shares, DLNA, SMB, FTP, remote media servers and network playback.
- Online content catalogues, streaming subscriptions or content-provider services.
- Video downloading from websites.
- Requiring an account or internet connection for local playback.
- Uploading user media or audio for AI processing without explicit consent.

Optional cloud AI does not change the offline-first local playback boundary.

### 4.3 Open product decisions

These items must not be silently treated as approved:
- Whether OS should be fully ad-free, contain non-intrusive ads, or offer another monetization model.
- Whether music-library/player features should be a first-class product area or only audio-track support for video.
- Exact private-vault authentication method and recovery model.
- Whether external subtitle discovery/download providers should be supported; network subtitle download is not assumed.
- Exact supported codec/container list and any bundled codec strategy, subject to technical and licensing review.
- Exact minimum RAM/storage performance tiers.
- Exact AI model providers, local model package sizes, supported languages, cloud vendors, cost and licensing.
- Whether tablet, foldable, Android TV, external display and desktop modes are release targets.
- Whether subtitle OCR for image-based subtitle tracks is in the first release or a later capability.

## 5. User personas and core jobs

### Persona A — Everyday viewer
Needs to find a video quickly, tap once, watch without interruption and resume later.

### Persona B — Organized library user
Needs folders, filters, search, sorting, duplicate handling, hidden folders and predictable scanning.

### Persona C — Advanced viewer
Needs decoder/track selection, playback speed, precise seeking, audio/subtitle synchronization, display controls and detailed subtitle styling.

### Persona D — Multilingual viewer
Needs to understand speech in another language, create translated subtitles and retain the original wording and tone.

### Persona E — Privacy-conscious or family user
Needs secure private content handling, parental restrictions, minimal permissions and transparent data processing.

## 6. Core user journeys

1. First launch → explain storage access → request only relevant access → show scan progress → populate library.
2. Return launch → show library immediately from persisted index → reconcile changes in background.
3. Search → filter/sort → open a video → start playback with minimal delay.
4. Playback → adjust seeking, brightness, volume, speed, aspect ratio and tracks.
5. Load subtitle → choose language/style → adjust timing → continue watching.
6. Generate AI subtitle → choose target language → choose local or optional cloud route → review confidence/uncertainty → save/export.
7. Private content → explicitly move/import into protected storage → authenticate → view or restore according to documented rules.
8. App interruption → preserve playback state → recover safely on return.

## 7. Product requirements

Priority meanings:
- **P0 — Release-critical:** required for the first complete public release.
- **P1 — Important:** expected in the complete product; may be staged after core stability.
- **P2 — Advanced/conditional:** valuable but subject to device, licensing, platform or product validation.
- **OUT — Out of current scope.**

### 7.1 Application, navigation and design

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| UX-001 | Minimal, consistent visual system | P0 | Shared design tokens and reusable components; no inconsistent one-off screens |
| UX-002 | Everyday actions discoverable without technical knowledge | P0 | Usability test for finding and playing a video |
| UX-003 | Advanced controls accessible without cluttering the default experience | P0 | Main controls remain simple; advanced settings are discoverable |
| UX-004 | Responsive portrait and landscape player experiences | P0 | Test rotation, manual orientation and multi-window where supported |
| UX-005 | Persian/RTL and Unicode-safe UI | P0 | No clipping, reversed punctuation or broken filenames |
| UX-006 | Accessibility support | P1 | TalkBack labels, scalable text, contrast and touch target checks |
| UX-007 | Tablet/foldable adaptive layouts | P2 | Only if product-owner release target includes these devices |

### 7.2 Library and media discovery

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| LIB-001 | Show all videos accessible through granted Android media access and user-selected SAF locations | P0 | Test corpus coverage; inaccessible locations clearly disclosed |
| LIB-002 | Combine MediaStore and SAF discovery without duplicate entries | P0 | Same underlying media item is not shown twice in normal library view |
| LIB-003 | Persist library index and render cached library promptly | P0 | Cold/warm launch measurements; no mandatory full scan every launch |
| LIB-004 | Incremental scan and change reconciliation | P0 | Add/remove/rename test cases update library without full rebuild |
| LIB-005 | Manual refresh and scheduled/triggered refresh | P0 | Refresh status and result visible |
| LIB-006 | Scan selected folders and exclude selected folders | P0 | User-selected scope is respected |
| LIB-007 | Scan diagnostics: found, added, updated, skipped, inaccessible and failed | P0 | Counts and reasons are inspectable |
| LIB-008 | Pause/cancel/retry long scans where technically feasible | P1 | No corrupt index after interruption |
| LIB-009 | Hidden files/folders and .nomedia behavior with explicit controls | P1 | Hidden content behavior is predictable and documented |
| LIB-010 | Detect likely duplicates | P1 | Exact identity and similar-file cases distinguished; no automatic deletion |
| LIB-011 | Folder view and all-videos view | P0 | User can switch views without losing library state |
| LIB-012 | Grid/list presentation and thumbnail support | P0 | Layout preference persists |
| LIB-013 | Search by filename and supported metadata | P0 | Search works with Persian, Latin, Unicode and mixed text |
| LIB-014 | Sorting by name, date, duration, size and last played | P0 | Stable ascending/descending behavior |
| LIB-015 | Filter by folder, duration, resolution and availability of subtitles where metadata exists | P1 | Filter results are accurate |
| LIB-016 | Continue watching / recent videos | P0 | Position and recent ordering persist |
| LIB-017 | Favorites and custom organization | P1 | User changes persist across restarts |
| LIB-018 | Support removable storage and revoked permissions gracefully | P0 | Missing media is marked unavailable, not silently deleted |
| LIB-019 | Very large library support | P0 | Defined scale tests before release; no main-thread scanning |
| LIB-020 | Optional video grouping (series/season or filename-based grouping) | P2 | Grouping is reversible and does not hide original files |

### 7.3 Playback engine and controls

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| PLAY-001 | Stable local playback through Media3 or a validated alternative | P0 | Device/file test matrix passes |
| PLAY-002 | Hardware decoding when supported, with safe fallback | P0 | Decoder failure does not crash the whole app |
| PLAY-003 | Software decoding fallback where feasible and legally distributable | P1 | Explicit capability/compatibility report |
| PLAY-004 | Adaptive decoder/track selection based on device and media capabilities | P0 | No unsupported codec is falsely advertised as supported |
| PLAY-005 | Play, pause, seek, previous/next and repeat behavior | P0 | Functional and lifecycle tests |
| PLAY-006 | Playback speed controls | P0 | Supported speed range and pitch behavior tested |
| PLAY-007 | Double-tap seeking | P0 | Preserve previous user-tested behavior |
| PLAY-008 | Brightness and volume gestures | P0 | Gesture conflict and system-volume behavior tested |
| PLAY-009 | Pinch zoom, pan, fit, fill, crop and aspect-ratio controls | P0 | Correct behavior across portrait/landscape video |
| PLAY-010 | Fullscreen and orientation handling | P0 | Rotation and system bars behave predictably |
| PLAY-011 | Touch lock / child-safe playback lock | P0 | Locked controls cannot be triggered accidentally |
| PLAY-012 | Resume from last position | P0 | Position survives process death and reboot within persistence limits |
| PLAY-013 | Queue/playlist and sequential playback options | P1 | User can choose next-item behavior |
| PLAY-014 | Playback history and per-video state | P0 | Correct state isolation per video |
| PLAY-015 | Picture-in-Picture | P1 | Supported Android versions and user opt-in handled |
| PLAY-016 | Background playback modes | P1 | Explicit audio/background behavior; video background rules respected |
| PLAY-017 | MediaSession and notification/headset/system controls | P1 | Play/pause/seek metadata work through supported system surfaces |
| PLAY-018 | Audio focus, calls, Bluetooth and output changes | P0 | Interruption/recovery tests |
| PLAY-019 | Sleep timer | P1 | Stops or pauses as configured |
| PLAY-020 | Playback diagnostics and actionable error explanation | P1 | Decoder/format/permission failure provides useful next action |
| PLAY-021 | Frame-drop and A/V sync resilience | P0 | Test representative variable-frame-rate and damaged files |
| PLAY-022 | Playback performance telemetry (local, privacy-respecting) | P1 | Startup, first-frame, dropped-frame and memory metrics available for QA |

### 7.4 Formats, codecs and tracks

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| CODEC-001 | Support common containers and codecs according to a published compatibility matrix | P0 | Matrix tested on target devices |
| CODEC-002 | Support multiple audio tracks and language selection | P0 | Switch tracks during playback |
| CODEC-003 | Support embedded subtitle tracks | P0 | Validate text and image subtitle types separately |
| CODEC-004 | Show media technical information (container, codecs, resolution, frame rate, audio) | P1 | Values sourced from parsed media, unknown values marked unknown |
| CODEC-005 | Provide decoder fallback guidance | P1 | User receives actionable explanation |
| CODEC-006 | Do not promise universal codec support | P0 | Unsupported formats reported honestly |
| CODEC-007 | Custom codec/plugin packages only after security and licensing review | P2 | Signed/trusted distribution and compatibility tests |

### 7.5 Subtitle system

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| SUB-001 | Load embedded and external subtitles | P0 | Supported-format fixture tests |
| SUB-002 | Support SRT and WebVTT | P0 | Parser and rendering tests |
| SUB-003 | Support ASS/SSA styling and additional formats where feasible | P1 | Styling conformance tests |
| SUB-004 | Select among multiple subtitle tracks/files | P0 | Track switching without playback restart where possible |
| SUB-005 | Subtitle delay adjustment | P0 | Fine-grained sync controls and persistence |
| SUB-006 | Subtitle size, font, color, outline, shadow, background and position | P0 | Readability across screen sizes |
| SUB-007 | Subtitle encoding and RTL/Unicode support | P0 | Persian/Arabic and mixed-script fixture tests |
| SUB-008 | Subtitle editor for text and timestamps | P1 | Editing does not modify source video |
| SUB-009 | Export subtitles to SRT and VTT at minimum | P1 | Valid exported files reopen correctly |
| SUB-010 | Preserve original subtitle and generated translations as separate assets | P0 | No destructive overwrite |
| SUB-011 | OCR for image-based subtitles | P2 | Subject to quality/device validation |
| SUB-012 | Subtitle line layout and reading-speed checks | P1 | Overlap and excessive-line warnings |

### 7.6 AI subtitle intelligence

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| AI-001 | Local-first AI runtime with optional cloud runtime | P0 | Playback and core local features never require cloud |
| AI-002 | Speech-to-text from video audio | P0 | Word/error-rate evaluation on a representative corpus |
| AI-003 | Automatic spoken-language identification | P0 | Language identification confidence and mixed-language tests |
| AI-004 | Translation into user-selected target language | P0 | Human-reviewed semantic/terminology evaluation |
| AI-005 | Faithful translation without automatic censorship or sanitization | P0 | Test profanity, insults, sensitive dialogue, slang and idioms |
| AI-006 | Preserve tone, intent, register and context where possible | P0 | Human evaluation rubric |
| AI-007 | Speaker diarization with stable per-video speaker IDs | P0 | Diarization error-rate evaluation; uncertain labels remain unknown |
| AI-008 | Word/segment timestamp alignment | P0 | Timing error and synchronization tests |
| AI-009 | Distinguish original transcript from translated subtitle | P0 | User can inspect/switch between both |
| AI-010 | Display uncertainty rather than hallucinating unclear speech | P0 | Low-confidence/inaudible fixture tests |
| AI-011 | Review, edit and regenerate selected segments | P1 | Manual correction survives reprocessing |
| AI-012 | Save AI outputs and resume interrupted jobs | P1 | Job recovery after process death |
| AI-013 | Model profiles for low-, mid- and high-resource devices | P1 | Memory/thermal/battery profiling |
| AI-014 | Pause, cancel, queue and resource-limit AI jobs | P0 | Playback remains responsive under load |
| AI-015 | Explicit consent before audio/video-derived data leaves device | P0 | No cloud request without consent |
| AI-016 | Show processing route, model/provider, progress and estimated resource impact | P1 | Transparent user-facing status |
| AI-017 | AI model licenses, redistribution rights, size and language coverage audited before adoption | P0 | Written model/provider decision record |
| AI-018 | Cloud failure, quota exhaustion and offline state handled gracefully | P1 | Local fallback or clear failure; no silent data loss |
| AI-019 | User chooses preferred output language and default behavior | P0 | Preference persists |
| AI-020 | Generated subtitle export and attachment to video library | P1 | Export does not change original media |

### 7.7 File operations, privacy and safety

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| FILE-001 | Rename and delete accessible media with explicit confirmation | P1 | Correct SAF/MediaStore behavior; no silent destructive action |
| FILE-002 | Share/open with other apps | P1 | Android Sharesheet and URI permissions |
| FILE-003 | Hide/unhide folders from library | P0 | Does not delete or move source files |
| FILE-004 | Private vault for user-selected content | P1 | Threat model, encryption and recovery behavior approved first |
| FILE-005 | Parental controls / child-safe playback mode | P1 | Lock behavior tested and settings protected |
| FILE-006 | Minimal permissions and contextual permission requests | P0 | Permission audit; app usable after optional permission denial |
| FILE-007 | No automatic modification of original video files | P0 | File hashes unchanged in non-destructive workflows |
| FILE-008 | Clear cloud AI privacy controls and data retention disclosure | P0 | Consent and privacy tests |
| FILE-009 | Protect app state and local metadata against corruption | P0 | Database migration/backup recovery tests |
| FILE-010 | Secure private content against casual access and unauthorized app-level exposure | P1 | Security review; no claim of absolute protection |

### 7.8 Settings, localization and personalization

| ID | Requirement | Priority | Acceptance direction |
|---|---|---:|---|
| SET-001 | Central settings with search or clear grouping | P1 | User can locate common settings quickly |
| SET-002 | Persistent playback, subtitle and library preferences | P0 | Preferences survive restart |
| SET-003 | Gesture customization | P1 | Conflicts can be detected/resolved |
| SET-004 | Theme and appearance preferences | P1 | Consistent across screens |
| SET-005 | Default subtitle language and translation target | P0 | Applies predictably |
| SET-006 | Device-specific capability and diagnostics screen | P1 | Does not expose misleading hardware claims |
| SET-007 | Persian/English and extensible localization architecture | P0 | RTL/LTR layout tests |

## 8. MX Player capability parity matrix

The matrix below is based on the current Google Play listing and MX Player's official support/help documentation accessed on 2026-12-02. MX features can vary by version, region, device and product edition. This is a documented baseline, not a claim of exhaustive reverse engineering of every screen or hidden feature.

Status meanings:
- **INCLUDE:** required for OS.
- **IMPROVE:** include with a stronger OS requirement or measurable acceptance target.
- **ADAPT:** relevant capability, but OS must implement it differently to respect offline-first/privacy/platform limits.
- **OUT:** excluded from current scope.
- **RESEARCH:** details or feasibility require further investigation.

| MX capability / area | OS decision | OS requirement / improvement |
|---|---|---|
| Local video list | IMPROVE | Complete permission-aware library, fast cached rendering |
| Folder browsing | IMPROVE | Folder view, all-video view, custom roots and clear navigation |
| Full-device scanning | IMPROVE | MediaStore + SAF coverage; explicit access limits and diagnostics |
| Manual refresh | INCLUDE | User-triggered refresh with progress/result |
| Hidden files/folders | INCLUDE | Clear include/exclude controls; never confuse hidden with deleted |
| .nomedia behavior | ADAPT | Explain and respect Android media visibility rules; user override only where allowed |
| Folder exclusion/hide | INCLUDE | Hide from OS library without altering source files |
| Duplicate folder/file handling | IMPROVE | Canonical URI/identity deduplication and duplicate diagnostics |
| Sorting | INCLUDE | Name, date, size, duration, last played, stable ordering |
| Search | IMPROVE | Fast indexed search, Persian/Unicode correctness |
| Grid/list views | INCLUDE | Persisted display preference |
| Thumbnails | INCLUDE | Async generation, cache limits, no main-thread blocking |
| Continue watching/history | INCLUDE | Reliable resume and history state |
| HW decoder | INCLUDE | Platform hardware decoding where supported |
| HW+/custom decoder behavior | ADAPT | Do not clone proprietary decoder; use Media3/platform and validated alternatives |
| SW decoder fallback | ADAPT | Fallback only where feasible, licensed and performant |
| Multi-core decoding | RESEARCH | Do not promise a specific speed gain; rely on validated engine/device behavior |
| Pinch zoom / pan | INCLUDE | Include zoom, pan, fit/fill/crop and aspect ratio |
| Double-tap seeking | INCLUDE | Preserve as regression-tested behavior |
| Brightness/volume gestures | INCLUDE | Configurable and conflict-aware |
| Subtitle gestures | INCLUDE | Navigate subtitle cues and adjust size/position |
| Playback speed | INCLUDE | Controls with robust audio pitch behavior |
| Audio track selection | INCLUDE | Multiple tracks and clear language labels |
| Audio boost | RESEARCH | Avoid clipping/distortion; bounded boost only after audio quality testing |
| A/V sync correction | INCLUDE | Subtitle and audio delay tools; diagnostics |
| External subtitles | INCLUDE | SRT/VTT first; ASS/SSA and others by compatibility matrix |
| Embedded subtitles | INCLUDE | Text and image subtitle support assessed separately |
| Subtitle styling | IMPROVE | Professional font, size, outline, shadow, color, background and placement |
| Subtitle encoding | IMPROVE | Robust Unicode and RTL support |
| Subtitle sync adjustment | IMPROVE | Fine-grained controls and reliable timing |
| AI subtitle generation | IMPROVE | Local-first speech recognition, language detection, translation and alignment |
| Speaker identification/diarization | IMPROVE | Stable speaker labels, confidence/uncertainty handling |
| Private folder | ADAPT | Secure encrypted vault, not merely hidden folder |
| Kids lock | INCLUDE | Playback touch lock and protected child-safe mode |
| Picture-in-Picture | INCLUDE | Android-supported PiP with lifecycle handling |
| Background playback | ADAPT | Explicit modes, MediaSession and platform-compliant behavior |
| Notification/headset controls | INCLUDE | MediaSession integration |
| Sleep timer | INCLUDE | User-configurable stop/pause timer |
| Playback queue/sequential behavior | INCLUDE | Clear next-item behavior and queue controls |
| Network playback (HTTP/HTTPS) | OUT | Conflicts with approved local/offline scope |
| SMB/DLNA/FTP/network shares | OUT | Not part of current product boundary |
| Online subtitle download | RESEARCH | Not assumed; requires explicit future approval and provider review |
| Website video download | OUT | Not part of local-player scope |
| File transfer between devices | OUT | Not core to local video player; may be reconsidered separately |
| Online streaming catalogue/content service | OUT | Not part of OS product |
| Ads / monetization | RESEARCH | Product owner has not approved a monetization model |

### Official MX sources used for this baseline

- Google Play listing, core capabilities and supported subtitle formats: https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad
- MX basic usage, scan delays, folders, hidden files, duplicate listing and sorting: https://support.mxplayer.in/support/solutions/folders/43000574901
- MX missing videos and .nomedia/hidden-file behavior: https://support.mxplayer.in/support/solutions/articles/43000608812-any-files-are-not-displayed-on-the-folder-video-list-
- MX decoder and playback limitations: https://support.mxplayer.in/support/solutions/folders/43000574902
- MX HW vs HW+ behavior: https://support.mxplayer.in/support/solutions/articles/43000608821-what-are-the-differences-between-hw-and-hw-
- MX subtitle formats, sync and rendering issues: https://support.mxplayer.in/support/solutions/folders/43000574904
- MX Kids Lock: https://support.mxplayer.in/support/solutions/articles/43000608806-how-can-i-enable-activate-kids-lock-
- MX file sorting: https://support.mxplayer.in/support/solutions/articles/43000660742-how-to-sort-the-files-of-the-local-player-

## 9. Differentiation hypotheses (not yet proven)

OS should aim to outperform the benchmark in these areas:

1. **Trustworthy library:** transparent access coverage, incremental scan, no duplicate entries, visible failure reasons.
2. **Fast first experience:** cached library shown immediately while background reconciliation runs.
3. **Simple-to-advanced interaction:** everyday controls stay clear while expert functions remain available.
4. **Subtitle intelligence:** local-first speech transcription, language detection, faithful translation and diarization.
5. **Privacy:** no cloud processing without explicit consent; private vault designed as a security feature, not a cosmetic hide action.
6. **Reliability:** preserve playback state and avoid losing user library/subtitle edits.

Each hypothesis requires measurable tests before marketing claims.

## 10. Quality attributes and proposed acceptance targets

Targets below are initial engineering goals and must be validated on the device matrix. They are not guarantees.

| Attribute | Initial target / test direction |
|---|---|
| Launch responsiveness | Show cached library without waiting for a full scan |
| Playback start | Establish a measured first-frame target on low/mid/high devices; proposed stretch target: under 500 ms for warm, local, supported files |
| Playback stability | No app crash or ANR in defined long-playback and interruption test suite |
| UI responsiveness | Scanning and AI must not block main thread |
| Memory | Profile peak and steady-state memory by resolution and device tier |
| AI resource isolation | Playback frame-drop and responsiveness remain within agreed budget during AI jobs |
| Battery/thermal | Long-duration playback and AI tests on low/mid/high devices |
| Library correctness | No duplicate visible entries for same canonical media identity; skipped/inaccessible files explained |
| Data integrity | Original media hashes unchanged by scan, subtitle and playback workflows |
| Privacy | No network transfer of media/audio without explicit consent |
| Accessibility | TalkBack and font scaling test suite |
| Compatibility | API 26 baseline plus representative newer Android versions and OEM devices |

## 11. Required test device and media matrix

### Device tiers
- Low-end: limited RAM/storage and weaker CPU/GPU.
- Mid-range: common current Android phone.
- High-end: modern flagship-class phone.
- At least one removable-storage/SAF scenario where hardware supports it.
- Android API 26 baseline device/emulator and newer Android API levels.

### Media fixtures
- MP4/H.264/AAC common baseline.
- MKV with multiple audio/subtitle tracks.
- HEVC/H.265 where device supports it.
- 10-bit and HDR samples where available.
- Variable frame rate and high frame-rate samples.
- Large resolution/bitrate samples.
- Damaged/truncated files and zero-byte files.
- Persian/Arabic/Unicode filenames.
- External and embedded subtitle fixtures: SRT, VTT, ASS/SSA, image-based subtitle samples.
- Multiple speakers, overlapping speech, noisy audio, music, accents and language switching for AI evaluation.

## 12. Phase 0 exit criteria

Phase 0 may close only when:
- This PRD is reviewed and approved by the product owner.
- All OUT/RESEARCH items are explicitly accepted as boundaries or assigned decisions.
- The MX capability matrix is reviewed for omissions.
- Module boundaries and dependency directions are documented.
- Database schema and migration strategy are documented.
- Playback, scanner/storage and AI contracts are documented.
- Privacy/security threat model is approved.
- Performance targets and device matrix are defined.
- Test and release strategy is documented.

## 13. Immediate next task

**OS-P0-003:** define the module dependency map and architecture decision records (ADRs), including:
- Gradle module ownership.
- Allowed and forbidden dependency directions.
- API boundaries between features and engines.
- Data ownership and repository contracts.
- Playback lifecycle and MediaSession boundary.
- Scanner/storage adapter boundary.
- Provider-neutral AI runtime and subtitle pipeline interfaces.

No application implementation should begin before Phase 0 exit criteria are met.
