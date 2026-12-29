# APEX BUG HUNTER — 360° software engineering audit

Repository: `https://github.com/ammarpe123-ai/os` · Worktree `/workspace/project/os`
Audit branch: `audit/apex-bug-hunter-360-20261229` (isolated; never merged)
Base branch: `feature/ags-aep-1.0-validation` @ `1a1ba3b`
Date: 2026-12-29 · Author: OpenHands agent

This report is an honest record of what was inspected, what was found, what was repaired, what was
verified by execution, and what was **not** verified. It is not a claim that every possible defect
has been found. Read §8 before quoting any number from this file.

---

## 1. Executive summary

| Severity | Found | Fixed | Blocked (needs approval) | Open / not fixed |
|---|---|---|---|---|
| CRITICAL | 0 | 0 | 0 | 0 |
| HIGH | 0 | 0 | 0 | 0 |
| MEDIUM | 2 | 1 | 1 | 0 |
| LOW | 4 | 1 | 0 | 3 |
| INFO | 2 | 0 | 0 | 2 |
| **Total** | **8** | **2** | **1** | **5** |

Reconciliation against `docs/APEX-BUG-HUNTER-360-LEDGER.md` (the ledger is the source of truth;
its severity column was counted mechanically for this table):

* **MEDIUM = 2** — APEX-01 (fixed), APEX-03 (blocked).
* **LOW = 4** — APEX-02 (fixed), APEX-04, APEX-05, APEX-07 (not fixed; APEX-07 carries the
  ledger status `SUSPECTED`, so it is counted here as not fixed rather than as open).
* **INFO = 2** — APEX-06, APEX-08 (both not fixed, documentation-level).
* Ledger status totals behind the columns: `FIXED` 2, `BLOCKED` 1, `OPEN` 4, `SUSPECTED` 1 —
  i.e. 5 entries not repaired, of which 1 is suspected rather than confirmed.

An earlier revision of this table stated LOW 3 and INFO 3. That was an arithmetic error in the
summary only: no finding's severity was re-graded, and §4 and the ledger always carried
LOW = APEX-02/04/05/07 and INFO = APEX-06/08.

* Two confirmed defects were repaired on the audit branch (APEX-01, APEX-02), each with a
  regression test where a JVM test can express the contract.
* One MEDIUM security finding (APEX-03) is real and **still present**: the exported
  `OsPlaybackService` accepts the sleep-timer control intents from any application. The only
  correct fix requires a manifest/permission change, which this audit is not allowed to make
  without explicit approval, so it is reported as blocked, not silently patched.
* The repository is in unusually good shape. The audit's main value is therefore negative
  evidence: the critical paths listed in §5 were read line by line and **no** new defect was found
  in them, and that is stated with the files and reasoning that produced the conclusion.
* No emulator and no physical device exist in this environment (`adb` absent, `/dev/kvm` absent).
  Nothing in this report is device-verified.

---

## 2. Phase 0 — reconnaissance

### 2.1 Repository and branch state (recorded before any edit)

| Item | Value |
|---|---|
| `git rev-parse --abbrev-ref HEAD` | `audit/apex-bug-hunter-360-20261229` |
| Local HEAD | `1a1ba3b` — "AGS: apply AEP 1.0 audit — truthful entry copy and isolation guard" |
| `origin/feature/ags-aep-1.0-validation` (fetched) | `1a1ba3b` (identical) |
| `git ls-remote origin refs/heads/feature/ags-aep-1.0-validation` | `1a1ba3b81a6e0208b1fb1900eeea6e02172dbfd6` |
| `git ls-remote origin refs/heads/development/os-6.0-media-intelligence-20261223` | `bad62c211ac299eebe99372daf14ce2499f9f39b` |
| `git ls-remote origin refs/heads/main` | `179cef9cc653ef0129f37a8a44ab7e542c7a76d2` |
| `git rev-parse --is-shallow-repository` | `true` (shallow clone; history-dependent operations avoided) |
| Worktree at recon | clean apart from this audit's own branch creation |
| Previous tag on the base | `ags-ui-renderer-video-isolation-20261229` = `8017158` |

The base branch is the expected complete project head: the AEP-validated AGS branch sits directly
on top of `development/os-6.0-media-intelligence-20261223`, which carries the OS 6.0 Phase 1–7
code. Audit therefore covered the **whole app**, not only AGS.

### 2.2 Project shape

