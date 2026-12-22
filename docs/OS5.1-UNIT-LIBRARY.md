# OS 5.1 — UNIT LIBRARY audit (2026-12-22)

Independent adversarial bug hunt for the **library** scope: MediaStore/SAF scanning and
permissions, library persistence, playlists/queue/history, media identity/URI handling outside
Vault crypto, folder browsing, metadata and search.

- Source: `openhands/os-4.0-advanced-engines-ecosystem-20261216` at
  `2a944861ca6dd6c93564a876df40b81e35f8896b` (verified with `git rev-parse HEAD` before work).
- Audit branch: `audit/os51-unit-library` (created from that exact commit).
- Code + test commit: `40509296ec5ba89973192e63bdd118c21d970872` (see `git log audit/os51-unit-library`).
- The documentation commit that adds this file is the audit branch tip; its SHA is
  `git rev-parse audit/os51-unit-library`.
- PR #11, `main`, the shared source branch and other units' branches were not touched.
- No version, schema, permission, dependency, signing or release setting changed.

---

## Confirmed defects fixed (6)

### L-1 (Medium) — Library bulk selection was unreachable after the AURORA redesign

**Reproduction.** Library → «همهٔ ویدیوها» → long-press a card.

**Observed.** Nothing happens. `LibraryScreen` declared
`var selectionMode by rememberSaveable { mutableStateOf(false) }` and only ever assigned
`false` (`git show <base>:app/.../LibraryScreen.kt | grep selectionMode` → four assignments, all
`false`). The `OsSelectionBar` block, `onToggleSelection`, and the bulk
favourite/unfavourite/playlist actions were therefore dead code: there was no way to enter
selection mode. `FoldersScreen` (folder detail) still has its toolbar toggle, so the same
capability existed in one surface and silently vanished in the other.

**Root cause.** `AuroraPageHeader` replaced the previous header, and its `actions` slot was never
given the `Icons.Outlined.SelectAll` toggle that `FolderDetail` kept.

**Fix.** `AuroraLibraryModel.presentation` now owns the decision
(`selectionToggleVisible = totalCount > 0`, `selectionBarVisible = selectionMode && totalCount > 0`),
`presentation()` takes `selectionMode`, and `LibraryScreen` renders the toggle in the toolbar and
the bar from those flags.

### L-2 (Low) — An empty library rendered two contradictory empty states

**Reproduction.** Revoke media permission (or clear the library) → open «همهٔ ویدیوها».

**Observed.** The correct empty card ("دسترسی به رسانه داده نشده" / «اسکن ویدیوهای دستگاه»)
was rendered, and immediately below it a second card claimed "نتیجه‌ای پیدا نشد — فیلتر فعلی
نتیجه‌ای ندارد" with a «پاک‌کردن فیلترها» action that could not change anything.

**Root cause.** The library-empty card was gated on `state.videos.isEmpty()`, but the
no-results card was gated on `filtered.isEmpty()` alone, which is also true when the library
itself is empty.

**Fix.** `AuroraLibraryPresentation.emptyStateVisible` (`totalCount == 0 && !isIndexLoading`) and
`noResultsVisible` (`totalCount > 0 && resultCount == 0`) are mutually exclusive; the screen
renders each from its flag.

### L-3 (Low) — The DUPLICATES chip always read «تکراری‌ها • ۰»

**Reproduction.** Library containing two copies of the same file, size and name identical →
look at the filter chips before opening the DUPLICATES filter.

**Observed.** Count `۰`. After selecting DUPLICATES the count became correct.

**Root cause.** `LibraryScreen` computed the groups conditionally:
`if (filter == LibraryFilter.DUPLICATES) DuplicateDetector.findGroups(state.videos) else emptyList()`,
so the chip count and the reclaimable-size summary described the *filter*, not the library.
`DuplicateDetector.duplicateUris(...)` existed but had no caller.

**Fix.** Groups and URIs are derived from `state.videos` unconditionally, and the derivation now
lives in `AuroraLibraryModel.duplicateUris(videos)` — an API with no filter parameter, so the
regression cannot come back through the same shape.

### L-4 (Low/Medium) — A stale selection could be applied to a bulk action

**Reproduction.** Select two videos in «همهٔ ویدیوها» → rescan/delete one of them → press the bulk
favourite button.

