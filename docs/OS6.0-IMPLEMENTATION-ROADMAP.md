# OS 6.0 — Implementation Roadmap

This roadmap continues from the verified Phase 0 slice on
`development/os-6.0-media-intelligence-20261223`. Each phase names the exact files to touch, the tests
that must exist, and the acceptance check. No phase may claim completion without a green
`:app:testDebugUnitTest`, `:app:lintDebug` (0 errors), `:app:compileDebugAndroidTestKotlin` and
`:app:assembleDebug`. Device QA is a separate gate and is not satisfied by compilation.

---

## Phase 0 — Media intelligence foundation (done in this increment)

Delivered:
- PRISM identity (`designsystem/OsIdentity.kt`, `ui/components/Os6Components.kt`).
- Persian eyebrows and brand header on Home, Library hub, Settings, Studio, History, Playlists.
- Library-wide lexical search over titles and stored transcripts (`ui/os6/MediaIntelligence.kt`,
  `ui/MediaIntelligenceScreen.kt`).
- Jump from a dialogue hit to the real cue time through `startPlayback(resumeAtMs)`.
- Honest transcript-coverage pill, vault exclusion, unplayable-transcript handling.
- Capability catalog entry `assistant.library.intelligence` and regenerated snapshot.
- Tests: `MediaIntelligenceTest` (9), `OsIdentityTest` (2). Full suite 1334 / 0 failures.

Acceptance evidence: `docs/OS6.0-VERIFICATION.md`.

### Phase 0 defect fixes (confirmed, in scope)

- `ui/MediaIntelligenceScreen.kt` now keys the video lookup by `MediaIdentity.normalize(uri)`, so a
  transcript whose URI differs in scheme case or carries a fragment still resolves to its library
  item (title, playability, play action).
- `ui/os6/MediaIntelligence.kt` normalizes both sides of the watched-URI comparison instead of
  comparing raw strings.
- Dialogue list keys include `endMs`, so two cues that start at the same millisecond cannot collide.
- Regression tests: watched flag with a differently cased scheme, transcript with a fragment maps to
  its item, and the file-size label stays LTR inside RTL text. Suite after fixes: 1353 tests / 0 failures.

---

## Phase 1 — Player and audio cohesion (implemented; device QA pending)

Delivered:
1. `ui/PlayerScreen.kt`
   - Portrait top overlay carries the media title and a Persian "پخش · OS PRISM" eyebrow (the
     brand mark would crowd five 48 dp buttons on narrow phones); the video info card leads with
     a small `OsPrismMark`, and the audio-only stage carries the large mark. The single overlay
     state and floating chevron are unchanged.
   - `AuroraPlayerChromeModel.statuses(...)` feeds `Os6StatusPill`s for facts only: subtitle active,
     transcript stored, queue length > 1, external audio route. No decorative chips.
   - Audio-only media gets a taller portrait stage canvas instead of a 16:9 frame; video layout is
     unchanged.
2. `ui/AudioPlayerScreen.kt`
   - `AudioStage`: audio-only artwork surface (PRISM mark, title, source, route/transcript/queue
     pills, clock). It owns no pointer input, so the existing Media3 gesture host still receives
     taps and swipes.
   - `AudioSurfacePanel`: route status, focus status, real app-volume slider, per-effect availability
     with reasons, then the existing `AudioStudioPanel`.
3. `feature/player/AudioSurfaceModel.kt`
   - Pure mapping of `AudioDeviceInfo` types to speaker / earpiece / wired / Bluetooth / USB / hearing aid.
   - Focus state from `Player.PLAYBACK_SUPPRESSION_REASON_*`; volume clamp and Persian percent.
   - Effect rows only claim what the session granted. `canChangeRouteInApp` is always false.
4. `engine/playback/AudioRouteMonitor.kt`
   - `rememberAudioRouteSnapshot()` reads `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` and updates
     on `AudioDeviceCallback` plug/unplug while the player is composed.
