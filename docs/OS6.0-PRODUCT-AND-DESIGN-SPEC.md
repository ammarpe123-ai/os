# OS 6.0 — Product, Design and Technical Specification

Status: living specification. Started 2026-12-23 on
`development/os-6.0-media-intelligence-20261223` from OS 5.2
(`cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c`).

This document describes the OS 6.0 target. It is deliberately separated from
[`OS6.0-BASELINE-AUDIT.md`](OS6.0-BASELINE-AUDIT.md), which records what the code actually does today.
Where this document says "implemented", the claim is backed by a file path and a test; everything else is
labelled **Partial** or **Planned**.

The installed Android build still reports `versionName = 4.1.0`. OS 6.0 is the program and design
generation; the version is bumped only in an explicit release step that this branch does not perform.

---

## 1. Product definition

OS is a local-first media intelligence platform for Android. It plays local video and audio reliably,
understands the speech inside that media through on-device models, and makes the result searchable,
translatable and private.

It is not: a streaming service, a cloud account, a generative chatbot, a codec converter, or a
download manager for pirated media. Every capability in the app must be real, bounded and honest about
its limits.

### 1.1 Product principles

1. **Local first, network last.** Playback, library, transcripts and search work with no connection.
   Network is used only for opt-in model downloads and for a provider the user explicitly enables.
2. **Truth over marketing.** A control exists only if it is wired to behaviour. A capability is
   `IMPLEMENTED`, `PARTIAL`, `EXPERIMENTAL`, `PLANNED` or `UNAVAILABLE` in one catalog, and the UI
   reads that catalog instead of inventing copy.
3. **The user's data is theirs.** No silent upload, no telemetry pipeline, no key stored in the APK.
   The vault and app lock say exactly what they protect and what they cannot recover.
4. **Persian first, RTL native, Latin safe.** Persian is the default language and the default
   subtitle target. Latin runs (clocks, sizes, codecs, file names) are isolated with bidi controls.
5. **Calm cinema.** Dark-first surfaces, one accent sweep, no decorative animation that competes
   with the video. Motion explains state changes; it does not perform.
6. **One primary action per screen.** The home screen is a player home, not a dashboard. Secondary
   management lives in Studio.
7. **Performance is a feature.** A mid-range 2021 phone with 4 GB RAM is the design target. Every
   new list, index and model must state its memory and CPU budget.

### 1.2 Personas and environments

| Persona | Context | What OS must do |
| --- | --- | --- |
| Persian learner | Watches English lectures, wants Persian subtitles | One-tap transcription, translation with consent, bilingual export |
| Series watcher | Large local library, resumes across days | Stable identity, resume, queue, folders, history |
| Privacy-sensitive user | Private recordings | Vault with real encryption, app lock, no vault leakage into search/history |
| Power user | Custom codecs, models, plugins | Truthful capability matrix, model center, safe plugin boundaries |
| TV / large screen | D-pad, couch | Leanback launcher, focus-safe navigation (device QA pending) |

Minimum: Android 8.0 (`minSdk 26`). Primary target: Android 13–15 on mid-range arm64 hardware.

---

## 2. User journeys

Each journey lists the real entry point and the failure states the UI must show.

### J1 — Open a video and keep watching
1. Home → "باز کردن ویدیو" (SAF) or Library → folder.
2. Playback starts; resume position from history is applied.
3. Rotation, background and PiP preserve position; process death restores history.
4. Failure: unreadable URI or missing decoder → explicit error card with retry, never a blank screen.

### J2 — Produce Persian subtitles
1. Player → floating tools → subtitle generation.
2. Language detection runs (container tag, bounded Vosk probe, ML Kit language-id).
3. Routing policy refuses an English model on Persian audio (and the reverse).
4. Optional translation runs only after per-job consent; the source transcript is saved first.
5. Failure: model missing → install path; no speech → truthful "no speech detected".

### J3 — Find a line
1. Home or Library → "جست‌وجوی هوشمند".
2. Type a title fragment or a remembered line.
3. Results show titles and dialogue rows with real cue time; tapping a dialogue row opens the video at
   that position.
4. The screen states how many items actually have transcripts. With none, it explains how to create one.
5. Failure: media deleted but transcript kept → the row is shown, marked unplayable, and never crashes.

**Implemented in this increment** (see §6 and the audit).