**Observed.** `selectedUris` was never pruned in `LibraryScreen`, so the deleted URI was written
into `os_library_favorites` (or into a playlist) and stayed there as a dead reference, which the
library then counted. `FoldersScreen` already pruned its selection
(`LaunchedEffect(detailUris)`), so behaviour differed between the two surfaces.

**Fix.** `LibraryBrowseModel.pruneSelection(selected, available)` (pure) plus a
`LaunchedEffect(libraryUris)` in `LibraryScreen`, mirroring the folder detail.

### L-5 (Low) — Favourite counts included URIs of files that no longer exist

**Reproduction.** Favourite a video, delete it from the device, rescan, open the library.

**Observed.** Header said «N علاقه‌مندی» and the stat strip «علاقه‌مندی N» using
`state.favorites.size`, while the FAVORITES chip and the favourites shelf (which use live
videos) showed fewer. `os_library_favorites` is never pruned, so the gap is permanent.

**Fix.** `LibraryHubScreen` header and the `LibraryScreen` stat strip use
`state.favoriteVideos.size` — the same live list the chips already use.

### L-6 (Low/Medium) — Metadata: `S01 EP02` / `S01EP02` episodes were classified as movies

**Reproduction.** `MediaTitleParser.parse("Friends.S01.EP02.mkv")`.

**Observed.** `kind=MOVIE`, `title="Friends S01 EP02"` (verified with a throwaway probe test).
Consequences: the episode is missing from the SERIES filter and the season grouping, and
`SeriesProgressResolver` never offers it as a next episode. `Show S01 EP02.mkv` and
`Show.S01EP02.mkv` behaved the same.

**Root cause.** The episode pattern required a bare `E` immediately followed by digits
(`S(\d{1,2})[ ._\-]*E(\d{1,3})`), so the very common `EP` marker never matched.

**Fix.** `EP?` — `S01E02`, `S01.E02`, `S01EP02` and `S01 EP02` now share one path. Text after the
marker (`S01.EP02E03`) is still ignored.

### L-7 (Low/Medium) — Metadata: track classification depended on the device locale

**Reproduction.** Set the device language to Turkish, open a video, inspect the preflight
analysis.