5. `PlaybackUiState` now carries `volume` and `suppressionReason`; `MainActivity` listens to
   `onVolumeChanged` / `onPlaybackSuppressionReasonChanged` and wires `onVolume` to the real player.
6. PiP is disabled for audio-only media (`pipAvailable = ... && !(audio-only)`), because there is no
   video surface to float.

Deliberate deviation from the original Phase 1 text: there is **no route selector**. Android has no
supported API for an app to choose the media output route. The UI reports the platform route and
offers a shortcut to the system sound settings. Calling this a selector would be a fake control.

Also deliberate: audio focus pause/resume behaviour was already Media3's (`handleAudioFocus = true`)
and was not reimplemented; the new surface only reports what suppression says.

Tests: `AudioSurfaceModelTest` (10), `AuroraPlayerChromeModelTest` +2 status tests,
`PlayerQuickControlsTest` +4 robustness tests, `MediaIntelligenceTest` +3 regression tests.
Suite: 188 classes, 1353 tests, 0 failures. Lint 0 errors. `compileDebugAndroidTestKotlin` and
`assembleDebug` pass. Device QA is **not** done.

---

## Phase 2 — Library resilience and scale (implemented; device QA pending)

Goal: search and browsing stay fast and correct on large libraries.

Delivered:
1. `ui/os6/MediaIntelligenceIndex.kt` — an immutable snapshot index that precomputes the
   normalized title/path and the folded cue text once per (library, transcript) snapshot. A query
   only folds the query once and then does `contains` checks; it never re-normalizes every title or
   cue on each keystroke. `snapshotKey(videos, transcripts)` is the explicit rebuild trigger; watched
   state is passed per query so a history change does not force a rebuild. Vault items are excluded
   on both sides. `MediaIntelligenceSearch.search` is now a thin one-shot wrapper over the index, so
   the existing lexical semantics (all-token substring match, same ranking and tie-breaks) are
   unchanged.
2. `ui/MediaIntelligenceScreen.kt` — builds the index once with `remember(videos, transcripts)` and
   queries it per keystroke with `remember(index, query, watchedUris)`.
3. `library/SeriesModel.kt` — strict, deterministic series detection and grouping:
   - `detect(fileName)` returns a season/episode only for a single, unambiguous `SxxEyy`, `1x03` or
     `Season N Episode M` marker; conflicting markers, missing markers and out-of-range numbers
     return null. Persian (۰-۹) and Arabic-Indic (٠-٩) digits are folded to ASCII first.
   - `refine(parsed, fileName)` upgrades a Persian-digit release the general parser sees as a movie.
   - `groupSeries(entries)` groups by normalized title + season with a total, stable order, keeps
     duplicate episode files, preserves the original `LibraryVideo` identity, and produces corrected
     `ParsedMediaTitle` labels for Persian-digit episodes. `MediaLibraryGrouping.groupSeries` now
     delegates here so there is one implementation.
4. `ui/LibraryScreen.kt` — the `SERIES` filter groups through `SeriesModel`; classification runs
   `SeriesModel.refine` so a Persian-digit episode is no longer misfiled as a movie. Browsing,
   selection, sort, folder and playlist behaviour are untouched.
5. `ui/LibraryHubScreen.kt` — a single truthful status pill ("N سریال • M قسمت") when unambiguous
   series exist. Read-only; it changes no navigation, filter or selection state.

Persistence decision: **no schema change**. Series grouping and the index are pure runtime
derivations; nothing new is persisted. `LibraryMigrationTest` proves the existing transcript JSON
schema still loads (legacy rows, unknown forward-compatible fields, malformed files, vault rows) with
no destructive reset.

Tests: `MediaIntelligenceIndexTest` (18), `SeriesModelTest` (19), `LibraryMigrationTest` (7),
`MediaIntelligenceIndexBenchmarkTest` (1, correctness only). The 5,000-cue benchmark reports a
median query of ~0.36 ms (p95 ~0.56 ms) on this host; the 16 ms target is a target, not an assertion,
so shared CI hardware cannot make it flaky. Acceptance: 5k-cue search is far under 16 ms on JVM; no
duplicate row after a reload (the store re-reads the same files).