* Gradle modules: `:app`, `:core:common`, `:core:media-model`, `:core:playback-api`,
  `:core:library-api`, `:platform:execution`.
* `:app` packages (source of ~95 % of the code): `MainActivity.kt` (≈3 000 lines, owns playback,
  library, persistence and navigation), `ui/` (screens, shell, pure browse models),
  `ui/studio/`, `ui/aurora2/`, `ui/ags/`, `ui/os6/`, `designsystem/`, `feature/player/`,
  `engine/playback/`, `library/`, `data/library/`, `subtitles/`, `studio/` (+ `studio/asr/`,
  `studio/vision/`, `studio/embedding/`), `services/`, `sync/`, `plugin/`, `security/lock/`,
  `security/vault/`, `graphics/`, `os4/`.
* Toolchain: JDK 17 (`/workspace/tools/jdk17`), Android SDK (`/workspace/tools/android-sdk`,
  build-tools 35), `GRADLE_USER_HOME=/workspace/tools/gradle-home`, Gradle wrapper 8.13,
  `gradle.properties` sets `-Xmx3g` for the daemon, `minSdk 26`, `compileSdk/targetSdk 36`.
* Entry points: `MainActivity` (launcher + leanback + `VIEW`/`SEND` media filters),
  `engine/playback/OsPlaybackService` (`MediaSessionService`, exported, `mediaPlayback`),
  `studio/asr/TranscriptionService` (not exported, `dataSync`).
* Data flows traced end to end: intent → `MediaIntentUriPolicy` → `startPlayback` →
  `OsPlayerEngine`/`DefaultMediaSourceFactory` (incl. `osvault://` `VaultDataSource`) →
  `MediaSession` → `PlayerUiState` → Compose; library scan → `MediaStoreLibraryScanner` →
  `LibraryVideo` → browse models → screens; ASR job → `TranscriptionService` →
  checkpoint → `VideoTranscript` → subtitle attachment → player track.

### 2.3 Environment limits (measured, not assumed)

* `adb` is not installed and `/dev/kvm` does not exist → **no device and no emulator**. Every UI,
  playback, vault, app-lock, ASR/ML Kit, sync, TV and AGS runtime path is unverified on hardware.
* 15 GB RAM, 13 GB available. A single Gradle invocation that runs unit tests, lint and both
  release dex merges concurrently exceeds the worker heap: `:app:mergeExtDexRelease` and
  `:app:lintAnalyzeDebug` died with `java.lang.OutOfMemoryError: Java heap space`. Verification
  was therefore split into separate invocations (§6). This is an environment limit, not a code
  defect; it is recorded because it explains the command list below.
* No backend service, gateway or server code exists in this repository; "backend gateway" scope
  reduces to the on-device services (`OsPlaybackService`, `TranscriptionService`) and the LAN sync
  transport, which were audited as such.

### 2.4 Baseline measured at the untouched base

| Check | Result |
|---|---|
| `:app:testDebugUnitTest` + `:app:testReleaseUnitTest` | 1 743 tests per variant, 0 failures |
| module tests (`core/*`, `platform/*`) | 35 tests, 0 failures |
| `:app:lintDebug` | 0 errors, 95 warnings, 15 hints |
| `:app:assembleDebugAndroidTest` | BUILD SUCCESSFUL |
| Compiler warnings | deprecated `unappliedRotationDegrees`, non-`@RequiresOptIn` `@UnstableApi` annotation — both pre-existing |

---

## 3. Method

Six consecutive rounds, each with a different lens and a different search set (no repeated greps).
Static inspection and targeted execution; no fuzzing, no dynamic instrumentation.

