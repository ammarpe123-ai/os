# OS 5.1 — Subtitles unit audit (adversarial)

Independent bug hunt and remediation for the **SUBTITLES** unit (ticket OS-51).

- Repository: `ammarpe123-ai/os`
- Source branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
- Verified source HEAD: `2a944861ca6dd6c93564a876df40b81e35f8896b`
- Isolated audit branch: `audit/os51-unit-subtitles`
- Fix commit (code + tests): `65a5127857c6d7dcbcd3e088154e433b212e520f`
- Scope: subtitle parsing/import/export/writers/attachments/timing/offset, translation
  quality/providers/consent, transcription/ASR/Vosk, transcript/chapter alignment and delivery.
  General player chrome and Vault crypto were not touched.

This is not a bug-free claim. Two confirmed, reproducible defects were fixed with regression
tests. Risks that were inspected but intentionally not changed are listed at the end.

## Confirmed defects fixed

### SUB-51-1 (High) — Lost subtitle origin applied the absolute slider offset as a delta

**Files:** `app/src/main/java/com/path/player/subtitles/SubtitleAttachmentStore.kt`
(`applyTimingOffset`)

**Reproduction (unit):**
1. Save an attachment whose cues are `10s–12s`, `20s–22s`.
2. Apply `+2000 ms` (an immutable origin is created; current file is `12–14`, `22–24`,
   `appliedOffsetMs = 2000`).
3. Delete the origin file (simulates storage cleanup / missing origin). `prune()` already clears
   `originFileName` but keeps `appliedOffsetMs`.
4. Apply `+3000 ms`. `MainActivity` passes `subtitleOffsetMs` as an **absolute** request (it is
   initialised from `attached.appliedOffsetMs` and driven by the slider).
5. Observed before fix: cues land at `15–17`, `25–27` and `appliedOffsetMs = 5000`, i.e. a
   `+3s` request produced a `+5s` subtitle while the preference stored `3000`. The rendered cues
   and the slider disagree by the previous shift (`2s`).

**Root cause:** The lost-origin branch used the already-shifted current file as the base but then
applied `offsetMs` on top of it, treating an absolute request as a delta. It also wrote that
shifted base back as a new "immutable origin", so any later apply would drift again.
`docs/OS5.0-BUGFIX-LEDGER-2026-12-21.md` finding P made the stored total consistent with the
wrong content (`+5s` / `5000`); it did not honour the requested absolute offset.

**Fix:**
- When the base already carries a shift (`record.appliedOffsetMs != 0`), apply
  `offsetMs - baseOffsetMs` and record `appliedOffsetMs = offsetMs`.
- Do **not** persist the shifted current file as a new origin (keep `originFileName = null`), so
  later absolute offsets stay measured from the current file plus its recorded shift.
- When `appliedOffsetMs == 0`, the current file is still the pristine source, so it is a valid
  origin and is stored as before (this preserves "cues dropped by a negative offset return when
  the offset is reduced" for the first offset on a normally saved attachment).

**Regression test:** `SubtitleAttachmentStoreTest.a lost origin still honors the absolute offset
request` — asserts `13–15`/`23–25` and `appliedOffsetMs = 3000`, `originFileName = null`, and that
resetting to `0` returns the cues to `10–12`/`20–22`.

**Severity rationale:** Subtitle text plays at the wrong time after an origin is lost; the slider
reports a value that does not match playback. Recoverable only by re-applying an offset, and only
if the user notices the drift.

### SUB-51-2 (Medium) — Overlap repair could return cues out of start order

**Files:** `app/src/main/java/com/path/player/subtitles/SubtitleQualityFixer.kt` (`resolveOverlaps`)

**Reproduction (unit):**
```
P = 0–1000 ms, C = 100–2500 ms, N = 200–2600 ms
```
- P/C is not "intentional simultaneous"; P is too short to trim (`100 < 300`).
- C can only be fixed by shifting its start to `P.end = 1000`.
- That moves C past N (`N.start = 200`), producing `starts = [0, 1000, 200]` (unordered).
- Observed before fix: `SrtWriter.write(result.cues)` throws
  `Subtitle cues must be ordered by start time before export.`

**Root cause:** `resolveOverlaps` shifts `current.startMs` forward without checking that it stays
`<= next.startMs`. A later iteration can only fix the next cue if its own shift is resolvable, so
the final list can remain unordered. The current Studio caller (`TranscriptProvenance.merge`)
sorts before writing, but the fixer's own contract and any direct writer consumer are broken, and
the reorder silently changes dialogue order.

**Fix:** Only shift a cue's start when `previous.endMs <= next.startMs` (or there is no next
cue); otherwise leave the pair unresolved. This preserves ordering and writer compatibility while
keeping the conservative "ambiguous overlaps are left and counted" behaviour.