Additive completion (later pass): folder-assisted series detection
(`detect(fileName, relativePath)` / `refine(...)`, single season segment + explicit episode marker +
parent title), an `ambiguousEntries` report so unresolved files are never guessed, `LibraryBrowseIndex`
(3-gram postings, parity with `LibraryBrowseModel.apply`) used by `LibraryScreen` search, and a real
`SERIES` tab in `LibraryHubScreen` backed by `SeriesOverviewScreen`. New tests:
`SeriesModelFolderTest` (7), `LibraryBrowseIndexTest` (3). Full suite 194 classes / 1408 tests,
0 failures; lint 0 errors; debug APK SHA-256
`39c6447ac609b77d5229a29e396664b62afcb2e14ef9b0178656c22646b17196`. Benchmark median 0.247 ms,
p95 0.498 ms.

Device QA is **not** done.


---

## Phase 3 — Subtitle workspace

Goal: one coherent subtitle/translation workspace instead of parallel panels.

Work:
1. `ui/studio/SubtitleWorkspaceScreen.kt` — tabs: source, translation, quality, export.
2. Reuse `OsSubtitleTranslationPanel`, `AutoSubtitlePanel`, `SubtitleQualityScreen`,
   `BilingualSubtitleComposer`; do not fork their logic.
3. Context selection: allow the user to pass N adjacent cues to a provider that reports
   `contextWindowCues > 1`; ML Kit continues to report 1.
4. Undo for safe repairs (`SubtitleQualityFixer`) using the existing revision store.
5. Tests: workspace state model, context grouping, undo round-trip.
6. Acceptance: no subtitle timing change without an explicit user action; every rejected cue is
   visible with its source line.

### Phase 3 completion (2026-12-23)

Implemented on `development/os-6.0-media-intelligence-20261223`.

- `ui/studio/SubtitleWorkspaceScreen.kt` is one screen with four sections: **منبع** (`SOURCE`),
  **ترجمه** (`TRANSLATION`), **کیفیت** (`QUALITY`), **خروجی** (`EXPORT`). It embeds the existing
  surfaces rather than forking them: `SubtitleStudioScreen` (source), `OsSubtitleTranslationPanel`
  (translation), `SubtitleQualityScreen` (quality) and the shared `SubtitleExportPanel` (export).
- `ui/studio/SubtitleExportPanel.kt` was extracted from `SubtitleStudioScreen` so both the editor and
  the workspace use one export/attach implementation. SRT/VTT serialization still goes through
  `SubtitleStudioEditor`; bilingual output still goes through `BilingualSubtitleComposer` inside
  `OsSubtitleTranslationPanel`.
- `services/TranslationContextPolicy.kt` resolves the requested adjacent-cue window against the
  provider's real `contextWindowCues`. ML Kit and the OS server both report `1`; the UI shows the
  single-cue explanation and never a multi-cue option for them. A future provider that reports
  `2` or `3` gets the corresponding selectable windows, clamped to
  `SubtitleTranslationEngine.MAX_CONTEXT_CUES = 3`.
- `subtitles/SubtitleRepairRevisions.kt` records a dedupe/overlap repair through the existing
  `SubtitleAttachmentStore`. The previous attachment file becomes a revision and undo restores that
  exact file. A revision is created only when the attachment has no timing offset and its parsed
  cues exactly match the edited transcript. A timing-shifted or different attachment is never
  overwritten; a repair with no attachment still updates the transcript but is not undoable, and
  the UI says so.
- Rejected cues are no longer a bare count. `SubtitleTranslationOutcome.rejectedCues` carries the
  real index, timing, source line and `TranslationRejectionReason`; the panel lists up to five rows
  and says how many more were kept with their source line.
- `ui/os6/SubtitleWorkspaceModel.kt` is the pure workspace state: source kind, section enablement,
  status text, revision eligibility, repair labels and the honest "no undo without an attached
  revision" notice.