| Round | Lens | Representative artefacts read |
|---|---|---|
| R1 | Structure, build, types, dependencies, manifest, resources, module boundaries | `app/src/main/AndroidManifest.xml` (exported components, FGS types, permissions, `allowBackup=false`, intent filters), `gradle/libs.versions.toml`, `gradle.properties`, `app/build.gradle.kts`, `core/` and `platform/` modules, `OsApplication`/`OsAppContainer` wiring |
| R2 | Logic, algorithms, data validation, persistence, migration, state transitions | `subtitles/SubtitleAttachmentStore.kt` (index codec, prune, purge, restore), `core/io/AtomicFileWriter.kt`, `subtitles/SubtitleDocument.kt` (`SubtitleTiming`, `SrtWriter`, `WebVttWriter`, export validation), `studio/TranscriptInsights.kt`, `subtitles/SubtitleQuality.kt`, `library/SeriesModel.kt`, `ui/LibraryBrowseModel.kt`, `feature/player/ChapterEditing.kt`, `studio/TranscriptModels.kt` |
| R3 | Runtime, lifecycle, concurrency, cancellation, ANR, resource cleanup, UI workflows | `MainActivity.kt` (effects, `runBlocking` restore recovery, PiP hooks, sleep timer), `ui/PlayerScreen.kt` (control visibility, auto-hide, key handling, PiP early return), `ui/studio/SubtitleStudioScreen.kt`, `ui/studio/SubtitleWorkspaceScreen.kt`, `ui/studio/AutoSubtitlePanel.kt`, `ui/studio/MediaExportScreen.kt`, `studio/asr/TranscriptionService.kt`, `engine/playback/OsPlaybackService.kt` |
| R4 | Architecture, integration, data flow, service/plugin/sync/media contracts | `engine/playback/*` (`PlaybackAccessGate`, session callback, service), `services/*` (translation engine, contextual translation, quality guard, transcoder, trim exporter), `sync/*` (crypto, protocol, transport), `plugin/*` (manifest, signature, registry, runtime), `feature/player/*` policies (`IncomingMediaPolicy`, `SubtitleAttachTargetPolicy`, `SubtitleSaveTargetPolicy`, `SubtitleOffsetApplyPolicy`, `PlaybackServiceLifecyclePolicy`, `SleepTimerScheduler`) |
| R5 | Security, privacy, crypto, storage, network, permissions, compatibility, accessibility, performance | `security/lock/*` (`AppLockPolicy`, `AppLockStore`, `AppLockSessionState`), `security/vault/*` (`VaultRepository`, `VaultDataSource`, `VaultCrypto`, `VaultKeyProvider`), `core/model/MediaIdentity.kt`, `MediaIntentUriPolicy.kt`, `feature/player/PipEligibilityPolicy.kt` + `PipController`, `designsystem/OsWindowPrivacy.kt`, `graphics/AgsCapabilityProbe.kt`, `ui/ags/*`, `os4/OsFeatureCatalog.kt` |
| R6 | Adversarial re-challenge of R1–R5 conclusions | Re-derived the vault, lock, gate, PiP and subtitle-export invariants from the *call sites* instead of the definitions; re-read every `first()/single()/last()` on a possibly empty collection; re-read every `!!`; re-checked writer/reader key symmetry for per-media preferences; re-checked that "read-only" claims about the playback gate match Media3 command semantics |

Round 6 was executed **sequentially inside this single agent**. No independent reviewer or
sub-agent context was available in this environment, so no claim of independent review is made.

---

## 4. Findings

Full evidence, reproduction and status per finding: `docs/APEX-BUG-HUNTER-360-LEDGER.md`.

### APEX-01 — MEDIUM — main-thread file IO when restoring/deleting a subtitle revision — **FIXED**

* **Location:** `app/src/main/java/com/path/player/ui/studio/SubtitleStudioScreen.kt`
  (restore handler `onClick`, previously lines 358–391; delete handler, previously 392–401).
* **Trigger:** open Subtitle Studio → select a video that has at least one previous subtitle
  revision → tap «بازیابی» (or «حذف»).
* **Evidence:** the `TextButton(onClick = …)` body called
  `attachmentStore.restoreVersion(video.uri, version.id)` (a file copy plus index commit) and then
  `restored.file.readBytes()` directly in the click lambda, i.e. on the main thread. The delete
  handler called `attachmentStore.deleteVersion(...)` — an index write — the same way.
* **Root cause:** the screen reached the store's blocking API directly. Every other consumer of
  the same store in this file already wraps the call in `withContext(Dispatchers.IO)` (lines
  117, 144, 156, 196, 218, 248, 481), so this pair was an inconsistency introduced when the
  revision list was added, not a design decision.
* **Impact:** a subtitle revision is bounded by `MAX_ATTACHMENT_BYTES` (10 MiB), so a restore can
  copy and read up to 10 MiB on the UI thread — visible jank, and an ANR candidate on slow
  storage or a busy device. The index commit is a synchronous `SharedPreferences.commit()`.
* **Fix:** new seam `subtitles/SubtitleRevisionRestore.kt`
  (`SubtitleRevisionRestore.restore` / `.delete`, documented as blocking) and the two handlers now
  run it inside `scope.launch { withContext(Dispatchers.IO) { … } }`. Behaviour is unchanged:
  same restore call, same `"<display name>.<extension>"` payload, same Persian error strings, same
  `onAttachSubtitle` contract.
