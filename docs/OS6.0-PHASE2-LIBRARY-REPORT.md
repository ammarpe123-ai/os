# OS 6.0 — Phase 2: Library resilience and scale

Date: 2026-12-23
Branch: `development/os-6.0-media-intelligence-20261223`
Starting HEAD: `3870f9537288bf1553d692cfeb8f30dd2a713e1e`

This is the Phase 2 slice of `docs/OS6.0-IMPLEMENTATION-ROADMAP.md`. It is an implementation and
verification report, not a product-completion claim. Device QA is **pending** (no emulator or
physical device in this environment).

---

## 1. What changed and why

### A. Search index — `app/src/main/java/com/path/player/ui/os6/MediaIntelligenceIndex.kt` (new)

The Phase 0 search re-ran `normalizeLibrarySearchText` on every title and `DialogueSearch.fold` on
every cue for each keystroke. On a large library that is thousands of string rebuilds per character.

The new `MediaIntelligenceIndex` is an immutable snapshot that precomputes, once per
(library, transcript) snapshot:

- each video's normalized title, normalized relative path, normalized URI and RTL-safe context line;
- each cue's folded text plus its real `startMs`/`endMs`, media URI and playable flag.

A query folds the query once, splits it into tokens, and does `contains` checks against the
precomputed strings. The ranking and tie-breaks are identical to the previous implementation:
- titles: exact `100`, prefix `60`, all-token `40`, else `20`; then `lastModified` descending;
- dialogue: `matched*10 + phraseBonus(30) + hasVideo(5)`; then `startMs`, then `mediaUri`.

`MediaIntelligenceSearch.search(...)` remains as a one-shot wrapper (`build(...).query(...)`) so
existing callers and tests keep the same result type and behaviour. The screen now builds the index
once and reuses it.

**Invalidation / rebuild semantics.** The index is a pure snapshot. The screen keys
`remember(videos, transcripts)` on the two inputs, so a rescan, a new transcript map or a transcript
revision rebuilds it. `MediaIntelligenceIndex.snapshotKey(videos, transcripts)` exposes the same idea
as a comparable value: it mixes normalized URIs, `lastModified`/`sizeBytes`, and per-transcript
`updatedAtMs`/cue count/cue timing/text. Watched state is a query parameter, so a history change does
not rebuild the index. Vault items are excluded on both the title and transcript side at build time.

**Memory.** The index stores one folded copy per cue plus a reference to the original cue (which the
screen already holds), not a second raw transcript. Folded text is the minimum needed to avoid
re-folding on each keystroke.

**Honesty.** This is still lexical: all query tokens must appear as substrings. It is not an
embedding model, an inverted postings list or semantic search, and is labelled accordingly.

### B. Series/episode grouping — `app/src/main/java/com/path/player/library/SeriesModel.kt` (new)

- `detect(fileName): SeriesDetection?` recognizes a single unambiguous `SxxEyy` / `S01 EP02` /
  `1x03` / `Season N Episode M` marker. It returns null when there is no marker, when the season or
  episode is out of range, or when two different markers disagree (for example `S01E02` vs `1x05`).
  Persian (۰-۹) and Arabic-Indic (٠-٩) digits are folded to ASCII before matching. A resolution-like
  `1920x1080` is not treated as an episode.
- `refine(parsed, fileName)` upgrades a Persian-digit release the general parser classified as a
  movie, and leaves an already-classified episode or a plain movie unchanged.
- `groupSeries(entries)` groups by normalized title + season with a total, stable order
  (episode → display name → most-recently-modified → URI). It keeps duplicate episode files, keeps
  the original `LibraryVideo` identity, and returns a corrected `ParsedMediaTitle` for upgraded
  episodes so `episodeLabel()` is truthful.

`MediaLibraryGrouping.groupSeries` now delegates to `SeriesModel.groupSeries`, so there is one
implementation.

### C. Integration

- `ui/LibraryScreen.kt`: classification runs `SeriesModel.refine` before grouping, and the `SERIES`
  filter groups through `SeriesModel`. Selection, sort, folders, playlists, paging and accessibility
  are unchanged; only the classification of Persian-digit episodes and the grouping engine changed.
- `ui/LibraryHubScreen.kt`: when unambiguous series exist, a single read-only `Os6StatusPill` shows
  "N سریال • M قسمت". It does not change navigation, filter or selection state.
- `ui/MediaIntelligenceScreen.kt`: builds the index once and queries it per keystroke.