Tests added: `TranslationContextPolicyTest` (6), `TranslationContextWindowEngineTest` (5),
`SubtitleTranslationPipelineRejectedCueTest` (2), `SubtitleRepairRevisionsTest` (6),
`SubtitleWorkspaceModelTest` (11).

No neural model is integrated or downloaded in this phase. ML Kit remains cue-by-cue. Device QA is
still pending; see `docs/OS6.0-PHASE3-SUBTITLE-WORKSPACE-REPORT.md`.

---

## Phase 4 — Media AI that is real

Goal: deepen understanding only where the data supports it.

Work:
1. Full-text index over cues with Persian/Arabic folding, integrated with Phase 2 index.
2. Chapter editing on top of `SmartTimeline` (rename/split from cue boundaries only).
3. Summary grounding check: every summary sentence must map to cue ids; drop unsupported sentences.
4. Semantic search remains unavailable until: a licensed model ships as an optional download, an
   install path exists, and the engine is wired to live search and labelled honestly.
5. Tests: grounding test, chapter boundary test, index recall test.
6. Explicit non-goal: generative chat, fabricated scene detection, automatic claims of translation
   quality.

### Phase 4 implementation (2026-12-24)

Implemented on `development/os-6.0-media-intelligence-20261223` **without** running any Gradle task,
test, lint, instrumentation or device check, by explicit user decision to defer all verification
until the complete OS 6.0 build is assembled. Detail:
`docs/OS6.0-PHASE4-MEDIA-AI-REPORT.md`.

- `ui/os6/CueFullTextIndex.kt` builds a folded snapshot with character 3-gram postings and verifies
  candidates with the unchanged legacy predicate/scoring, so recall and ranking stay identical while
  a query no longer re-normalizes every cue. Hits expose `cueIndex` and `cueId`
  (`<normalized uri>#<cue index>`) plus real timing; vault media is excluded at build time.
- `ui/os6/MediaIntelligenceIndex.kt` now delegates cue matching to that index; titles reuse the same
  token helpers. `IntelligenceDialogueHit` gained `cueIndex` (default `-1`) and derived `cueId`.
- `feature/player/ChapterEditing.kt` is a cue-aligned `ChapterPlan` with rename and split only at
  real cue boundaries; invalid, empty, duplicate-start and stale-transcript splits are rejected with
  reasons. Edits keep cue timing untouched and are session-scoped (not persisted).
- `ui/studio/SearchAndChapters.kt` exposes rename and split-at-cue in the existing chapter page;
  `ui/studio/AiStudioScreen.kt` renders grounded summary sentences with cue references.
- `studio/SummaryGrounding.kt` re-resolves every summary line against the exact transcript (timing
  and whitespace-collapsed text must equal a cue) and drops unsupported lines; an all-dropped result
  reports unavailable instead of a summary.
- Capability catalog entries `search.cue.fulltext` (IMPLEMENTED), `assistant.summary.grounded`
  (IMPLEMENTED) and `playback.chapters.edit` (PARTIAL, session-scoped) were added and the JSON
  snapshot regenerated with a generator that reproduces the committed file byte-for-byte.
- Tests authored but not executed: `CueFullTextIndexTest`, `ChapterEditingTest`,
  `SummaryGroundingTest`. Semantic search remains `UNAVAILABLE`; its enabling requirements are listed
  in the Phase 4 report.

This is **not** a verified phase and **not** OS 6.0 completion.

---

## Phase 5 — Privacy and recovery hardening

Goal: prove the security claims on hardware.

Work:
1. Run `app/src/androidTest/.../security/vault/*` and `OsPlaybackSessionGateInstrumentedTest` on a
   device; record results.
2. Vault export/restore verification with a corrupted-chunk test.
3. App-lock matrix: no secure lock screen, timeout, rotation, process death, notification resume.
4. Backup limits and corrupt-entry reporting tests.
5. Acceptance: device evidence attached to the ledger; no claim without a run.

### Phase 5 implementation (2026-12-24)