### J4 — Organize a library
Folder-first browsing, volume + relative-path identity, favourites, playlists, history, duplicate
groups, hidden folders. Scans and folder scans cancel stale jobs and prune selections.

### J5 — Keep media private
Vault (`osvault://`) with chunked AES-256-GCM, Keystore-wrapped data key, authenticated index, and an
app lock that delegates verification to `KeyguardManager`. Vault media never appears in history,
favourites, playlists, transcripts, attachments or intelligence search.

### J6 — Manage models and engines
Studio lists every engine with its true status, size and dependency. Models download only on consent,
over HTTPS, and validate structure before install. No model ships inside the APK.

### J7 — Recover
Backup/restore validates schema and limits; corrupt entries are reported, not silently dropped.
Library rescan repairs missing metadata without resetting user data.

---

## 3. Feature matrix

Priority: **P0** required for the 6.0 baseline, **P1** high value, **P2** later.
Status reflects the code at the start of this increment unless marked "this increment".

| Area | Feature | Priority | Status | Evidence |
| --- | --- | --- | --- | --- |
| Playback | Media3/ExoPlayer playback, queue, resume, PiP, session | P0 | Implemented | `MainActivity.kt`, `ui/PlayerScreen.kt`, `engine/playback/*` |
| Playback | Gestures, lock, speed clamp, frame step, decoder policy | P0 | Implemented | `os4/PlaybackEnginePolicy.kt`, `OsGesturePlayerView` |
| Playback | Sleep timer that fires with screen off | P0 | Implemented | `feature/player/SleepTimerScheduler.kt` |
| Playback | Audio focus/routes, equalizer | P1 | Partial | ExoPlayer defaults; no first-class audio screen |
| Library | MediaStore + SAF, volume+path identity | P0 | Implemented | `core/model/MediaIdentity.kt`, `library/*` |
| Library | Folder-first hub, search/filter/sort, selection | P0 | Implemented | `ui/LibraryHubScreen.kt`, `ui/LibraryScreen.kt` |
| Library | Duplicate detection and group actions | P1 | Implemented | `library/DuplicateDetector.kt` |
| Library | Series/episode modelling | P2 | Planned | — |
| Search | Lexical title + dialogue search across library | P0 | **Implemented this increment** | `ui/os6/MediaIntelligence.kt`, `ui/MediaIntelligenceScreen.kt` |
| Search | Full-text index for large libraries | P1 | Planned | — |
| Search | Semantic/embedding live search | P2 | Unavailable (engine untested in app, no model install path) | `studio/embedding/*`, catalog `search.embedding` |
| Subtitles | Vosk offline ASR (English source models) | P0 | Implemented | `studio/asr/*` |
| Subtitles | One-tap detect → ASR → translate → SRT | P0 | Implemented | `TranscriptionService.startAuto`, `AutoSubtitlePanel` |
| Subtitles | Persian normalization + WER/CER harness | P1 | Implemented | `PersianTextNormalizer.kt`, `PersianWerEvaluator.kt` |
| Subtitles | Glossary enforcement | P1 | Implemented | `TranslationGlossary*.kt` |
| Subtitles | Bilingual two-line export | P1 | Implemented | `BilingualSubtitleComposer.kt` |
| Subtitles | Quality checks and safe repair | P1 | Implemented | `SubtitleQuality*.kt` |
| Subtitles | Diarization (speaker turns) | P2 | Partial | `subtitles/diarization/*` (device-unverified) |
| Translation | ML Kit on-device translation, 59 languages, cue-by-cue | P0 | Implemented | `MlKitTranslationProvider.kt`, `TranslationEngineCatalog` |
| Translation | Context-window provider contract | P1 | Implemented as contract; ML Kit remains 1 cue | `OnlineFeatureContracts.kt` |
| Translation | Offline neural NLLB/M2M | P2 | Planned, not bundled | `docs/OS5.1-TRANSLATION-AND-UX-ROADMAP.md` |
| Media AI | Chapters, silence spans, extractive summary | P1 | Implemented | `studio/TranscriptInsights.kt`, `SmartTimeline.kt` |
| Media AI | On-device vision labels/OCR | P2 | Partial | `studio/vision/*` |
| Media AI | Generative VLM / chat | P2 | Unavailable by decision | — |
| Privacy | Vault, app lock, playback gate | P0 | Implemented, device QA pending | `security/vault/*`, `security/lock/*`, `PlaybackAccessGate` |
| Ecosystem | Plugins with signature trust and declarative sandbox | P2 | Partial | `plugin/*` |
| Ecosystem | LAN sync/pairing | P2 | Partial, device QA pending | `sync/*` |
| UX | Persian-first navigation, simple/advanced/professional modes | P0 | Implemented | `ui/OsNavigation.kt`, `OsExperiencePolicy` |
| UX | OS 6.0 PRISM identity and intelligence entry | P0 | **Implemented this increment** | `designsystem/OsIdentity.kt`, `ui/components/Os6Components.kt` |
| TV | Leanback launcher and focus navigation | P2 | Partial, device QA pending | `AndroidManifest.xml` |

