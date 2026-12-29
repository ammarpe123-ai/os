# APEX BUG HUNTER — 360° finding ledger

One entry per finding. Companion to `docs/APEX-BUG-HUNTER-360-REPORT.md`.
Base `feature/ags-aep-1.0-validation` @ `1a1ba3b`; audit branch
`audit/apex-bug-hunter-360-20261229`. No entry here is device-verified (no device in this
environment).

Status vocabulary: `FIXED` (repaired on this branch, tests executed) · `BLOCKED` (real, repair needs
a protected change and user approval) · `OPEN` (recorded, deliberately not repaired) ·
`SUSPECTED` (plausible, not established as unintended).

Totals for the eight entries below (these are the numbers the report's §1 table must reconcile
with): MEDIUM 2 (APEX-01, APEX-03) · LOW 4 (APEX-02, APEX-04, APEX-05, APEX-07) · INFO 2
(APEX-06, APEX-08). By status: `FIXED` 3 (APEX-01, APEX-02, APEX-03 after the 2026-12-29
follow-up) · `OPEN` 4 · `SUSPECTED` 1. No entry is `BLOCKED` any more.

| ID | Severity | Area | Location | Trigger | Evidence | Root cause | Impact | Status | Test / verification |
|---|---|---|---|---|---|---|---|---|---|
| APEX-01 | MEDIUM | UI threading / storage | `app/src/main/java/com/path/player/ui/studio/SubtitleStudioScreen.kt` (restore + delete handlers, were lines 358–401) | Subtitle Studio → video with ≥1 stored revision → «بازیابی» or «حذف» | `TextButton(onClick)` called `attachmentStore.restoreVersion(...)`, `restored.file.readBytes()` and `attachmentStore.deleteVersion(...)` inline; every other call to the same store in the file uses `withContext(Dispatchers.IO)` | Screen reached the blocking store API directly instead of the file's own IO convention | Up to 10 MiB copy + read and a synchronous `commit()` on the UI thread → jank, ANR candidate | **FIXED** | New seam `subtitles/SubtitleRevisionRestore.kt`; handlers run it in `scope.launch { withContext(Dispatchers.IO) { … } }`; `SubtitleRevisionRestoreTest` (4 tests, 0 failures); `:app:testDebugUnitTest` + `testReleaseUnitTest` 1 747 tests green; `:app:lintDebug` 0 errors |
| APEX-02 | LOW | AGS / theme wiring | `app/src/main/java/com/path/player/MainActivity.kt` `player == null` branch, `OsTheme(...)` (now lines 1147–1151) | Cold start with a non-default AGS profile (*Performance*, *Cinematic*, *Spatial*, *Classic*) | Main `OsTheme` passes `graphics = AgsTuning.toGraphicsTuning(agsState.active)` (line 2757); the connection frame omitted it | Second `OsTheme` call site not kept in sync | AGS `reduceMotion`/ambient/glass/vignette ignored on the first screen of every launch; reduced-motion users still see motion | **FIXED** | Same argument added; `:app:compileDebugKotlin`/`assembleDebug` green; `AgsTuning`/`AgsProfiles` unit tests pin the mapping. Visual confirmation needs a device |
| APEX-03 | MEDIUM | Security / exported component | `app/src/main/AndroidManifest.xml` (`OsPlaybackService` `android:exported="true"`); `engine/playback/OsPlaybackService.kt` `onStartCommand` sleep-timer actions; `feature/player/SleepTimerScheduler.kt` action constants | Any installed app calls `startService` on `OsPlaybackService` with `com.path.player.action.SLEEP_TIMER_PAUSE / _CANCEL / _ARM / _EXPIRED` | Handler dispatched on `intent.action` only — no caller check, no permission, no component check. Exported `MediaSessionService` was reused as an unauthenticated in-app control channel | Foreign app could pause playback, cancel or arm the user's sleep timer (playback-state tampering; no data disclosure) | **FIXED** (2026-12-29 follow-up, user-approved; was `BLOCKED`) | `onStartCommand` no longer dispatches any action; commands travel through the in-process `feature/player/SleepTimerCommands` registry, and the only cross-process entry point is the new `SleepTimerReceiver` with `android:exported="false"`. Tests: `SleepTimerCommandsTest` (6), `SleepTimerActionTest` (3), `SleepTimerExportBoundaryTest` (4 — parses the real manifest and scans the two sources; a mutation that re-adds the old dispatch fails it). `SleepTimerReceiverInstrumentedTest` authored (needs a device). 1 760 app tests per variant + 35 module tests green, lint 0 errors. External invocation is blocked by the platform export boundary; a live cross-app probe still needs a device |
| APEX-04 | LOW | UI threading | `ui/studio/MediaExportScreen.kt` — «حذف فایل موقت» `onClick` (`exported.file.delete()`), result card (`file.length()`, `file.lastModified()`) | Export a clip, then delete the temporary output / open the result card | File API calls executed in a click lambda and during composition | Screen does its real work on IO but not these calls | Small UI-thread IO (metadata) | **OPEN** | Not repaired: marginal win, no functional defect. Recorded to stop the pattern spreading |
| APEX-05 | LOW | Performance | `MainActivity.kt` `LaunchedEffect(currentMediaUri)` → `recordWatch(...)` every 10 s while playing → `StudioStore` watch-event JSON | Play a video for more than 10 s | Loop body runs on the composition dispatcher (main) and parses/serialises up to 10 000 watch events | Persistence call placed in a UI effect | Main-thread CPU/IO proportional to the event log during playback; jank candidate on low-end devices | **OPEN** | Not repaired: needs a background writer with defined ordering against history/transcript writes, and device timing evidence |
| APEX-06 | INFO | Security wording / contract | `engine/playback/PlaybackAccessGate.kt` `PlaybackAccessPolicy.MUTATING_COMMANDS` | A controller sends `COMMAND_SET_VOLUME`, `COMMAND_SET_REPEAT_MODE`, `COMMAND_SET_SHUFFLE_MODE` or `COMMAND_SET_TRACK_SELECTION_PARAMETERS` while a gate is armed | Those commands are absent from the blocked set, while the KDoc says "read-only commands … stay allowed" | Comment describes intent more broadly than the set does | None for the gate's purpose (no command starts/resumes/moves playback); wording is misleading | **OPEN** | Documentation-only; no behaviour change proposed |
| APEX-07 | LOW | Subtitle quality metric | `subtitles/SubtitleQuality.kt` `analyze` — `previous?.let { … DUPLICATE_TEXT }` | Cues `A`, `B`, `A` (repeated line separated by one different line) | Comparison is against the immediately previous cue only | Simple adjacency check | Repeated lines are not counted, so the readability score is slightly optimistic | **SUSPECTED** | Deliberately unchanged: may be the intended "same line twice in a row" rule, and it feeds a score the UI shows — needs a product decision |
| APEX-08 | INFO | Search normalisation | `library/LibrarySearchNormalizer.kt` vs `feature/player/DialogueSearch` folding | Search a title containing `أ`/`ة` typed as `ا`/`ه` | Library normaliser applies NFKC, kashida/ZWNJ removal, `ي→ی`, `ك→ک`, diacritics; dialogue folding also folds alef forms and teh-marbuta | Two normalisers for two surfaces | Some library titles are unreachable by the folded spelling that works in dialogue search | **OPEN** | Documented as intentional in the repository; recorded for completeness |