**Regression test:** `SubtitleQualityFixerTest.shifting a start never reorders cues past the next
one` — asserts `starts == [0, 100, 200]`, monotonic ordering, and that `SrtWriter.write` succeeds.

**Severity rationale:** The Studio action reports success but can reorder cues; a direct writer
consumer throws. In the shipped UI the subsequent merge masks the crash but not the reorder.

## Risks inspected but intentionally not changed

- **Recovered attachment offset.** `load()` recovering a version sets `appliedOffsetMs = 0` but
  keeps `originFileName`. The recovered snapshot may be a shifted revision, so the slider can read
  `0` while the file is shifted. Keeping the origin is preferable: the next offset apply recomputes
  from the true unshifted origin and self-heals. Clearing it would reintroduce drift. This is the
  known limitation of OS5.0 finding I, not a new defect.
- **Legacy untracked shift.** An index from a build that shifted the current file without recording
  `appliedOffsetMs` cannot be distinguished from a pristine file; the first post-upgrade apply may
  re-base on a shifted file. Inherent to the old cumulative behaviour (OS5.0 finding D).
- **`SubtitleQuality` DUPLICATE_TEXT vs fixer.** Consecutive identical text with a gap is flagged as
  `DUPLICATE_TEXT` while `removeDuplicateCues` only removes overlapping duplicates. This is
  deliberate and covered by tests (`duplicate consecutive text is flagged`,
  `legitimate repeated dialogue at different times is kept`); the button count can therefore exceed
  what the fixer removes. UX-only, left as-is.
- **`TranslationChunker` hard split.** A single token longer than `maxCharacters` can yield a
  punctuation-only chunk. Only reachable for cues longer than 4000 characters; cosmetic.
- **Whisper.cpp** remains unavailable and is not routed to; no change was made.

## Verification

Environment: JDK 21 launcher with a JDK 17 toolchain (`/workspace/tools/jdk17`),
Android SDK at `/workspace/tools/android-sdk`, Gradle 8.13, `GRADLE_USER_HOME` isolated.

Commands and results:

```
# baseline (before edits), focused package
./gradlew --no-daemon :app:testDebugUnitTest --tests 'com.path.player.subtitles.*'
# BUILD SUCCESSFUL

# after fixes, full required chain
./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug \
  :app:compileDebugAndroidTestKotlin :app:assembleDebug
# BUILD SUCCESSFUL in 4m 28s
```

- `:app:testDebugUnitTest` — **1200 tests, 0 failures, 0 errors** (parsed from
  `app/build/test-results/testDebugUnitTest/*.xml`). Baseline was 1199; this change adds one
  regression test and renames the lost-origin test.
- `:app:lintDebug` — **0 errors**, 93 warnings, 14 hints (report
  `app/build/reports/lint-results-debug.html`); no new lint findings from this change.
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL.
- `:app:assembleDebug` — BUILD SUCCESSFUL. Debug APK:
  `app/build/outputs/apk/debug/app-debug.apk`,
  SHA-256 `ea25d7b1f114e9aaf15eabc2ef6bef0ef3497ae323d024892f5125b9eae32646`.

## Residual risk / device QA

- No emulator (`/dev/kvm` absent) and no physical device were available. Vosk ASR, ML Kit
  translation model download, actual playback of shifted subtitles, and Studio UI flows were **not**
  device-verified.
- The offset fix is exercised only through the pure `SubtitleAttachmentStore` unit tests; the
  `MainActivity` slider → apply → `startPlayback` path was reasoned about from source, not run.
- Vault and app-lock paths were out of scope and untouched.
