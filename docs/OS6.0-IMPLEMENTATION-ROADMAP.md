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

## Phase 6 — Large screens and TV

Work:
1. D-pad focus map for Home, Library, Search, Player.
2. Responsive rail already exists; verify search and intelligence screens on rail layout.
3. Keyboard: `/` opens search, `Esc` closes, space toggles playback.
4. Device/TV QA required.

---

## Sequencing rules

- One slice per commit series; keep playback, library and subtitle behaviour untouched unless the
  slice is about them.
- Any schema change ships with migration tests in the same commit.
- Any new dependency needs a written justification and a size/performance note.
- Models never enter the APK; they are optional consented downloads.
- Never modify `main`, shared OS 4.1, OS 5.1 integration, OS 5.2 feature, PR #11, release branches or
  signing configuration.
