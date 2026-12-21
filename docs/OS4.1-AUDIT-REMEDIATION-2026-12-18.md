# OS 4.1 audit remediation — 2026-12-18

Branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
Baseline audit HEAD: `74f497c0a082d0dd7190d8bcd68776d2af74779c`
Remediation commit: local branch HEAD at delivery (not pushed)
Package: `com.path.player`

This report records the confirmed findings from audit task
`b32b4081-cd91-49f4-8847-2859e6215f1f` that were remediated in this branch. PR #11
was kept open, draft and unmerged. No APK/AAB/assemble/bundle task was run.

## Guardrail verification

- Repository: `ammarpe123-ai/os`.
- Working branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`.
- The branch contains the audit baseline `74f497c0a082d0dd7190d8bcd68776d2af74779c`.
- No commit was made on `main`, no branch was created, no PR was opened, merged, closed
  or marked ready for review, and no release/tag/distribution was produced.
- All source changes are committed only on the existing feature branch. The commit is
  intentionally left unpushed: `.github/workflows/android-ci.yml` runs
  `:app:assembleDebugAndroidTest`, `:app:assembleDebug` and `:app:assembleRelease` on
  every push to `openhands/**`, then uploads the APKs. Pushing this branch would
  therefore produce APK artifacts. The branch and PR #11 are unchanged on the remote.

## Findings and fixes

| ID | Severity | Area | Status |
| --- | --- | --- | --- |
| AUD-01 | High | Diarization confidence / unknown speakers | Fixed |
| AUD-02 | High | Subtitle offset stale async apply | Fixed |
| AUD-03 | High | `ACTION_SEND_MULTIPLE` queue parsing | Fixed |
| AUD-04 | Medium | Transcoder/UI main-thread blocking and cleanup | Fixed |
| AUD-05 | High | Library index commit ordering | Fixed |
| AUD-06 | High | Empty/partial MediaStore scan handling | Fixed |
| AUD-07 | Medium | Subtitle Studio save/apply/attach semantics | Fixed |
| AUD-08 | Medium | Corrupt model manifest recovery/quarantine | Fixed |
| AUD-09 | High | Cache clearing while work is active | Fixed |
| AUD-10 | High | Unreadable plugin registry recovery | Fixed |
| AUD-11 | Medium | Translation chunking/recovery | Fixed |
| AUD-12 | Medium | Inert clickable surfaces / accessibility semantics | Fixed |
| AUD-13 | High | ASR resume duplicate word | Fixed |
| AUD-14 | High | Diarization timestamp drift | Fixed |
| AUD-15 | Medium | PiP aspect ratio from real media size | Fixed |
| AUD-16 | Medium | Wake/screen-on lifecycle | Fixed |
| AUD-17 | Medium | History quarantine on explicit clear | Fixed |

### AUD-01 — diarization confidence and unknown speakers

Root cause: cluster confidence included the segment under test, so a singleton
compared with itself scored as certain. Zero vectors, silent frames and non-finite
features were not rejected consistently, and the clusterer could force a
dissimilar segment into a speaker cluster.

Fix:

- `subtitles/diarization/SpeakerEmbedding.kt` rejects empty, silent/constant,
  zero-norm and non-finite frames and returns `null` instead of a fabricated
  embedding. Centroid/cosine helpers reject unusable input.
- `subtitles/diarization/SpeakerClusterer.kt` validates every embedding, skips
  unusable vectors, uses leave-one-out confidence for real clusters, assigns
  confidence `0.0` to singletons, marks short segments unknown, and keeps
  ambiguous dissimilar segments unknown instead of forcing a merge.
- `subtitles/diarization/DiarizationPipeline.kt` keeps unknown windows explicit
  (`UNKNOWN_SPEAKER`) and only assigns a cue speaker from a confident overlap.

Tests: `SpeakerEmbeddingTest` (silence, NaN/Inf, finite frames),
`SpeakerClustererTest` (singleton, zero vectors, non-finite vectors, ambiguity,
multi-speaker separation, short-segment unknown), and
`DiarizationPipelineTest` (two speakers, cue assignment, no-overlap unknown,
silence/noise unknown).

### AUD-02 — stale subtitle-offset result

Root cause: the offset write ran asynchronously, then called `startPlayback`
using captured media/subtitle values. A media or subtitle switch during the IO
could restart the old video and overwrite the new queue.

Fix: `MainActivity.applySubtitleOffset` increments a request id, cancels the
previous job, re-checks the request id, current media URI and current subtitle
URI after the IO, and only then persists the delay and starts playback.
`feature/player/SubtitleOffsetApplyPolicy.kt` contains the pure decision so the
race is testable without sleeps.

Tests: `SubtitleOffsetApplyPolicyTest` (same request, media switch, subtitle
switch, newer request id).

### AUD-03 — `ACTION_SEND_MULTIPLE`

Root cause: only the first shared stream was used, so multi-item shares lost
items; malformed entries could also break resolution.

Fix: `MediaIntentResolver.resolveAll` resolves all `EXTRA_STREAM` entries and
ClipData items in sender order, rejects blank/unsupported/malformed entries,
removes exact duplicates, and preserves valid neighbours. `MainActivity`
persists a read grant for every resolved URI and queues all but the first in
order.

Tests: `MediaIntentResolverTest` (all URIs, order, malformed/duplicate entries,
empty input, unsafe schemes, text fallback).

### AUD-04 — transcoder and Studio main-thread work

Root cause: file deletion, metadata/extractor inspection and output validation
must not run on the main looper, and a failed or cancelled transcode could leave
partial output.

Fix:

- `services/VideoTranscoder.kt` performs file existence checks, metadata and
  extractor work on `Dispatchers.IO`, keeps Transformer start on the main
  looper, starts the progress pump only after the composition is built, deletes
  partial output on cancellation/failure with `NonCancellable`, and refuses to
  overwrite a pre-existing output file.
- `ui/studio/MediaExportScreen.kt` releases the cache lease and deletes the
  temp file on cancellation/failure, while keeping the lease for the visible
  result until the screen disposes.
- `ui/studio/AdvancedEnginesScreen.kt` probes encoder capability, reads
  metadata, probes HDR and updates plugin state off the main thread.

Tests: compile plus existing Studio tests; device transcode QA remains pending.

### AUD-05 — library index commit ordering

Root cause: persistence could apply an older scan after a newer scan, and the
snapshot and MediaStore sync tokens were not committed as one ordering unit.

Fix: `library/MediaLibraryIndex.kt` allocates a durable scan generation at scan
start and commits media rows, volume tokens, full-snapshot marker and generation
in one SQLite transaction. A generation that is not newer than the committed
generation is rejected. `MediaIndexCommitOrdering` is pure and unit-tested.

Tests: `MediaIndexCommitOrderingTest` (older generation, duplicate generation,
concurrent highest-generation wins, allocated generation commit) and
instrumentation `MediaLibraryIndexTest` (full/partial/empty/unavailable,
older-generation rejection; compiled, not run on a device).

### AUD-06 — empty, partial and failed MediaStore scans

Root cause: a transient empty cursor could be treated as “the user deleted every
video”, and a stale token could be advanced after a failed/partial scan.

Fix:

- `library/MediaScanCompletenessPolicy.kt` preserves a previous non-empty
  snapshot on the first empty FULL scan, accepts a second consecutive empty
  result, never treats PARTIAL/UNAVAILABLE access as deletion, and always
  applies a non-empty result.
- `MainActivity.scanDeviceMedia` tracks consecutive empty confirmations, keeps
  the last good snapshot on permission loss, failed/null cursor, over-limit scan
  or scope downgrade, re-captures volume tokens after the query, and does not
  advance the token baseline when the pre/post capture differs.
- `MediaStoreVideoScanner` throws on a null cursor and on the 20,000-item cap
  instead of silently returning a truncated list.
- `MediaLibraryIndex.persistScanResult` commits rows and tokens atomically.

Tests: `MediaScanCompletenessPolicyTest` (first/second empty, already empty,
non-empty, partial, unavailable), `MediaStoreSyncPolicyTest` (missing
generation, topology, partial access, failed capture, legacy platform), and
instrumentation index tests.

### AUD-07 — Subtitle Studio save/apply/attach semantics

Root cause: transcript edits looked as if they affected live playback, and
switching videos could leave stale editor state.

Fix: `ui/studio/SubtitleStudioScreen.kt` clears editor/error/notice state when
the selected video changes, reports that edits change the stored transcript only,
and explains that «ذخیره و اتصال» is required to attach it to playback. The
offset notice points to the attach action. Persist failures preserve the
previous stored transcript; empty results explicitly delete through the store.

Tests: existing Subtitle Studio/quality/store tests; UI behavior is compile
verified.

### AUD-08 — corrupt model manifest

Root cause: a corrupt manifest was copied once to a fixed `.corrupt` name; a
second corruption could be overwritten, and a failed quarantine copy could be
followed by a registry rewrite.

Fix: `studio/MediaTools.kt` writes every corrupt manifest to a timestamped
quarantine file, never overwrites an existing quarantine, and only rewrites the
registry when the quarantine copy succeeded. Recovery rebuilds rows only from
validated installed files/Vosk packages and never deletes unknown or partial
files. Writes use `AtomicFileWriter`.

Tests: `LocalModelPackageStoreTest` (malformed root, malformed row, path
traversal, validated file/Vosk recovery, unknown directory untouched, delete
after corruption, multiple corrupt manifests preserved).

### AUD-09 — cache clearing with active work

Root cause: clearing the whole cache directory could delete an active
transcode/export/vault staging file or an unknown file owned by another
subsystem.

Fix: `core/io/CacheCleanupPolicy.kt` and `CacheLeaseRegistry` classify only
app-owned prefixes (`transcode-`, `os-export-`, `vault-export-`, `os-audio-`),
keep leased files regardless of age, delete only stale owned files, and keep
unknown files. `HealthScreen` uses this policy and reports how many stale files
were removed. Export, ASR extraction and vault export acquire/release leases,
including cancellation paths.

Tests: `CacheCleanupPolicyTest` (active stale, stale owned, fresh, unknown,
mixed eligible set).

### AUD-10 — unreadable plugin registry

Root cause: a wholly unreadable registry could not be distinguished from a
per-record invalid registry, leaving no safe recovery path; install must still
fail closed.

Fix: `plugin/PluginRegistry.kt` adds `isRegistryUnreadable()` and
`recoverCorruptRegistry()`, which moves the corrupt file to a timestamped
backup and never deletes it. `PluginSandbox` continues to refuse execution of
disabled/invalid plugins. `AdvancedEnginesScreen` offers an explicit backup
action only for a wholly unreadable registry; per-record invalid rows remain
visible and removable.

Tests: `PluginRegistryTest` (unreadable backup/reuse, per-record invalid is not
treated as unreadable, corrupt registry is never overwritten by install,
invalid signature removable, valid plugins survive).

### AUD-11 — translation chunking and recovery

Root cause: an over-long or malformed cue could reject the whole translation,
and one failed group discarded otherwise valid groups.

Fix: `services/TranslationChunker.kt` splits on sentence and word boundaries
(hard-splitting only a single over-limit token) and preserves order.
`MlKitTranslationProvider` falls back to per-cue translation when a group fails,
recursively splits a failing chunk on smaller boundaries, propagates
cancellation, and validates the final cue set.

Tests: `TranslationChunkerTest` (short, sentence, word, hard token, empty);
existing translation guard tests.

### AUD-12 — inert clickables and accessibility

Root cause: bottom-sheet surfaces used `Modifier.clickable(onClick = {})` and
therefore exposed a no-op clickable to accessibility/focus.

Fix: `ui/components/AuroraComponents.kt` and `ui/OsNavigation.kt` use a
tap-consuming pointer modifier for sheet/dismiss surfaces instead of a no-op
clickable. Real actions remain on the rows/buttons; TalkBack no longer focuses a
fake action. The code audit found no remaining `clickable(onClick = {})` no-op
affordances.

Tests: compile/lint. No Compose UI instrumentation was run.

### AUD-13 — ASR resume duplicate word

Root cause: resume overlap re-emitted words, and checking only the last word
left earlier overlap duplicates.

Fix: `studio/asr/AsrCore.kt` binary-searches every timeline-overlapping word,
deduplicates only when the same text covers at least half of the shorter span,
clamps non-duplicate overlap to the previous end, and preserves legitimate
adjacent repeats.

Tests: `AsrCoreTest` (fully covered duplicate, shifted re-emission, overlap
longer than the old scan window, legitimate adjacent repeat, distinct covered
word).

### AUD-14 — diarization timestamp drift

Root cause: fixed windows were assembled without respecting the decoded stream's
presentation timestamps, so gaps or nonzero starts compressed later windows.

Fix: `subtitles/diarization/DiarizationWindowAssembler.kt` derives each window
start/end from the PCM buffer's PTS and sample offsets, flushes a pending window
on a forward gap or backwards jump, preserves a nonzero first PTS, and marks
truncation when the window cap is reached. `DiarizationService` passes the
decoder PTS into the assembler.

Tests: `DiarizationWindowAssemblerTest` (contiguous, nonzero first PTS, gap,
backwards jump, short tail, window cap).

### AUD-15 — PiP aspect ratio

Root cause: PiP used a fixed ratio instead of the current media dimensions, and
could send an unsupported ratio for missing/rotated video.

Fix: `feature/player/PipAspectRatioPolicy.kt` derives the display aspect from
real `VideoSize`, applies rotation, clamps to the platform-supported range and
falls back to 16:9 for missing/invalid dimensions.
`MainActivity` listens to `Player.Listener.onVideoSizeChanged`, clears the
cached size when the media URI changes, and uses the real size for the PiP
params/source rect.

Tests: `PipAspectRatioPolicyTest` (landscape, portrait, rotation, clamp,
missing dimensions, source rect).

### AUD-16 — wake/screen-on lifecycle

Root cause: keep-screen-on was not tied tightly to actual playback state.

Fix: `feature/player/ScreenOnPolicy.kt` keeps the screen on only while playing
or buffering with the preference enabled; paused/ended/disabled playback lets
the screen sleep. `ui/PlayerScreen.kt` applies the policy to the real
`OsGesturePlayerView`/`PlayerView` instead of leaving a stale flag.

Tests: `ScreenOnPolicyTest`. Device validation is still required for screen
timeout behavior on a physical phone/TV.

### AUD-17 — history quarantine on explicit clear

Root cause: `clear()` removed the visible history but left the quarantined
history payload, which could later be presented as recoverable history after the
user asked to delete everything.

Fix: `data/library/SharedPreferencesMediaLibraryRepository.clear()` removes the
history entries and the history-owned quarantine keys, but does not touch
unrelated preferences or other stores' quarantine data.

Tests: `SharedPreferencesMediaLibraryRepositoryTest` (clear removes history and
its quarantine while unrelated preferences survive; oversized restore rejected
without dropping history).

## Other confirmed domain checks

- Vault playback remains excluded from PiP and from history/index/transcript
  writes; cache leases cover vault export staging.
- Plugin execution still fails closed for disabled or invalid plugins; removal
  and explicit backup remain possible.
- MediaStore scan limits remain 20,000 items; exceeding the cap is an error, not
  a silent truncation.
- Subtitle attachment revisions and transcript storage remain backward
  compatible; no destructive schema change was made.

## Verification

Commands run without any APK/AAB/assemble/bundle task:

```bash
./gradlew --no-daemon test
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:compileDebugAndroidTestKotlin
./gradlew --no-daemon :app:compileDebugKotlin
git diff --check
```

Results:

- `./gradlew --no-daemon test`: BUILD SUCCESSFUL. JVM unit-test XML results:
  304 suites, 2,018 tests, 0 failures, 0 errors, 0 skipped (debug + release).
- `./gradlew --no-daemon :app:lintDebug`: BUILD SUCCESSFUL (0 errors,
  86 warnings, 15 hints; no new fatal lint issue).
- `./gradlew --no-daemon :app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL.
- `./gradlew --no-daemon :app:compileDebugKotlin`: BUILD SUCCESSFUL.
- `git diff --check`: clean (exit 0).

Instrumentation tests were only compiled; no emulator/device was available in this
environment. No `assemble`, `bundle`, APK/AAB packaging or upload task was run.

## Remaining device risks

- Vault playback, app lock/keyguard, PiP, HDR tone mapping, transcoding and LAN
  sync still need physical-device QA.
- Diarization quality on real noisy recordings is bounded by MFCC embeddings and
  the 256-segment analysis cap; low-confidence windows are intentionally
  «نامشخص».
- Translation quality depends on the downloaded ML Kit model; the app does not
  ship a model.
- MediaStore behavior differs by OEM/provider; the two-empty-scan confirmation
  is a safety heuristic, not a guarantee against a provider that repeatedly
  returns an empty cursor.
