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

---

## Phase 1 — Player and audio cohesion

Goal: one PRISM identity from home into playback, and a real audio surface.

Work:
1. `ui/PlayerScreen.kt`
   - Put `OsPrismMark` and a compact media title in the portrait top overlay; keep the existing single
     overlay state and floating chevron.
   - Use `Os6StatusPill` for real states only: subtitle present, transcript present, queue count.
   - Keep touch targets ≥ `MIN_TOUCH_TARGET_DP` at every control scale.
2. New `ui/AudioPlayerScreen.kt` + `feature/player/AudioSurfaceModel.kt`
   - Route selector (speaker / wired / Bluetooth) from real `AudioManager` state.
   - Audio focus state shown truthfully; pause/resume follows focus loss.
   - Equalizer/normalization controls only when the device reports support
     (`AudioEffect.queryEffects` / device capability probe). Unsupported → disabled with a reason.
3. Tests: `AudioSurfaceModelTest`, extend `PlayerQuickControlsTest` and
   `AuroraPlayerChromeModelTest`.
4. Device QA: overlay reveal, rotation, PiP, audio route change.

Out of scope: video effects, transcoding presets, fake audio "enhancers".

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