## 2. Persistence decision

**No schema change and no migration were required.** Series grouping and the search index are pure
runtime derivations; no new field is persisted. Adding a versioned migration here would have been
unnecessary risk.

To make the decision testable, `app/src/test/java/com/path/player/library/LibraryMigrationTest.kt`
exercises the existing `StudioStore` transcript schema with legacy and hostile inputs:
- a legacy transcript JSON without provenance fields still loads (optional fields null);
- unknown forward-compatible fields (e.g. `schemaVersion: 99`) are ignored, not fatal;
- a malformed file is skipped and a good file is not deleted or reset;
- vault transcript files are never loaded from plaintext storage;
- an unsupported `source` enum falls back to `IMPORTED`;
- saving a new transcript leaves legacy files intact;
- series grouping is deterministic across input order (no persisted fields needed).

## 3. Tests

| Test | Tests | Focus |
| --- | --- | --- |
| `ui/os6/MediaIntelligenceIndexTest` | 18 | empty/large library, duplicate titles, URI normalization, cue boundaries, all-token match, vault exclusion, watched casing, caps, snapshot-key invalidation, parity with the one-shot search, 5,000-cue correctness |
| `library/SeriesModelTest` | 19 | ASCII + Persian + Arabic-Indic markers, ambiguous conflicting markers, out-of-range, resolution false-positive, refine upgrade/no-op, deterministic ordering, duplicate files, case-insensitivity, identity preservation, empty library |
| `library/LibraryMigrationTest` | 7 | legacy/forward-compatible/malformed/vault transcript JSON, enum fallback, no destructive reset, persistence-free grouping |
| `ui/os6/MediaIntelligenceIndexBenchmarkTest` | 1 | 5,000-cue query correctness + reported latency (no wall-clock assertion) |

Existing suites remain green, including `MediaIntelligenceTest`, `MediaLibraryGroupingTest`,
`LibraryBrowseModelTest`, `AuroraLibraryModelTest` and `StudioStoreTest`.

## 4. Benchmark methodology and result

`MediaIntelligenceIndexBenchmarkTest` builds 50 transcripts × 100 cues = 5,000 cues, builds the index
once, runs 100 warm-up queries, then 200 timed single-token queries (`"ویژهٔ هدف"`). It prints the
build time and the median/p95/max query time, and asserts only correctness (the known hit returns the
correct cue time). It deliberately does **not** assert a wall-clock bound, so shared CI hardware
cannot make it flaky.

Measured on this container (JDK 17 toolchain, 4 vCPU):

```
MediaIntelligenceIndex 5k-cue benchmark:
build=27.70ms warmup=100 samples=200 median=0.363ms p95=0.561ms max=0.669ms
```

The per-keystroke query is ~0.36 ms median, far below the 16 ms target. Index construction is a
one-time ~28 ms per snapshot, paid on a rescan or transcript reload, not per keystroke. These numbers
are host-specific; the target is a goal, not a device guarantee.

## 5. Quality gates (actual results)

- Focused tests: PASS (18 + 19 + 7 + 1, 0 failures)
- `:app:testDebugUnitTest`: PASS — 192 classes, 1398 tests, 0 failures, 0 errors, 0 skipped
- `:app:lintDebug`: PASS — 0 errors, 94 warnings, 14 hints; no issue in any touched file
- `:app:compileDebugAndroidTestKotlin`: PASS (instrumented tests were **not** executed)
- `:app:assembleDebug`: PASS
- `:app:testReleaseUnitTest`: PASS — 192 classes, 1398 tests, 0 failures
- `:app:assembleRelease`: PASS

Delta from Phase 1 (188 classes / 1353 tests): +4 classes, +45 tests.

The full command transcript is in `docs/OS6.0-VERIFICATION.md` (§ Phase 2).

GitHub CI did **not** run for this branch: `.github/workflows/android-ci.yml` only triggers on push
to `main`/`redesign/**`/`openhands/**`, and the Actions API reports 0 runs for
`development/os-6.0-media-intelligence-20261223`. All gate results here are local agent runs, not
independently reproduced CI.

## 6. APK

```
app/build/outputs/apk/debug/app-debug.apk
size   179,434,514 bytes (~171 MiB)
sha256 e611659843ade0df4242fd328a259fec8657503b21f9088b033bfa08472fb46e
signing debug-signed (CN=Android Debug)

app/build/outputs/apk/release/app-release-unsigned.apk
size   170,558,115 bytes
sha256 c1cab788a8ca934b34ef9c61eb2d5e82aa1279f09b7dad3fb490653d6425cce3
signing unsigned (no signing key in repo)
```

