# OS 6.0 Phase 4 — Media AI that is real

Date: 2026-12-24
Branch: `development/os-6.0-media-intelligence-20261223`
Base: `0df688a1808fb080d87bc06a08f34ebefb890222` (Phase 3)
Installed `versionName` is unchanged (`4.1.0`); no release step was performed.

This increment implements only Phase 4 of
[`OS6.0-IMPLEMENTATION-ROADMAP.md`](OS6.0-IMPLEMENTATION-ROADMAP.md). It does **not** complete
OS 6.0, and by explicit user decision it was **not compiled, tested, linted or device-QA'd**.

---

## 1. What changed

| Area | File | Change |
| --- | --- | --- |
| Full-text cue index | `ui/os6/CueFullTextIndex.kt` (new) | Immutable folded snapshot with character 3-gram postings, exact legacy verification, cue ids |
| Search integration | `ui/os6/MediaIntelligenceIndex.kt` | Cue matching delegated to the full-text index; dialogue hits now carry a cue position |
| Hit model | `ui/os6/MediaIntelligence.kt` | `IntelligenceDialogueHit.cueIndex` + derived `cueId` |
| Chapter editing | `feature/player/ChapterEditing.kt` (new) | Cue-aligned `ChapterPlan` with rename/split operations and explicit rejections |
| Chapter UI | `ui/studio/SearchAndChapters.kt` | Rename dialog and split-at-cue action on the existing Studio chapter page; session-scoped overlay |
| Summary grounding | `studio/SummaryGrounding.kt` (new) | Every displayed summary sentence resolves to real cue ids in the exact transcript |
| Summary UI | `ui/studio/AiStudioScreen.kt` | Grounded sentences with cue references, dropped-line count, honest unavailable state |
| Capability catalog | `os4/OsFeatureCatalog.kt` + `app/src/test/resources/os4-capability-matrix.json` | Three truthful entries: `search.cue.fulltext`, `assistant.summary.grounded`, `playback.chapters.edit` |

No dependency, permission, signing, release, package or schema change. No generative chat, no
fabricated scene detection, no translation-quality claim.

## 2. Full-text cue index (A)

`CueFullTextIndex` is built once per `(library, transcript)` snapshot. Build folds every cue with
the existing `DialogueSearch.fold` (Persian/Arabic letter folding, `ي`/`ى`→`ی`, `ك`→`ک`, Arabic-Indic
and Persian digits→ASCII, ZWNJ/format marks removed, Latin lower-cased, whitespace removed) and stores
character 3-gram postings.

A query folds only the query string, intersects postings for its long tokens to get candidate cue
positions, then verifies each candidate with the **unchanged** legacy predicate and scoring:

- every distinct query token must appear as a substring of the folded cue;
- score = matched tokens × 10 + 30 phrase bonus + 5 playable bonus;
- ties break on cue start, then media URI, with stable snapshot order.

Consequences:

- Recall is identical to the previous linear scan for every query; a parity test compares the index
  against a reference scan on a mixed corpus.
- Ranking and limits are unchanged, so no existing search behaviour is altered.
- Queries made only of 1–2 character tokens cannot use 3-gram postings and fall back to scanning the
  snapshot, which keeps short queries correct.
- Each hit exposes `cueIndex` (position in the stored `VideoTranscript.cues`) and a `cueId` of the
  form `<normalized media URI>#<cue index>`, plus the real `startMs`/`endMs`.
- Vault media remains excluded at build time: vault videos and `osvault://` transcript keys never
  enter the index, so global search cannot leak private media.

Budget: the index keeps one folded string per cue (already retained before this change) and one
posting array per distinct trigram. On a 5,000-cue library that is a few thousand small arrays; no
new per-keystroke normalization and no per-keystroke allocation beyond candidates and the result
list. The index is a snapshot: the screen still rebuilds it with `remember(videos, transcripts)`.

## 3. Chapter editing (B)

`ChapterPlan` stores the cue start/end times it was built from and represents every chapter as a
contiguous cue-index slice. Construction validates that chapters are contiguous, cover the whole
transcript, start exactly at their first cue and end exactly at their last cue.

`ChapterEditor` supports exactly two operations:

- **rename**: trims the title, rejects blank and over-80-character names instead of truncating.
- **split**: the split point must be the first cue of the new chapter and lie strictly inside the
  chosen chapter. Splitting at the chapter's first cue, outside the chapter, at a stale transcript or
  at a duplicate start time that would not advance the timeline is rejected with a specific reason.