Anything not marked implemented must not be described as working in release notes or in-app copy.

---

## 4. Design system — OS PRISM

### 4.1 Identity

PRISM is one calm obsidian surface with a single refracted sweep (ice → accent → violet). The mark is
three ascending bars in a rounded glass tile, drawn as vectors (`OsPrismMark`) so no bitmap ships.

Why a new identity rather than another aurora header: the previous layer had good components but no
single brand signal, and English eyebrows ("AURORA HOME") in an RTL Persian app. PRISM fixes both with
one mark and Persian eyebrows that are shared constants, not per-screen strings.

### 4.2 Colour tokens

Existing tokens are reused; no palette replacement.

| Token | Role | Notes |
| --- | --- | --- |
| background / surface / surfaceRaised / surfaceElevated | Layered obsidian surfaces | Depth comes from tone + border, not heavy shadow |
| textPrimary / textSecondary / textMuted | Text hierarchy | Muted is never used for body copy below 12 sp |
| accent / accentContainer / onAccent | Primary actions | `onAccent` flips polarity between themes |
| auroraIce | Cool informational accent | Used for eyebrows and cue times |
| auroraViolet | Second sweep stop | Only inside gradients |
| success / warning / error + containers | Status | Always paired with an icon or label, never colour alone |

Rules:
- Gradient only where it carries meaning: the prism sweep (brand/search action), hero media scrim,
  selected indicators. Never behind long body text.
- Light mode keeps printable contrast; `onAccent` is white in light, near-black in dark.
- Contrast target: WCAG AA for body (4.5:1) and large text (3:1); `OsPaletteTest` covers system bars
  and muted/accent-container pairs.

### 4.3 Typography

Material 3 typography is retained. Scale in use: `headlineLarge` for page titles, `titleSmall` for row
titles, `bodyMedium` for dialogue and copy, `labelSmall` for metadata and eyebrows. Persian text uses
the platform font stack; numerals inside technical values are isolated with `OsBidiText`.

Persian copy rules: sentence case (no Title Case), «» for quotes, no English eyebrows, no Latin
acronym without a Persian gloss on first use.

### 4.4 Spacing, radius, elevation

- Density-aware spacing through `OsDimens` (`screenPadding`, `sectionGap`, `cardGap`).
- Radii: `OsRadius.sm` rows, `md` surfaces/headers, `pill` status chips.
- Elevation: `OsDepth.BASE/RAISED/OVERLAY` (2/4/10 dp). Interactive rows are raised on press, not
  permanently floating.
- Minimum touch target: `OsLayoutMetrics.MIN_TOUCH_TARGET_DP` (48 dp) including scaled controls.

### 4.5 Motion

`OsMotion` durations only. State transitions (sheet, overlay, reveal) under 250 ms. Search results
appear without per-item animation. The prism gradient is static. Reduce-motion is respected where the
platform exposes it; no infinite decorative loops.

### 4.6 Components shipped in this increment

| Component | File | Purpose |
| --- | --- | --- |
| `OsPrismMark` | `ui/components/Os6Components.kt` | Brand mark, vector only |
| `Os6PageHeader` | same | Persian eyebrow + title + subtitle + actions + prism hairline |
| `Os6CommandBar` | same | One accessible button that opens intelligence search |
| `Os6StatusPill` | same | Small measured fact (e.g. transcript count) |
| `MediaIntelligenceScreen` | `ui/MediaIntelligenceScreen.kt` | Search surface |

Existing shared components (`OsPrimaryButton`, `OsSectionCard`, `OsEmptyState`, `AuroraNotice`,
`AuroraHeroCard`) remain the building blocks; PRISM does not fork them.

### 4.7 Accessibility