**Observed.** `MediaFileAnalyzer` did
`format.getString(MediaFormat.KEY_MIME).orEmpty().lowercase()` (default locale). Under `tr`,
`"VIDEO/MP4"` lowercases to `"vıdeo/mp4"` (dotless ı), so `startsWith("video/")` is false: every
track becomes `MediaTrackKind.OTHER`, `findDecoderForFormat` is skipped, and the report claims
zero video/audio tracks and zero unsupported tracks. The same defect class was already fixed in
`MediaFolderScanner` (OS 3.1 ledger, #13) but survived here.

**Fix.** Pure `mediaTrackKindOf(mime)` with `lowercase(Locale.ROOT)`; the analyzer calls it and
lowercases the MIME with `Locale.ROOT`.

**Overlap note.** `MediaFileAnalyzer.kt` is a metadata analyzer consumed by the player preflight
panel. It is outside player UI and subtitle/translation code, but a PLAYER-unit audit could
plausibly claim it. If both units touch it, keep this version: it is the minimal
`Locale.ROOT` + pure-helper change and adds no behaviour.

---

## Audit evidence for areas that needed no change

Checked and found correct (no defect, so no change and no invented test):

- `LibraryBrowseModel.apply` — search normalization, filter/sort/direction, deterministic
  tie-breakers (a reversed list flips tie order but stays deterministic, which matches the
  documented "stable tie-breaker" intent).
- `FolderBrowseModel` — volume + full-path identity, `Movies/` vs `Movies` merge, hidden
  `._`/`.` path filtering, SAF provider-URI separation for null-volume entries, `allVideosEntry`
  ordering.
- `DuplicateDetector` — 64 KiB floor, extension-insensitive normalized name, exact size,
  `minGroupSize` guard, reclaimable bytes.
- `MediaIdentity` / `MediaLibraryReconciler` / `MediaStoreSyncPolicy` /
  `MediaScanCompletenessPolicy` / `LibraryResultPaging` — identity parsing, FULL vs PARTIAL
  reconcile (PARTIAL preserves undiscovered rows, FULL replaces), topology-change → PARTIAL,
  generation-based skip decisions, page bounds.
- `LocalPlaylistPolicy` / `LocalPlaylist` invariants — trimmed unique names, control characters,
  50 playlists / 1000 items / 2048-char URI bounds, duplicate add is idempotent, `moveVideo`
  rejects out-of-range indices, `updatedAtMs` never regresses below `createdAtMs`.
- `PlaylistQueuePolicy` — blank/duplicate URIs dropped, initial index fallback, end-of-queue
  returns `null` (stop, never wrap).
- `MediaStoreVideoScanner.deriveRelativePathFromData` / `deriveVolumeFromData` for
  `/storage/emulated/0/...`, `/storage/<uuid>/...`, relative `DATA` values and directory-only
  values.
- `MediaPreviewFormatter.duration` — `null`, `0` and negative values render nothing.

## Known residual risks (not fixed, by design or out of scope)

- Dead favourites/playlist entries are still persisted; only the *display* is corrected (L-5).
  Pruning storage on rescan would need a product decision (a detached SD card must not delete
  favourites).
- `PlaylistQueuePolicy` does not repeat the queue when it ends. Intentional (no wrap), listed so
  nobody reads it as a bug.
- `MediaTitleParser` still classifies a file named only `S01E01.mkv` (no series name) as a movie;
  there is no title to group on, so this stays.
- UI fixes L-1…L-5 are verified by compilation, JVM model tests and code review only. **No device
  or emulator QA was performed in this environment** (`/dev/kvm` absent); tap behaviour,
  RTL layout and TalkBack labels for the restored selection toggle need a device pass.

## Verification (exact commands, run from `/workspace/project/os`)

```
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home

./gradlew --no-daemon :app:testDebugUnitTest \
    --tests '*AuroraLibraryModelTest' --tests '*LibraryBrowseModelTest' \
    --tests '*MediaTitleParserTest' --tests '*MediaFileAnalyzerModelTest'
# BUILD SUCCESSFUL

./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug \
    :app:compileDebugAndroidTestKotlin :app:assembleDebug
# BUILD SUCCESSFUL in 4m 15s (75 actionable tasks)
```

- `:app:testDebugUnitTest` — **1208 tests, 0 failures** (baseline 1199; +9 new regression tests).
- `:app:lintDebug` — **0 errors**, 93 warnings (unchanged baseline count; no warning in any
  file touched here).
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL (instrumented sources still compile;
  they were not run: no emulator/device).
- `:app:assembleDebug` — BUILD SUCCESSFUL,
  `app/build/outputs/apk/debug/app-debug.apk` (debug-signed).

## Regression tests added

| Test | Locks |
| --- | --- |
| `AuroraLibraryModelTest.bulk selection is reachable and its bar follows the mode` | L-1 |
| `AuroraLibraryModelTest.an empty library shows only the library empty state` | L-2 |
| `AuroraLibraryModelTest.a filtered-out result does not stack a second empty state` | L-2 |
| `AuroraLibraryModelTest.restoring the saved index suppresses the empty state` | L-2 |
| `AuroraLibraryModelTest.duplicate chip counts the library before any filter is applied` | L-3 |
| `LibraryBrowseModelTest.pruning a selection drops only uris that left the library` | L-4 |
| `MediaTitleParserTest.parsesSeasonWithEpMarker` | L-6 (fails on the old `E`-only pattern) |
| `MediaTitleParserTest.extraTextAfterTheEpMarkerIsIgnored` | L-6 |
| `MediaFileAnalyzerModelTest.trackKindClassificationIsLocaleIndependent` | L-7 (fails if `mediaTrackKindOf` drops `Locale.ROOT`) |

L-5 has no JVM test: it is a one-line call-site fix (`state.favorites.size` →
`state.favoriteVideos.size`) in two composables, covered by compilation and review only.

## Files changed

- `app/src/main/java/com/path/player/ui/LibraryScreen.kt`
- `app/src/main/java/com/path/player/ui/LibraryHubScreen.kt`
- `app/src/main/java/com/path/player/ui/LibraryBrowseModel.kt`
- `app/src/main/java/com/path/player/ui/aurora2/AuroraLibraryModel.kt`
- `app/src/main/java/com/path/player/library/MediaTitleParser.kt`
- `app/src/main/java/com/path/player/MediaFileAnalyzer.kt`
- `app/src/test/java/com/path/player/ui/aurora2/AuroraLibraryModelTest.kt`
- `app/src/test/java/com/path/player/ui/LibraryBrowseModelTest.kt`
- `app/src/test/java/com/path/player/library/MediaTitleParserTest.kt`
- `app/src/test/java/com/path/player/MediaFileAnalyzerModelTest.kt`

This is not a bug-free claim. Counts above refer only to defects fixed in this audit.