No dependency, version, package, schema, permission or signing change.

## 7. Known limitations

- Search is lexical (all-token substring). It does not understand synonyms, stemming or semantics.
- `SeriesModel.detect` is conservative by design. A file the general parser already classified as an
  episode is still grouped by that classification even if a later conflicting marker is present; the
  strict gate (`detect`) reports null for such names, but grouping does not hide files the library
  already shows.
- Series grouping now also uses folder patterns (single season segment + explicit episode marker +
  parent title); see the additive completion section. It still refuses to guess: anything that
  looks episodic but cannot be resolved is reported as ambiguous and left ungrouped.
- No persisted index. It is rebuilt in memory per snapshot; there is no cross-process cache.
- **Device QA pending**: on-device typing latency, RTL rendering of the series pill, D-pad/accessibility
  on the new pill, and grouping on real provider file names are not verified.

---

## 8. Additive completion (2026-12-23, later pass)

A second pass added the three mission items the first pass left out. It builds on the commits above;
no earlier code or test was removed.

### A. Folder-assisted series detection — `library/SeriesModel.kt`

- New `detect(fileName, relativePath)` and `refine(parsed, fileName, relativePath)` overloads. They
  are only consulted when the file name alone has no complete marker. Folder assistance requires:
  exactly one path segment naming a season (`Season 2`, `S02`, `فصل ۲`), an explicit episode marker
  in the file name (`E05`, `EP5`, `Episode 5`), and a parent folder that supplies the series title.
- `groupSeries` now passes each video's `relativePath`, so a folder-classified episode is grouped.
- `ambiguousEntries(entries)` and `looksEpisodic(video)` report files that look episodic but could
  not be resolved. A bare trailing number is never an episode; conflicting markers, two season
  folders, or a season folder with no parent title stay ungrouped.
- Existing filename-only behaviour and all 19 existing `SeriesModelTest` cases are unchanged.

### B. Index-backed library browse — `ui/LibraryBrowseModel.kt`, `ui/LibraryScreen.kt`

- New `LibraryBrowseIndex` (built by `LibraryBrowseModel.index(entries)`): precomputes the normalized
  `displayName + parsed title` text once per snapshot and narrows candidates with character 3-gram
  postings, then runs the same contains/filter/sort pipeline. Queries under three characters fall
  back to the full set. Results are identical to `LibraryBrowseModel.apply` (parity test covers every
  query × filter × sort × direction).
- `LibraryScreen` now builds the index with `remember(classified)` and applies it per keystroke.

### C. Series tab in the library hub — `ui/LibraryHubScreen.kt`, `ui/LibraryScreen.kt`

- New `LibraryHubMode.SERIES` tab backed by `SeriesOverviewScreen`: series/season/episode counts,
  expandable season cards (`SeriesGroupCard`), loading/error/empty states, and an honest count of
  ambiguous files. Existing folder-first navigation and callbacks are unchanged.

### D. Tests and gates

- New `SeriesModelFolderTest` (7): folder season + marker, Persian season folder, filename precedence,
  folder grouping, ambiguous corpus (two seasons, no parent title, marker without season, conflicting
  markers, titleless complete marker, season-only), plain movies, grouped-not-ambiguous.
- New `LibraryBrowseIndexTest` (3): full parity with `LibraryBrowseModel.apply`, snapshot
  immutability, short-query fallback.
- Full suite: **194 classes / 1408 tests, 0 failures, 0 errors, 0 skipped** (was 192 / 1398).
- `:app:lintDebug` 0 errors / 94 warnings; no issue in any changed file.
  `:app:compileDebugAndroidTestKotlin` and `:app:assembleDebug` pass.
- Debug APK: `179,467,282` bytes, SHA-256
  `39c6447ac609b77d5229a29e396664b62afcb2e14ef9b0178656c22646b17196`.
- 5k-cue benchmark (existing harness): median `0.247 ms`, p95 `0.498 ms`, max `0.604 ms`,
  build `30.07 ms` — well under the 16 ms target. Target is recorded, not asserted.

### E. Still not done

- Device QA is still pending for the series tab layout, expandable rows, ambiguous notice and typing
  latency on a real provider.
- The intelligence index remains an all-item `contains` scan over precomputed text (no postings); the
  library browse index does use postings. Neither is persisted.