- Every icon-only action has a content description in Persian.
- Search rows use `Role.Button`; unplayable rows are not clickable and say why.
- Text does not truncate the only copy of a critical error; errors have a visible message plus action.
- Contrast and touch targets are checked in unit tests where they are pure (`OsPaletteTest`,
  `PlayerTouchTarget`).

---

## 5. Screen-by-screen UX

### 5.1 Home (player home)
Header: PRISM mark, "مرکز رسانهٔ تو / خانه", one sentence of state. Actions: search (intelligence),
settings. Below: one command bar "جست‌وجوی هوشمند", then at most one hero, one primary action, the
continue shelf and one discovery shelf. No statistics, no folder shelf, no fake recommendations.

### 5.2 Library hub
Header: "کتابخانهٔ محلی / کتابخانه" with search and open-file actions, then a one-line count of videos,
folders and favourites (each counted from resolvable data). Mode switch folders/all videos. Folder rows
keep volume + relative-path identity. Empty state offers scan and open-file.

### 5.3 Intelligence search (new)
Header: "هوش رسانه‌ای / جست‌وجوی رسانه". One input, one honest transcript-count pill. Blank query lists
transcripts by cue count; non-blank query shows title hits and dialogue hits. Dialogue rows show cue
time (LTR-isolated), the line, and the media title. Missing media is visible but not playable. Vault
media is never included. Empty result explains that search is lexical and does not understand
synonyms.

### 5.4 Player
Existing OS 5.x chrome is preserved: one overlay state, one floating tools chevron, shared quick
controls in portrait and fullscreen, subtitle sheet bound to the active URI, smart timeline when a
transcript exists, sleep timer, queue and repeat. PRISM adds identity in a later phase; no behaviour
changes in this increment.

### 5.5 Audio
Same engine and session as video, with a dedicated audio surface planned (Phase 1). Equalizer and
normalization only where the platform exposes them; no fake sliders.

### 5.6 Subtitle / translation workspace
Auto-subtitle panel: source override, target chips (Persian default), real stages, pause/cancel,
consent dialog, glossary editor. Manual translation panel uses the same provider contract. Quality
report shows blocking vs advisory issues separately.

### 5.7 Settings
Section search, one collapsed "پیشرفته" group (online tools + diagnostics), experience-mode notice,
and an About card that shows the installed version separately from the OS generation identity.

### 5.8 Studio
Management hub: models, vault, backup, storage, plugins, advanced engines, capability matrix. Never a
primary tab; reached from overflow.

### 5.9 Vault and app lock
Vault is a separate screen with authentication gate. App lock is a root gate plus vault gate. A device
without a secure lock screen is told the truth and cannot enable the lock.

### 5.10 Permission, empty, loading, error states
Every screen that can be empty has an `OsEmptyState` with the real next step. Permission loss cancels
scans and shows the system rationale path. Loading uses `OsLoadingCard` with a specific message. Errors
are actionable, not generic.

---

## 6. Architecture

### 6.1 Modules

```
:app                     UI, Activity, Compose screens, feature wiring
:core:common             shared utilities
:core:media-model        media identity/models
:core:playback-api       playback contracts
:core:library-api        library contracts
:platform:execution      coroutine/executor plumbing
```

`MainActivity` remains the state owner for playback, library and navigation. Screens are stateless and
callback-driven. Pure models (`ui/os6/MediaIntelligence.kt`, `LibraryBrowseModel`,
`FolderBrowseModel`, `AuroraPlayerChromeModel`) hold logic that is unit-tested without Android.

### 6.2 Search data flow (implemented)

```
StudioStore.transcripts() ──(IO, on open)──> Map<uri, VideoTranscript>
LibraryUiState.videos ──────────────────────┐
HistoryCoordinator.entries ─────────────────┤
                                            ▼
                           MediaIntelligenceSearch.search(query, …)
                              ├─ title hits (normalized name)
                              ├─ dialogue hits (normalized cue lines)
                              ├─ transcript summaries
                              └─ honest counts / playability / vault exclusion
                                            ▼
                           MediaIntelligenceScreen (LazyColumn)
                              ├─ onPlay(video)
                              └─ onPlayAt(uri, startMs) → startPlayback(resumeAtMs)
```

### 6.3 Playback flow
`startPlayback` validates identity and access gates, resolves the vault gate, then hands the URI to the
Media3 player. Vault URIs resolve through `VaultDataSource`. The service owns the session; the Activity
renders state.