* **Regression test:** `app/src/test/java/com/path/player/subtitles/SubtitleRevisionRestoreTest.kt`
  — 4 cases: restored bytes/name and current-attachment consistency, readable failure for an
  unknown revision, delete only the requested revision, and a source guard that
  `SubtitleStudioScreen` contains no direct `restoreVersion(`/`deleteVersion(` call (so a future
  edit cannot silently reintroduce the main-thread path).
* **Residual risk:** the threading property itself is verified by construction and inspection, not
  by a frame-time measurement. Device QA is still required (no device here).

### APEX-02 — LOW — AGS interface tuning not applied to the controller-connection frame — **FIXED**

* **Location:** `app/src/main/java/com/path/player/MainActivity.kt`, the `player == null`
  early-return branch (`OsTheme(...)`), now lines 1147–1151.
* **Trigger:** cold start with a non-default AGS profile selected (for example *Performance*,
  *Cinematic* or *Spatial*).
* **Evidence:** the main theme call passes
  `graphics = AgsTuning.toGraphicsTuning(agsState.active)` (line 2757), the connection frame did
  not, so it rendered with identity tuning while every other surface honoured the profile.
* **Root cause:** a second `OsTheme` call site was added for the connection state and the
  `graphics` argument was not mirrored.
* **Impact:** the profile's `reduceMotion` (accessibility-relevant: users who select Performance
  or reduced motion still see the ambient animation), ambient/glass/vignette intensity silently
  differ on the first screen of every launch.
* **Fix:** pass the same `AgsTuning.toGraphicsTuning(agsState.active)`.
* **Regression test:** none expressible in JVM (Compose theme wiring). Verified by compilation,
  and by the existing `AgsTuning`/`AgsProfiles` unit tests which pin the mapping itself.
* **Residual risk:** visual confirmation needs a device/emulator.

### APEX-03 — MEDIUM — exported playback service accepts sleep-timer control intents from any app — **BLOCKED (needs approval)**

* **Location:** `app/src/main/AndroidManifest.xml` (`OsPlaybackService`,
  `android:exported="true"`) and
  `app/src/main/java/com/path/player/engine/playback/OsPlaybackService.kt` `onStartCommand`
  (`SleepTimerScheduler.ACTION_ARM | ACTION_CANCEL | ACTION_EXPIRED | ACTION_PAUSE`).
* **Evidence:** the actions are plain strings (`com.path.player.action.SLEEP_TIMER_*`) handled
  with no caller check, no permission and no component check. Any third-party application can
  `startService(Intent().setComponent(OsPlaybackService))` with those actions.
* **Impact:** a foreign app can pause OS playback at will (`ACTION_PAUSE`), cancel a user's sleep
  timer, or arm a timer with an attacker-chosen deadline so playback stops unexpectedly. No data
  is disclosed and no privileged operation is reached; this is unwanted remote control of
  playback state (denial/annoyance class), not a confidentiality break.
* **Root cause:** the service must be exported for `MediaSessionService` discovery, and the
  in-app control channel was implemented on the same exported entry point without an
  authentication token.
* **Why not fixed here:** the correct fixes all require protected changes —
  a separate non-exported service, a signature-level permission in the manifest, or a
  `MediaController`-only channel — and this audit is explicitly forbidden from changing the
  manifest, permissions or release configuration without approval. Reported instead of patched.
  The condition is already listed as blocked in `AGENTS.md`; this audit re-confirmed it in source
  at `1a1ba3b` rather than taking the note on trust.
* **Recommended fix (needs approval):** move the four actions to a non-exported sibling service
  (`android:exported="false"`) that holds a reference to the same player, or guard the handler
  with `checkCallingPermission()` against a signature permission.

### APEX-04 — LOW — exported-file delete and stat on the main thread — **OPEN**

* **Location:** `app/src/main/java/com/path/player/ui/studio/MediaExportScreen.kt` — the
  «حذف فایل موقت» `onClick` calls `exported.file.delete()`, and the result card reads
  `exported.file.length()` / `.lastModified()` during composition.
* **Impact:** metadata-only operations on a local file, so the cost is small; still UI-thread IO
  in a screen that already does its real work on `Dispatchers.IO`.