Implemented on `development/os-6.0-media-intelligence-20261223` **without** running any Gradle task,
test, lint, instrumentation or device check, by explicit user decision to defer all verification
until the complete OS 6.0 build. Detail:
`docs/OS6.0-PHASE5-PRIVACY-RECOVERY-REPORT.md`.

- `VaultRepository.exportChecked(id, output)` returns a `VaultExportOutcome` and authenticates every
  chunk **before** the first plaintext byte, so a corrupt or tampered container never produces a
  partial export. A container whose header/length fails validation is reported as
  `INTEGRITY_FAILED`, not as a missing item. `export` keeps its streaming contract. `VaultScreen`
  uses the checked variant through app-private staging and reports each outcome separately, with no
  id, path or plaintext in the message.
- App lock: `AppLockPolicy.enforceDeviceSecure` makes it impossible to persist an enabled lock on a
  device without a secure lock screen; `MainActivity.updateAppLock` applies it. The saved-state
  codec moved to `security/lock/AppLockSessionState.kt`, so rotation (same process id keeps the
  unlocked flag) and process death (new id discards it) are testable. The playback gate is published
  synchronously on `ON_STOP`, `ON_START`, unlock, disable and settings change instead of waiting for
  a recomposition, closing the window where a media notification could resume gated media.
- Backup: `BackupCodec.decodeReporting` returns `BackupDecodeReport` and skips individual malformed
  records with a `BackupSkipReason` code, while the checksum, schema version and section limits still
  reject the whole file. A transcript is skipped whole, never partially restored. `BackupScreen`
  shows a Persian per-section count before confirming and repeats it in the success notice. Strict
  `decode` (used by the restore journal) is unchanged.
- Catalog: `security.vault.export`, `security.playback.gate` and `ecosystem.backup.recovery` added as
  `PARTIAL`; `os4-capability-matrix.json` regenerated with a generator that reproduces the committed
  file byte-for-byte.
- Tests authored but not executed: `VaultExportIntegrityTest`, `BackupCodecReportingTest`,
  `AppLockDevicePolicyTest`, `VaultCorruptChunkExportInstrumentedTest`,
  `AppLockMatrixInstrumentedTest`, `BackupRecoveryInstrumentedTest`, plus new cases in
  `PlaybackAccessGateTest` and `OsPlaybackSessionGateInstrumentedTest`.

Acceptance for this phase is **not** met: no run happened, so there is no device evidence. This is
**not** a verified phase and **not** OS 6.0 completion.

---

## Phase 6 — Integration & Completion (implemented; not verified)

Goal: turn Phases 0–5 from a set of independent slices into one coherent application increment.
This phase is engineering integration, not the final six-round bug audit (that stays a separate
gate after Phase 7) and not the AURORA 3.0 interface transformation (Phase 7). By explicit user
decision, **no Gradle task, test, lint, compilation, instrumentation, emulator or device QA was run
for this phase**; test sources were authored but not executed.

Delivered in this phase (see `docs/OS6.0-PHASE6-INTEGRATION-REPORT.md` for the full ledger):

1. **Cross-feature state and lifecycle.** Intelligence search now reloads stored transcripts
   whenever the surface is shown (`LaunchedEffect(showIntelligence)` in `MainActivity`) instead of
   loading only inside the open callback. Transcripts are intentionally not written into the saved
   instance state (they can be large), so a rotation while search is open used to leave an empty,
   misleading result set; it now re-reads from disk. A `loadingTranscripts` flag is threaded through
   `OsAppShell` to `MediaIntelligenceScreen`, which shows a neutral "reading transcripts" notice
   instead of falsely claiming no dialogue exists during the first disk read.
2. **Truthful capability reconciliation.** The single catalog gained the delivered slices that were
   missing: `library.series` (Phase 2 series detection/grouping and the SERIES tab),
   `subtitles.workspace` (Phase 3 unified workspace), and `ux.prism.identity` (Phase 0 PRISM
   identity). `os4-capability-matrix.json` was regenerated byte-for-byte with a generator that was
   first proven to reproduce the committed file exactly.