## Non-findings that were explicitly checked

| Check | Result |
|---|---|
| Compile / type errors at HEAD | none (`:app:compileDebugKotlin` and `:app:compileReleaseKotlin` succeed) |
| `TODO`/`FIXME`/empty `catch`/`catch (Throwable) { }` in production sources | none in the audited packages |
| Non-null assertions (`!!`) on nullable collections/parsers | 4 sites reviewed; all guarded by an explicit size/emptiness check or a platform contract |
| `first()` / `single()` / `last()` on possibly empty collections | 24 sites reviewed; every one is preceded by a guard or operates on a non-empty literal |
| Writer/reader key symmetry for per-media preferences (subtitle delay, track selection, video fit) | symmetric; no orphaned or double-prefixed keys found |
| Main-thread `runBlocking` | one, documented and deliberate (restore-journal recovery before the first composition), bounded by the backup size limit |
| PiP eligibility staleness | not stale: recomputed in a `SideEffect` on every recomposition, so leaving the player clears it |
| Vault URI parsing / `isVault` / `VaultDataSource` rejection | fail-closed, single canonical parser |
| App-lock storage parsing and device-secure enforcement | fail-closed |
| Playback gate vs Media3 command set | no start/resume/move command escapes the gate |
| Subtitle export sanitisation and validation | sound; refuses invalid documents before writing |
| `AtomicFileWriter` crash safety | sound (temp + fsync + rename + interrupted-swap recovery) |
| EGL probe resource release | sound (`finally`, all three handles) |
| Sleep-timer `PendingIntent` identity and wall-clock comparison | sound |
| Baseline test/lint state | 1 743 app tests per variant, 35 module tests, lint 0 errors / 95 warnings / 15 hints |
