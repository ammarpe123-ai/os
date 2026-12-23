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

## Phase 2 — Library resilience and scale

Goal: search and browsing stay fast and correct on large libraries.

Work:
1. `ui/os6/MediaIntelligenceIndex.kt` — precomputed normalized index for titles and cues, built once
   per transcript load; query does token lookup, not full re-normalization.
2. `library/SeriesModel.kt` — deterministic series/episode grouping from folder + name patterns, with
   a pure test corpus and no guessing when the pattern is ambiguous.
3. `library/LibraryMigration.kt` — versioned migration for any new persisted field; migration tests
   with legacy JSON fixtures. No destructive reset.
4. `ui/LibraryScreen.kt`, `ui/LibraryHubScreen.kt` — surface series groups and index-backed search.
5. Tests: `MediaIntelligenceIndexTest`, `SeriesModelTest`, `LibraryMigrationTest`.
6. Acceptance: 5k-cue search under 16 ms on JVM micro-benchmark; no duplicate row after migration.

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