3. **Removed a phantom entry point.** `OsCapabilityInventory` claimed a `settings.backup` home that
   Settings never renders; backup lives only in Studio (`studio.backup`). The false row was removed
   and a regression test now asserts a single, Studio-only backup home.
4. **Tests authored, not run.** `OsFeatureCatalogIntegrationTest` and an added case in
   `OsCapabilityInventoryTest`.

Reconciled, not "completed": every delivered slice is still compile/logic-only. No device evidence
exists for the integrated flows. OS 6.0 remains incomplete until Phase 7 and the final six-round bug
audit are done.

---

## Phase 7 — AURORA OS — ULTIMATE INTERFACE TRANSFORMATION 3.0 (IMPLEMENTATION SCOPE COMPLETE — VERIFICATION PENDING)

This is the complete, application-wide UI/UX redesign of OS.
the direction and acceptance criteria are recorded here so it cannot be lost or reduced, but no
visual redesign is implemented before this phase begins. It is explicitly **not** a Library-only
makeover and **not** a re-skin of a single screen.

Scope (all required, application-wide):

1. **Global design foundation.**
   - One token system (colour, type scale, spacing, radius, elevation, motion, iconography) shared by
     every surface; no per-screen magic values.
   - Light and dark parity with WCAG AA contrast, including accent/`onAccent` polarity, status
     colours, and system-bar icon polarity.
   - Persian-first, RTL-native layout as the default; every Latin run (clocks, sizes, codecs, file
     names, version numbers) isolated with bidi controls.
   - A single documented component library replaces one-off headers, cards, chips, switches,
     segmented controls and dialogs.
2. **Navigation and Home.**
   - Coherent information architecture across phone, tablet (rail) and TV (leanback).
   - Home is a calm player home: one primary action, real data only, no decorative statistics.
   - Deep links, back handling and state restoration are consistent across every destination.
3. **Library.**
   - Folder-first browsing, series/season/episode presentation, search/filter/sort/selection, and
     the intelligence search entry all share the new foundation.
   - Empty/loading/error states for every browse surface; no dead or duplicated routes.
4. **Player.**
   - One authoritative overlay state, one floating tools affordance, shared quick controls in
     portrait and fullscreen, audio-only surface, smart timeline, subtitle sheet, sleep timer, queue.
   - Gesture, lock, PiP and edge-to-edge behaviour polished together; no control exists that is not
     wired to real behaviour.
5. **Subtitles and the subtitle/translation workspace.**
   - Source, translation, quality and export sections on the new foundation; the embedded panels
     keep their real logic but adopt the shared visual language.
   - Honest status for ASR, translation, glossary, context windows and repair revisions.
6. **Settings.**
   - Sectioned, searchable settings with one collapsed advanced group; experience-mode disclosure;
     About separates the installed version from the OS generation identity.
7. **Dialogs, menus and panels.**
   - A unified dialog/menu/sheet/panel vocabulary (pick, confirm, warning, destructive) with focus
     traps, back handling and reduced-motion behaviour.
8. **Responsiveness.**
   - Phone, tablet and large screens: adaptive navigation (bottom bar ↔ rail), content max-width,
     and D-pad/TV focus maps for Home, Library, Search and Player. Keyboard: `/` opens search, `Esc`
     closes, space toggles playback. (These carry forward the earlier "large screens and TV" scope.)
9. **Accessibility.**
   - Persian content descriptions for every icon-only action, minimum 48 dp touch targets including
     scaled controls, focus order, screen-reader labels for status pills and progress, and no
     colour-only meaning.
10. **Motion.**
    - Motion explains state changes only (sheet, overlay, reveal) under the shared durations;
    reduce-motion is respected; no infinite decorative loops; the prism gradient stays static.
11. **Performance.**
    - Frame-time budgets for list scrolling, search and player overlay; no per-keystroke
      re-normalization; no oversized recomposition; measured on the mid-range 2024–2025 target.