* **Status:** not repaired — the win is marginal and the file is otherwise correct. Recorded so
  the pattern is not copied further.

### APEX-05 — LOW — watch-event persistence on the main thread during playback — **OPEN**

* **Location:** `MainActivity.kt` `LaunchedEffect(currentMediaUri)` loop → `recordWatch(...)`
  every 10 s while playing → `StudioStore` parses and re-serialises the whole watch-event JSON
  (bounded at 10 000 events).
* **Impact:** main-thread CPU and IO proportional to the event log while the player is running;
  a candidate contributor to jank on low-end devices.
* **Status:** not repaired. Moving it to a background writer changes ordering guarantees against
  `history`/`transcripts` writes and needs device timing evidence to justify; the safe change is
  a design task, not a bug fix. Recorded as a performance risk.

### APEX-06 — INFO — "read-only" wording of the playback gate is imprecise — **OPEN**

* **Location:** `engine/playback/PlaybackAccessGate.kt` `PlaybackAccessPolicy.MUTATING_COMMANDS`.
* **Evidence:** `COMMAND_SET_VOLUME`, `COMMAND_SET_REPEAT_MODE`, `COMMAND_SET_SHUFFLE_MODE`,
  `COMMAND_SET_TRACK_SELECTION_PARAMETERS` are not in the blocked set, so a controller can change
  them while a gate is armed. None of them starts, resumes or moves playback, so the security
  property the gate exists for (no protected media playback outside the gate) holds.
* **Status:** no code change; the comment "read-only commands … stay allowed" overstates the
  set. Worth rewording in a future documentation pass.

### APEX-07 — LOW — duplicate-text quality check only looks at the adjacent cue — **OPEN (suspected)**

* **Location:** `subtitles/SubtitleQuality.kt` `analyze` (`previous?.let { … DUPLICATE_TEXT }`).
* **Evidence:** a line repeated with one different cue in between (`A, B, A`) is not reported.
* **Status:** suspected rather than confirmed as unintended — the check may deliberately target
  the common "same line twice in a row" authoring error. Left unchanged; changing the metric
  would change the readability score the UI shows, which needs a product decision.

### APEX-08 — INFO — library title search and dialogue search fold differently — **OPEN (documented)**

* **Location:** `library/LibrarySearchNormalizer.kt` (NFKC, kashida/ZWNJ removal, `ي`→`ی`,
  `ك`→`ک`, diacritics, whitespace) vs `feature/player/DialogueSearch` (also folds alef forms and
  teh-marbuta).
* **Impact:** a title containing `أ` is found by dialogue search when queried as `ا`, but not by
  library search. Documented as intentional in the repository (different surfaces, different
  folding), so recorded, not changed.

---

## 5. Negative evidence — critical paths that were re-derived and found correct

These were read line by line in R5/R6 and survived an adversarial re-read. Recording them is part
of the audit result.

1. **Vault identity is fail-closed.** `MediaIdentity.isVault` is true for every `osvault:` form
   (opaque, `//`, `///`, wrong case); `vaultItemId` rejects blank, multi-segment, over-long and
   non-UUID-shaped ids; `VaultDataSource` rejects malformed vault URIs instead of falling through
   to a plaintext resolver. Storage boundaries (history, favourites, playlists, transcripts,
   attachments) reject `osvault://` on both write and read.
2. **App lock fails closed.** `AppLockScope.fromStorageFailClosed` maps an unrecognised stored
   value to the most protective scope and an absent value to `OFF`; `AppLockTimeout.fromStorage`
   falls back to `IMMEDIATE`; `AppLockPolicy.enforceDeviceSecure` refuses to persist an enabled
   lock on a device without a secure lock screen.
3. **The playback gate cannot be bypassed by a controller.** `PlaybackAccessPolicy` blocks every
   command that starts, resumes or moves playback; `OsPlaybackService` additionally pauses from
   `onPlayWhenReadyChanged`, `onMediaItemTransition` and `onIsPlayingChanged`, which covers
   trusted controllers and automatic queue transitions that never send a command.
4. **PiP cannot expose protected media.** `PipEligibilityPolicy.available` excludes vault media
   and any armed whole-app lock; `PipController.eligible` is recomputed in a `SideEffect` on every
   recomposition (so leaving the player clears it) and `onUserLeaveHint` re-checks the vault
   scheme as defence in depth.