### 6.4 Subtitle pipeline
Detection coordinator → routing policy → Vosk ASR → optional consented ML Kit translation →
`TranslatedCueAligner` → `PersianSubtitleFormatter` → `TranslationQualityGuard` → SRT attachment.
Source transcript is durable before translation.

### 6.5 Security boundary
Vault crypto and Keystore keys live in `security/vault`. App lock stores only scope + timeout. Playback
gating is enforced in the service (`PlaybackAccessGate`) as well as the Activity. Storage boundaries
reject `osvault://` for history, favourites, playlists, transcripts and attachments.

---

## 7. Data and security model

| Data | Location | Protection |
| --- | --- | --- |
| Library metadata | in-memory from MediaStore/SAF | none needed (system-owned) |
| History/favourites/playlists | SharedPreferences/JSON | app sandbox |
| Transcripts and attachments | app-private storage | app sandbox; vault media excluded |
| Vault container | app-private file, `OSVLT4` | AES-256-GCM, Keystore-wrapped key |
| App lock | `os_app_lock` (scope, timeout) | no PIN/biometric stored |
| Models | app-private model store | checksum + structure validation, consent |
| Sync | LAN, shared-secret pairing | AES-256-GCM + anti-replay counter |

Rules: no secret in source; no silent network; exports are user-initiated; backup limits are enforced
on write.

---

## 8. Compatibility and performance budgets

| Item | Budget | Current evidence |
| --- | --- | --- |
| minSdk | 26 (unchanged) | `gradle/libs.versions.toml` |
| Cold start to home | ≤ 1.2 s on mid-range | not measured on device |
| Search keystroke | ≤ 16 ms for 5k cues | pure JVM logic; not profiled on device |
| Scroll | 60 fps with 1k-row lists | LazyColumn + stable keys; not profiled |
| Memory | no full-library bitmap cache; images decoded bounded | existing library code |
| APK | debug artifact 171 MB (all ABIs + ML Kit + Vosk + ONNX) | `app-debug.apk` |
| Network | HTTPS only, consent per download | `ModelInstaller`, translation consent |

The debug APK size is dominated by native libraries for all ABIs. A release split-by-ABI build is a
release-phase task, not a 6.0 code change.

---

## 9. Risks

| Risk | Impact | Mitigation |
| --- | --- | --- |
| No device/emulator QA in this environment | UI and playback regressions undetected | compile + unit + lint only; label device QA pending |
| Search linear scan growth | Slow keystrokes on very large libraries | Phase 1: precomputed normalized index; bound results |
| ML Kit remains cue-by-cue | "context-aware" claim would be false | provider contract exposes `contextWindowCues = 1` |
| Vault device paths untested | data loss if crypto path wrong | device instrumented tests exist but unrun |
| Model downloads are large | storage pressure | consent, size disclosure, cancel, delete |
| Duplicate identifiers across volumes | merged library rows | volume + relative path identity (already fixed) |

---

## 10. Phased implementation

**Phase 0 — this increment (done):** PRISM identity, Persian eyebrows, intelligence search across
titles and stored dialogue, navigation surface, tests, docs.

**Phase 1 — player and audio cohesion:** PRISM chrome in the player overlay, a real audio surface with
supported effects only, chapter/queue continuity, focus and route handling tests.

**Phase 2 — library resilience:** precomputed search index, series/episode grouping, migration tests
for any schema addition, recovery flow for missing metadata.

**Phase 3 — subtitle workspace:** unify auto and manual translation surfaces, per-cue context
selection, richer quality repair with undo.

**Phase 4 — media AI that is real:** full-text index, transcript-backed chapter editing, summary
grounding checks. Semantic search only after a bundled, licensed, installable embedding model exists
and is wired to live search.

**Phase 5 — privacy hardening:** vault backup/restore verification, app-lock device matrix, playback
gate instrumented tests on device.

**Phase 6 — large screens:** TV focus QA, responsive rail, keyboard shortcuts.

### Acceptance criteria (measurable)

- Every new pure model has unit tests, and the full suite stays green.
- No screen claims a capability that the catalog does not mark implemented.
- Persian eyebrows and RTL isolation verified by tests/constants.
- No vault URI reaches search, history, favourites, playlists or transcripts.
- Search returns a playable cue time for every dialogue hit whose media exists.
- Empty and error states provide a real next action.
- Lint has zero errors.