Acceptance for Phase 7 (all required before it is called done):

- Every screen in the app uses the shared foundation; no orphaned one-off components remain.
- RTL/Persian and Latin-run isolation verified on every affected surface.
- Contrast, touch targets and focus order verified, with pure checks in unit tests where possible.
- Device/emulator QA across phone, tablet and (if hardware is available) TV, recorded in the
  verification ledger. Compilation alone is not acceptance.
- No capability claim is added or upgraded by the redesign; the truthful catalog is unchanged in
  meaning.

Phase 7 must not change packages, versions, schemas, permissions, signing or release configuration
unless a later explicit release step authorizes it.

### Phase 7 delivery status — slice 1 (2026-12-24)

Partially delivered on `development/os-6.0-media-intelligence-20261223` (base
`b3df09ad7563bb9e60d31e35c326ca85f4add64d`). Ledger:
`docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md`.

Delivered in slice 1:

- One header body (`Os6PageHeader`) behind `AuroraPageHeader` and `OsAuroraToolbar`; one section
  heading (`OsSectionHeader`) behind the rail/eyebrow heading; `OsEmptyState` → `AuroraEmptyState`,
  `OsStatusPill` → `Os6StatusPill` (new `WARNING` tone), `OsMessageCard` → `AuroraNotice`,
  `OsConfirmDialog` → `Aurora3Dialog`.
- Unified dialog vocabulary: `ui/components/Aurora3Dialog.kt` (`OsDialogTone` = confirm / warning /
  destructive). All 10 raw `AlertDialog` call sites migrated; zero raw dialogs remain.
- Unified menu vocabulary: `ui/components/Aurora3Menu.kt`; player overflow migrated.
- Player chrome token layer: `designsystem/OsPlayerChrome.kt`; the player, the audio stage and the
  overlay actions contain no raw colour literals.
- Accessibility vocabulary: `designsystem/OsAccessibility.kt` (Persian labels per action, 48 dp floor).
- Keyboard policy: `designsystem/OsKeyboardShortcut.kt`, wired to the player (Space / F / Esc).
- Latin-run isolation for the Settings → About version row.

Still open (so Phase 7 is **not** complete): raw `.dp` literals across screens, `StudioSubHeader`
deletion, non-player menus, a shared sheet component, the `/` shortcut, D-pad/TV focus maps, an icon-set
pass, performance measurement, the four Gradle gates and device/emulator QA. Nothing in slice 1 is
verified by compilation, tests, lint or a device.

### Phase 7 delivery status — slice 2 (2026-12-24)

Delivered on the same branch (start `11fe13bcb490b2930777dfa719940bc00b0eff3c`, slice-1 impl
`ce3dcd0d0cc43600f934e9e1183598f25d6b6170` proven an ancestor). Ledger:
`docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md` §9.

Delivered in slice 2:

- **Menu unification complete.** All seven remaining raw `DropdownMenu` sites migrated to
  `Aurora3Menu`/`Aurora3MenuItem` (library sort, folder sort, AI model picker, studio `VideoSelector`,
  two media "more" menus, player orientation menu). Zero raw `DropdownMenu` remain outside
  `Aurora3Menu.kt`. `Aurora3MenuItem` gained a pure `Aurora3MenuEmphasis`/`Aurora3MenuTones` vocabulary
  plus `selected`/`textMaxLines`/`textOverflow` parameters (destructive still uses `error`).
- **One shared sheet body.** New `ui/components/Aurora3Sheet.kt`; the live `PlayerSheet` and the dead
  `OsBottomSheet` both delegate to it with the previous geometry preserved (`OsRadius.sheet = 28.dp`,
  `OsSpacing.lg` padding, 560 dp scroll ceiling, 48 dp close target, reduced-motion fade/slide).
- **Menu accessibility.** Media "more" triggers announce the item name; rows keep Material button
  semantics and the 48 dp floor.
- **Header indirection reduced.** `StudioSubHeader` calls `Os6PageHeader` directly (the thin wrapper is
  retained because ~20 call sites pass trailing actions; inlining without a compiler is deferred).