5. **Incoming intents are scheme-allowlisted.** `MediaIntentUriPolicy` accepts only
   `content|file|http|https`, so `osvault:` cannot be smuggled in through `VIEW`/`SEND`.
6. **Subtitle timing is overflow-safe and absolute.** `SubtitleTiming.applyOffset` uses
   `Math.addExact` with saturation and drops cues that collapse at zero;
   `SubtitleAttachmentStore.applyTimingOffset` recomputes from an immutable origin copy, so an
   offset is never applied twice.
7. **Subtitle export cannot corrupt the file.** `SubtitleCueTextExport.sanitize` removes blank
   lines and normalises CRLF; `validateSubtitleCuesForExport` rejects unordered, negative,
   inverted, empty, over-long and over-many cues before a byte is written; SRT/VTT formatters are
   `Locale.US` with zero-clamped values.
8. **Attachment storage is path-safe and self-healing.** `safeAttachmentFile` rejects separators,
   dot names, absolute paths and canonical escapes; `MAX_VERSIONS` prunes oldest-first;
   `prune()` refuses to delete anything when the index is empty but files exist;
   `purgeLegacyVaultAttachments` deletes plaintext before committing the index; the quarantine
   copy is redacted with the full vault grammar.
9. **Atomic writes survive process death.** `AtomicFileWriter` stages to a unique temp file,
   `fsync`s, renames, and repairs an interrupted fallback swap from `.swap-bak`.
10. **Chapter/silence derivation is bounded and consistent.** `TranscriptInsights.chapters`
    emits non-negative, non-decreasing, gap-separated chapters with correct per-chapter counts;
    `SubtitleQuality.readabilityScore` is clamped to 0..100.
11. **Library search index is a correct candidate filter.** `LibraryBrowseIndex` 3-gram postings
    are a superset filter verified by the unchanged substring predicate, iterate in stable
    original order, and short queries fall back to a full scan; empty/short texts cannot produce
    an out-of-range substring.
12. **EGL probing leaks nothing.** `AgsCapabilityProbe.readGpuStrings` releases surface, context
    and display in a `finally` and returns nulls on every failure path.
13. **Sleep-timer alarm plumbing is identity-safe.** `PendingIntent` uses
    `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE` with a fixed request code, so `cancel()` matches the
    armed alarm; the service compares wall-clock deadlines instead of trusting the trigger, so an
    early or late wake-up cannot pause early.

---

## 6. Repairs and verification

### 6.1 Changes on `audit/apex-bug-hunter-360-20261229`

| File | Change |
|---|---|
| `app/src/main/java/com/path/player/subtitles/SubtitleRevisionRestore.kt` | **new** — blocking restore/delete seam with documented dispatcher requirement |
| `app/src/main/java/com/path/player/ui/studio/SubtitleStudioScreen.kt` | revision restore/delete now run in `withContext(Dispatchers.IO)` through the seam; one import added |
| `app/src/main/java/com/path/player/MainActivity.kt` | controller-connection frame receives the AGS `graphics` tuning |
| `app/src/test/java/com/path/player/subtitles/SubtitleRevisionRestoreTest.kt` | **new** — 4 regression tests (3 behavioural, 1 architectural source guard) |
| `docs/APEX-BUG-HUNTER-360-REPORT.md`, `docs/APEX-BUG-HUNTER-360-LEDGER.md` | **new** — this report and the ledger |

No dependency, Gradle, manifest, permission, schema, backup-schema, version, signing, CI or
release-configuration change was made.

### 6.2 Commands executed and results