Neither operation changes cue timing or the stored subtitle. The resulting plan can produce
`SmartTimeline` markers through `toTimeline`, and the Studio chapter page uses its boundaries for
jumps. Editing lives on that one page; subtitle attachment and cue editing are untouched.

Chapter edits are a **session-scoped presentation overlay**, not persisted data. This is why the
catalog entry `playback.chapters.edit` is `PARTIAL`: the operations are real, but a re-open rebuilds
chapters from the transcript. Persisting them would need a new store and migration tests, which this
phase deliberately avoids.

## 4. Summary grounding (C)

`SummaryGrounding.ground` re-resolves every candidate summary line against the exact transcript:

1. the line timing must equal a cue's start and end;
2. the whitespace-collapsed line text must equal that cue's text;
3. the emitted sentence cites every matching cue position and copies the cue's own text and timing.

Lines that fail are dropped with a reason (`EMPTY_TEXT`, `TIMING_MISMATCH`, `TEXT_MISMATCH`) and
counted in the UI. If nothing survives, `GroundedSummary.isAvailable` is false and the studio shows
an honest "no sentence could be cited" state instead of a summary. The extractive ranking itself is
unchanged (`TranscriptInsights.summarizeTranscript`); grounding is an additional check, not a new
generator.

## 5. Semantic search stays unavailable (D)

No licensed embedding model, tokenizer or vocabulary is bundled or downloadable in this branch, there
is no in-app install path for them, and the ONNX vector engine is not wired to live search. The
catalog therefore keeps `search.embedding` as `UNAVAILABLE` with its blocker, and live search is
labelled lexical everywhere.

Enabling requirements, all of which must be true before the capability may be advertised:

1. A model with a licence that permits redistribution/use in this app is selected and its size,
   checksum and language coverage are recorded.
2. The model file and tokenizer vocabulary ship as an optional, consented HTTPS download with
   structure validation and a delete path; nothing is bundled in the APK.
3. `OnnxEmbeddingEngine` + `EmbeddingIndex` are wired into the live search path (index build and
   query), with a migration path for existing transcripts.
4. Hybrid ranking (vector + BM25) is evaluated against the lexical baseline and its results are
   labelled honestly in the UI.
5. Device verification records real index build time, memory and query latency on the target phone.

Until all five hold, the honest state is "lexical search only".

## 6. Tests authored, not executed

User decision: defer app/device testing until the complete OS 6.0 build is assembled. Therefore no
Gradle task, unit test, lint, instrumentation test, emulator or device check was run for this phase.

Authored test sources:

- `app/src/test/java/com/path/player/ui/os6/CueFullTextIndexTest.kt` — Persian/Arabic letter and digit
  folding, ZWNJ/case recall, real cue index/timing, ranking parity against a reference linear scan,
  short-token fallback, limits, snapshot reuse, vault exclusion, cue-id mapping.
- `app/src/test/java/com/path/player/feature/player/ChapterEditingTest.kt` — chapter boundaries from
  pauses, contiguity, rename timing preservation, blank/over-long rejection, split at valid and
  invalid boundaries, stale source, duplicate-start rejection, boundary listing, deterministic
  renames, timeline markers.
- `app/src/test/java/com/path/player/studio/SummaryGroundingTest.kt` — supported sentences carry real
  cue ids, fabricated text and timing mismatches are dropped, all-dropped is unavailable, extractive
  summary ids stay inside the transcript, duplicate slots cite every id, limits and whitespace
  handling.

No schema changed, so no migration test was added; the existing `LibraryMigrationTest` continues to
cover transcript JSON loading.

## 7. Known limitations

- Search remains lexical (folding + substring tokens). No stemming, no synonyms, no embeddings.
- Chapter edits are not persisted and do not modify the subtitle file; they reset on transcript
  change or when the studio screen is reopened.
- Grounding is exact-match against cue timing and text. A future editor that rewrites a summary line
  would be dropped, by design, until that rewrite is itself traceable.
- Compose rendering, RTL layout, the new dialog, and the split button are unverified on a device.
- The capability snapshot was regenerated with a generator that reproduces the committed JSON
  byte-for-byte before the edit; the Gradle snapshot test itself was not run.