- **Recon correction.** The slice-1 report's "ModalBottomSheet hosts" do not exist; sheets are custom,
  and `OsBottomSheet` had no callers. `OsSpacing` had zero references before this slice.

Still open after slice 2: raw `.dp`/`OsSpacing` adoption across screens, the `StudioSubHeader` wrapper
inlining, the `/` shell shortcut and a shell-level `Esc`, D-pad/TV focus maps (blocker: no
`tv-material`/leanback dependency, no `focusRequester`/`focusProperties`, Media3 `PlayerView` D-pad not
wired), icon-set unification, performance measurement, the four Gradle gates and device/emulator QA.
Nothing in slice 2 is verified by compilation, tests, lint or a device. Phase 7 remains **PARTIAL**;
OS 6.0 remains incomplete.

### Phase 7 delivery status — slices 3–8 (2026-12-24)

Delivered on the same branch, start `04148bea38e911007c8ae4dbc2218f15675fa798`. Ledger:
`docs/OS6.0-PHASE7-AURORA-TRANSFORMATION-REPORT.md` §10–§22. Commits: `74a24b6`, `89ab61a`,
`4c46314`, `5ecb569`, `d02b5e6`, plus the documentation commit.

- **Design tokens (slice 3).** `OsSpacing.iconGap`/`overlayInset`, new `OsStroke` scale, ordered
  `OsSizing` icon sizes; `OsPlayerChrome` carries no raw colour; 63 literal→token swaps in the shared
  component layer; `Modifier.osActionSemantics`.
- **One wrapper per concept (slice 4).** `OsTopBar`, `OsScreenHeader`, `OsAuroraToolbar`,
  `AuroraPageHeader`, `OsMessageCard`, `OsConfirmDialog` and the caller-less `OsBottomSheet` deleted;
  `StudioSubHeader` inlined at 18 call sites; the shell's private `OsContentFrame` removed and the
  design-system frame widened to `OsLayoutMetrics.CONTENT_MAX_WIDTH_DP`.
- **Keyboard + D-pad (slice 5).** Shell `/` and `Esc` wired with bubble-phase dispatch (text fields win
  by dispatch order); new pure `PlayerDpadPolicy` — no `tv-material`/leanback dependency added.
- **Iconography + a11y (slice 6).** `designsystem/OsIconography` is the single vocabulary (filled
  transport, outlined everything else, AutoMirrored for RTL); 60+ call sites migrated; `OsProgressBar`
  and `SmartTimelineBar` expose real progress semantics (the timeline is TalkBack-scrubbable).
- **Content states + spacing (slice 7).** `OsInlineTone`/`OsInlineState` separate empty, loading and
  error; `StudioEmpty` delegates and five real loading/error sites say so. Value-preserving spacing
  sweep across 32 files: `OsSpacing` references 59 → 231, raw `.dp` literals 793 → 621.
- **Performance (source level).** Two keyless lazy lists given stable keys. Measurement protocol:
  `docs/OS6.0-PERFORMANCE-PROTOCOL.md` — **protocol only, nothing measured**.

Still open: app-wide D-pad focus graph (needs `androidx.tv.material3` + TV QA), composition-time IO in
`SubtitleWorkspaceScreen`, hand-rolled layouts that still carry literals, `derivedStateOf` refinement,
real-device visual audit, the four Gradle gates and all device QA. Nothing in slices 3–8 is verified by
compilation, tests, lint or a device. Phase 7 is **implementation scope complete — verification
pending**; OS 6.0 remains incomplete.


---

## Sequencing rules

- One slice per commit series; keep playback, library and subtitle behaviour untouched unless the
  slice is about them.
- Any schema change ships with migration tests in the same commit.
- Any new dependency needs a written justification and a size/performance note.
- Models never enter the APK; they are optional consented downloads.
- Never modify `main`, shared OS 4.1, OS 5.1 integration, OS 5.2 feature, PR #11, release branches or
  signing configuration.