Environment for every command:

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk ANDROID_SDK_ROOT=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
export PATH=/workspace/tools/jdk17/bin:$PATH
```

| Command | Result |
|---|---|
| `./gradlew --no-daemon :app:testDebugUnitTest --tests '*SubtitleRevisionRestoreTest' --tests '*SubtitleAttachmentStoreTest'` | BUILD SUCCESSFUL; `SubtitleRevisionRestoreTest` 4 tests, 0 failures; store suite unchanged and green |
| `./gradlew --no-daemon test testDebugUnitTest testReleaseUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest` | **environment failure**, not a code failure: `:app:mergeExtDexRelease` and `:app:lintAnalyzeDebug` both died with `java.lang.OutOfMemoryError: Java heap space` when run in one invocation with `-Xmx3g`. The unit-test tasks in the same invocation completed successfully; results below are from their XML reports. |
| `./gradlew --no-daemon :app:lintDebug` (separate invocation) | see §6.3 |
| `./gradlew --no-daemon :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest` (separate invocation) | see §6.3 |

### 6.3 Measured results after the repairs

| Check | Result |
|---|---|
| `:app:testDebugUnitTest` | 241 classes, **1 747 tests**, 0 failures, 0 errors, 0 skipped |
| `:app:testReleaseUnitTest` | 241 classes, **1 747 tests**, 0 failures, 0 errors, 0 skipped |
| module tests (`core/*`, `platform/*`) | 9 classes, 35 tests, 0 failures |
| delta versus base | +4 tests (the new `SubtitleRevisionRestoreTest`) |



### 6.4 Lint, builds and artefact hashes (separate invocations)

| Command | Result |
|---|---|
| `./gradlew --no-daemon :app:lintDebug` | BUILD SUCCESSFUL in 2m 8s — **0 errors, 95 warnings, 15 hints** (identical to the untouched baseline; the repairs added no lint finding) |
| `./gradlew --no-daemon :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest` | BUILD SUCCESSFUL in 1m 17s — all three APKs produced |

| Artefact | Size | SHA-256 |
|---|---|---|
| `app/build/outputs/apk/debug/app-debug.apk` | 179 680 333 B | `fee326f7803ae82a445431256899e176849571b696d977c2a8755163cce2455a` |
| `app/build/outputs/apk/release/app-release-unsigned.apk` | 170 721 955 B | `6f4ef0bff80fc45317c2436ff5811197cfab45ae8715ebbfdaf31e0e2002ec91` |
| `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | 1 043 407 B | `cf698c77d1b65e44b2c90fabbcc74e553a6f4d64718be4812596692e87978cd9` |

The release APK is unsigned because no signing key exists in the repository; the debug APK is
debug-signed. Instrumentation tests were **compiled only** — there is no device or emulator to run
them on, so no instrumentation result is claimed.

---

## 7. Not fixed, suspected, not tested, blocked

**Blocked (needs explicit approval — protected change):**

* APEX-03 — sleep-timer actions reachable by any app on the exported `OsPlaybackService`
  (needs a non-exported service or a signature permission).

**Not fixed (documented above, with reasons):** APEX-04, APEX-05, APEX-06, APEX-07, APEX-08.

**Suspected but unconfirmed:** APEX-07 (whether `A+B+A` duplicate detection is intended).

**Not tested at all (no device, no emulator, no `/dev/kvm`, no `adb`):**

* every UI workflow, gesture, D-pad/remote path and PiP transition;
* playback of vault media through `VaultDataSource`, app-lock gate behaviour across process death,
  MediaSession/notification control and the sleep-timer alarm with the screen off;
* Vosk ASR, ML Kit translation and language-id model downloads, diarization, vision Q&A;
* LAN sync pairing/transport, plugin runtime, HDR tone mapping and Media3 Transformer transcoding;
* AGS profile rendering, EGL probe values and the UI frame meter;
* Android TV focus behaviour (no TV device).

**Coverage limits:** static analysis plus JVM tests only. Nothing here proves the absence of
defects; the audit read the listed artefacts and executed the listed commands. Rounds R1–R6 were
performed by one agent sequentially — no independent reviewer context was available, so no
independent-review claim is made. No fuzzing, no mutation testing, no dynamic taint analysis and no
runtime profiling were performed.

---

## 8. Risks and recommendations (ordered)

1. **Fix APEX-03 with approval.** It is the only finding with a security dimension that remains
   present. A non-exported control service is the smaller change.
2. **Get the branch onto a device.** Everything above the JVM boundary — vault playback, the lock
   gate, PiP, ASR/ML Kit, sync, plugins, transcoding, AGS — is unverified at HEAD, as it was
   before this audit.
3. **Add a CI trigger for `audit/**` and `development/**`.** `.github/workflows/android-ci.yml`
   only runs for `main`, `redesign/**` and `openhands/**`, which is how a compile break reached
   `development/**` unnoticed on 2026-12-25.
4. **Treat the main-thread IO class as a lint rule.** APEX-01, APEX-04 and APEX-05 are the same
   shape. A source-scan test (as used by `AgsIsolationTest` and by the new
   `SubtitleRevisionRestoreTest`) can hold the line for the specific stores that must never be
   called from a click handler.
5. **Keep the truthfulness discipline.** The catalog/matrix work is what made this audit possible:
   claims that name their own limitations can be checked, and the checked ones held.
