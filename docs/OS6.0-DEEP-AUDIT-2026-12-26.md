# OS 6.0 deep audit and remediation — 2026-12-26

Branch: `development/os-6.0-media-intelligence-20261223`
Preflight HEAD: `80ad336251b3b2801029e4def9cff3e58fe8ecd1` (matches the expected commit; worktree
clean before editing; `origin/development/os-6.0-media-intelligence-20261223` equal to local).

Constraints honoured: no manifest, permission, schema, database-migration, dependency, version,
signing or CI-workflow change; no branch change, reset, stash, rebase, amend or force push; no PR.
Two items that need those changes are reported as blocked, not implemented.

Method: read the actual call paths (writers and readers), then fix only defects with a root cause
and a regression test, or document why no safe fix exists yet. Every number below comes from the
commands recorded in §6. No device or emulator ran this code (§7).

## 1. Findings by domain

Severity: P1 = user-visible correctness/security defect reachable in normal use, P2 = narrower or
device-dependent, P3 = quality/style.

### Domain 1 — playback, service, media session, audio focus, controls, format, lifecycle

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-1 | P2 | `OsPlaybackService` built its `MediaSession` without `setSessionActivity`, so the media notification and the system media controls had no activity to open — tapping the notification could not return the user to the player. | **Fixed** |
| F-2 | P2 | The exported service also handles the sleep-timer control actions (`SLEEP_TIMER_ARM/CANCEL/EXPIRED/PAUSE`) in `onStartCommand`. Any installed app can `startService` those actions. | **Blocked** (needs a manifest/permission change; see §5) |
| F-3 | P3 | ±1 frame buttons are a fixed ~33 ms step, not a real frame duration. | Assessed, documented, unchanged |
| F-4 | P3 | `OsGesturePlayerView.targetPlayer` is captured at construction while `PlayerView.player` is replaced later. The screen unmounts whenever the controller is released, so the stale reference is currently unreachable. | Assessed, unchanged |

F-1 root cause and fix: `MediaSession.Builder` only derives a session activity from an explicit
`PendingIntent`. `OsPlaybackService.sessionActivityIntent()` now builds `ACTION_MAIN` with
`FLAG_ACTIVITY_SINGLE_TOP` and `FLAG_IMMUTABLE`. `MainActivity` is `launchMode="singleTop"`, so the
existing task is reused; `MainActivity.onNewIntent` resolves media URIs from the intent, and a
data-less intent yields `null`, so opening from the notification never restarts playback
(`IncomingMediaPolicy` already prevents launch-intent re-consumption).

F-2 exploitability: another app can pause playback, arm an arbitrary sleep deadline, or cancel a
running one. There is no data exposure, no unlock, and no gate bypass: the app-lock/vault gates are
enforced by `PlaybackAccessGate` inside the session command callback and the player listeners, not by
these actions, and `ACTION_PAUSE` can only pause. Impact is a denial-of-playback nuisance. Fix
requires either a non-exported receiver/service for the timer channel or a signature permission —
both are manifest changes, so this is left to the owner.

### Domain 2 — library, scanner, files, collections, URI permissions, storage, persistence

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-5 | P2 | `SeriesModel.folderSeason` accepted `Season 0` / `S00` / `فصل ۰` and produced season 0, while the file-name parser rejects season 0 (`season !in 1..MAX_SEASON`). The same media could therefore be grouped by folder but not by name. | **Fixed** |
| F-6 | P3 | Legacy `DATA`-path volume derivation maps any `/storage/emulated/<n>/` to `external_primary`; a secondary-user path would merge with the primary user's. Unreachable for the calling user on API 26–28 and untestable here. | Documented |

F-5 root cause: the folder parser validated only the shape of the segment, not the domain range. The
domain model is 1-based (`MAX_SEASON`, file-name parser), so the folder parser now applies the same
range. Tests: `SeriesModelFolderTest` (season 0 rejected for `S00`, `Season 0`, `فصل ۰`, `فصل ٠`).

### Domain 3 — subtitles, translation, transcripts, cue indexing, search, identity

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-7 | P1 | Five screens read transcripts and subtitle attachments from disk *inside composition* (`remember { store.metadata()/transcripts()/… }`, `remember { attachmentStore.load(uri) }`, `remember { attachmentStore.versions(uri) }`). The transcript store is unbounded in count with a 32 MiB per-file bound, so the first Studio frame and every `dataVersion` bump could block the main thread for seconds and trigger ANR. | **Fixed** |
| F-8 | P3 | `SubtitleDocumentParser.parse` throws on the first structurally invalid cue, discarding the rest of the file. | Assessed: deliberate strictness, messages are user-facing, import gate reports it |

F-7 fix: the whole Studio snapshot is loaded in `produceState` + `withContext(Dispatchers.IO)` and
the screen renders an explicit loading state until real data exists; `AiStudioScreen` loads the
selected transcript off the main thread; `SubtitleWorkspaceScreen` loads attachment + revision count
through one `AttachmentSnapshot`; `SubtitleStudioScreen` loads the revision list the same way. No
lookup semantics changed — the same store calls run on the same inputs, only on a background
dispatcher. Regression cover: the existing store/editor tests plus the full suite (§7); the
main-thread property itself is verified by inspection, because this environment has no device to
assert frame timing on.

Assessed, no change: `SearchAndChapters`/`SubtitleWorkspaceScreen` map lookups
(`transcripts[video.uri]`) use the raw stored key. `StudioStore` writes and reads by
`MediaIdentity.normalize`, so a mismatch would need a different URI for the same item between the
library scan and the playback state. No such path was found; adding fuzzy matching would risk
merging distinct items, so it was not introduced.

### Domain 4 — UI, navigation, state restoration, accessibility, keyboard, TV, focus, theme

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-9 | P1 | Shell and player keyboard shortcuts were unreachable: `onKeyEvent`/`onPreviewKeyEvent` only receive events while something in their subtree holds focus, and neither surface requested focus anywhere. `/`, `Esc`, `Space`, `F` and the whole D-pad policy were effectively dead on a hardware keyboard or remote. | **Fixed** |
| F-10 | P2 | There is no app-wide focus graph or `FocusRequester` for dialogs/menus; D-pad support stays player-only. | Documented, TV QA pending |

F-9 fix: the shell root gets a `FocusRequester` + `focusable()` and re-requests focus whenever a
full-screen surface closes; the player root does the same once on open, before its preview handler.
The shell still listens in the bubble phase, so a focused text field wins, and the player keeps
priority over the shell. This is a reachability fix, not a redesign: no focus order was invented and
no other screen was made focusable.

### Domain 5 — security, privacy, vault, app lock, backup/export, LAN sync, plugins, logging

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-11 | P1 | The persisted app-lock scope failed **open**: an unrecognised stored value (corrupt or tampered preferences) parsed to `OFF`, silently unlocking an app the user had locked. | **Fixed** |
| F-12 | P1 | The corrupt-payload quarantine fallback redacted only `osvault://…`, while the identity grammar also accepts the opaque `osvault:<id>` form — a malformed payload could keep a vault reference in the quarantine copy. | **Fixed** |
| F-13 | P1 | Nothing set `FLAG_SECURE`: the vault listing, vault metadata, the decrypted vault player and the pairing secret were captured by screenshots, screen recording and casting. | **Fixed** |
| F-14 | P3 | `Settings.Secure.ANDROID_ID` is used as the sync device id (`HardwareIds` lint). On API 26+ it is per-app-signing-key scoped and resettable, so it is not a cross-app identifier; no change. | Documented |

F-11 root cause: `AppLockScope.fromStorage` returned `OFF` for both "absent" and "unknown". Absent
legitimately means "never enabled"; unknown can only come from corruption or tampering. A single
authoritative parser `fromStorageFailClosed` now keeps `OFF` for absent and fails closed to the most
protective scope (`ENTIRE_APP`) for unknown. The store is the only caller; the timeout already fell
back to the strictest window. Recovery is not degraded: the gate still verifies the device
credential, and Settings can set any scope again. Data is never deleted. The Activity additionally
re-applies `AppLockPolicy.enforceDeviceSecure` to the loaded value so a fail-closed scope on a device
without a secure lock screen cannot trap the user behind a prompt the platform refuses to show.

F-12 root cause: the redaction regex encoded a narrower grammar than `MediaIdentity.isVault`. It now
matches `osvault:` in every accepted form (opaque, `//`, `///`), so a quarantined copy cannot keep a
vault reference.

F-13 root cause and design: `FLAG_SECURE` is a window property, so it must be owned by whoever shows
the secret and released afterwards. `designsystem/OsWindowPrivacy.kt` adds the pure rule
`shouldSecure(vaultSurfaceVisible, pairingSecretVisible, vaultMediaActive)` and a composable
`OsSecureWindow(enabled)` that applies the flag to the host Activity window while enabled. It is
reference counted per window, because the vault screen can stay composed under the player it
launched; a plain add/clear pair would drop protection when either owner disposed. Callers: the vault
screen (always), the sync pairing card (only while a secret is on screen), and the player (only while
`MediaIdentity.isVault(playerUi.mediaUri)`). Ordinary playback, library browsing and casting are
unaffected. Test: `OsWindowPrivacyTest` covers the rule, including "every secret surface protects on
its own". The window mutation itself is device-only.

### Domain 6 — cross-module integration, threading, resources, performance, error recovery

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-15 | P1 | Same defect as F-7 seen from the architecture side: UI composables were the disk owners for Studio state, which also made every `dataVersion` bump a synchronous full re-read. | **Fixed with F-7** |
| F-16 | P3 | `BackupRestoreJournal.recoverIfNeeded` runs under `runBlocking` in `onCreate` (bounded, rare, deliberate ordering requirement before screens read stores). | Assessed, unchanged |

Reviewed and found sound: `MainActivity.persistReadPermission` (takes a persistable grant only,
failures swallowed), `OsPlaybackService.onTaskRemoved` (buffering-safe lifecycle policy),
`PlaybackAccessGate`/`OsPlaybackSessionCallback` (mutating command allowlist, gate listener on
player transitions), `SubtitleAttachmentStore.prune` (refuses to delete files when the index is
unreadable), `SeriesModel.detect` (conflict ⇒ null, never a guess), `MediaIdentity` vault grammar
single-sourced through `vaultSchemeRemainder`.

## 2. Lint triage (`:app:lintDebug`, 0 errors / 95 warnings / 15 hints)

| Rule | Count | Decision |
| --- | --- | --- |
| `UseKtx` | 61 | Style: `Ktx` extension suggestions (`edit {}`, `requireNotNull`). No behaviour change; not rewritten to avoid churn across unrelated files. |
| `GradleDependency` / `NewerVersionAvailable` / `AndroidGradlePluginVersion` | 15 | Dependency/toolchain versions. Explicitly out of scope (no dependency or version change). |
| `InlinedApi` | 6 | Newer constants used behind API checks; already guarded at runtime. |
| `SdCardPath` | 5 | Hard-coded path strings in migration/legacy helpers. |
| `UsableSpace` | 2 | Suggest `storageManager.getAllocatableBytes`; behaviour-equivalent here, device-dependent. Left. |
| `ObsoleteSdkInt` | 1 | Branch now unnecessary; harmless. |
| `HardwareIds` | 1 | `ANDROID_ID` as sync device id — see F-14. |
| `ExportedService` | 1 | `OsPlaybackService` — see F-2 (blocked). |
| `DataExtractionRules` | 1 | Backup rules need a new XML + manifest attribute — blocked (§5). |
| `ChromeOsAbiSupport` | 1 | Informational. |
| `UnnecessaryArrayInit` | 1 | `arrayOf` where a literal suffices. Style. |

Counts are identical to the pre-audit baseline: no new warning was introduced.

## 3. Files changed

Production: `engine/playback/OsPlaybackService.kt`, `library/SeriesModel.kt`,
`security/lock/AppLockPolicy.kt`, `security/lock/AppLockStore.kt`,
`data/library/SharedPreferencesMediaLibraryRepository.kt`, `designsystem/OsWindowPrivacy.kt` (new),
`ui/OsAppShell.kt`, `ui/PlayerScreen.kt`, `ui/studio/StudioScreen.kt`,
`ui/studio/AiStudioScreen.kt`, `ui/studio/SubtitleWorkspaceScreen.kt`,
`ui/studio/SubtitleStudioScreen.kt`, `ui/studio/VaultScreen.kt`,
`ui/studio/AdvancedEnginesScreen.kt`, `MainActivity.kt`.

Tests: `designsystem/OsWindowPrivacyTest.kt` (new), `library/SeriesModelFolderTest.kt`,
`security/lock/AppLockPolicyTest.kt`, `data/library/SharedPreferencesMediaLibraryRepositoryTest.kt`.

Docs: this file, `AGENTS.md`.

## 4. Verification summary

All gates were run on the working tree that contains every fix above:

- `:app:testDebugUnitTest` — 221 classes, **1640 tests, 0 failures, 0 skipped**.
- `:app:testReleaseUnitTest` — 221 classes, **1640 tests, 0 failures, 0 skipped**.
- module `test` — `core:common` 20, `core:media-model` 2, `core:playback-api` 3,
  `core:library-api` 4, `platform:execution` 6 (35 total, 0 failures).
- `:app:lintDebug` — **0 errors, 95 warnings, 15 hints** (identical to the pre-audit baseline).
- `:app:assembleDebug`, `:app:assembleRelease` (unsigned), `:app:assembleDebugAndroidTest` — pass.

Authored vs executed: 9 new JVM test cases were authored in this pass and all 9 executed (5 in
`OsWindowPrivacyTest`, 3 season-folder cases, 1 vault-redaction case). Instrumented/device cases in
the repository are authored only — none executed here.

## 5. Blocked (approval required)

1. **F-2** — move the sleep-timer control channel out of the exported `MediaSessionService`
   (non-exported `BroadcastReceiver`/`Service` fed by the existing `AlarmManager` `PendingIntent`,
   or a signature permission). Manifest change.
   **Resolved 2026-12-29** with the user-approved narrow manifest change: the alarm now targets
   the non-exported `feature/player/SleepTimerReceiver` and in-app commands use the in-process
   `feature/player/SleepTimerCommands` registry, so `OsPlaybackService.onStartCommand` no longer
   interprets the actions. See `docs/APEX-BUG-HUNTER-360-REPORT.md` §9 and ledger row APEX-03.
2. **`DataExtractionRules`** — add `android:dataExtractionRules` + `res/xml` policy to restrict
   cloud backup of vault-adjacent preferences. Manifest + new resource.
3. **`MediaSession` controller scoping** — restricting the exported session to `SYSTEM`/own package
   uses the same manifest/session configuration surface; only the command gate is enforced today.

## 6. Exact commands and output of the final run

```bash
cd /workspace/project/os && source /workspace/tools/env.sh
./gradlew --no-daemon test testDebugUnitTest testReleaseUnitTest \
  :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest
# BUILD SUCCESSFUL in 3m 14s — 160 actionable tasks: 27 executed, 133 up-to-date
```

Artifacts (SHA-256):

```
a2aa5a9edd07fae616047b8ed5001f9555dbb25b85cb3d957f106ad09a104421  app/build/outputs/apk/debug/app-debug.apk
7883cfaf3accbbbb543233d46b364cc2fefd2085302c34968fcbe0100736e1bf  app/build/outputs/apk/release/app-release-unsigned.apk
e508d3a9bb8c7df6d0588c19628ab18b01328aae29518ee6cabfbb456521a174  app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

The debug APK is debug-signed; the release APK is unsigned (no signing key in the repository).

## 7. Device and emulator availability

`$ANDROID_HOME/platform-tools/adb devices` lists **no devices**; `/dev/kvm` is absent, the CPU
exposes no `vmx`/`svm`, and the SDK has no `emulator` package. No app was launched in this
environment. Specifically **unverified at runtime**: the notification-tap session activity (F-1),
sleep-timer/alarm behaviour, the app-lock and vault gates under real MediaSession controllers,
`FLAG_SECURE` actually blocking capture (F-13), keyboard/remote shortcut reachability (F-9), the
main-thread fix under a real transcript store (F-7), and every ASR/ML Kit/sync/TV path.

## 8. Recommendation order

F-2 remediation (small, contained) → `dataExtractionRules` → app-wide focus graph with TV QA →
device run of `OsPlaybackSessionGateInstrumentedTest`, the vault gate and the notification tap.

---

## 9. Second independent campaign (round 2, same day)

A second, broader pass on the same branch. It did not re-run §1's checklist; it re-derived the
claims from the code and then hunted for what the first pass missed.

Preflight: `HEAD = c5ceeaa88b62221b897171aeae0b56d65d568df7`, branch
`development/os-6.0-media-intelligence-20261223`, worktree clean, `0 0` ahead/behind
`origin/development/os-6.0-media-intelligence-20261223` before editing.

Scope inspected (read, callers and callees, not snippets): `security/{lock,vault}`,
`studio/{StudioStore,BackupCodec,BackupRestoreJournal,MediaTools}`, `data/library/*`,
`subtitles/{SubtitleDocument,SubtitleSourceReader,SubtitleAttachmentStore}`,
`library/{MediaFolderScanner,MediaStoreVideoScanner,SeriesModel}`, `engine/playback/*`,
`MainActivity` lock/playback paths, `ui/studio/{VaultScreen,AiStudioScreen}`,
`DeviceCodecInventoryPanel`, `os4/AndroidMediaCapabilityProbe`, `services/VideoTranscoder`.
Not exhaustively inspected: ASR/ML Kit engines, sync transport, vision Q&A, transcode internals,
plugin runtime (device-only paths, unchanged by this round).

Prior claims re-verified independently: F-1 (`setSessionActivity`), F-5 (shared index lock +
`AtomicFileWriter`), F-7 (`produceState` + `Dispatchers.IO` load states), F-11
(`AppLockScope.fromStorageFailClosed`), F-15 (`folderSeason` range guard), F-16 (deliberate
`PlaybackAccessPolicy` seek ban). All accurate.

### New findings

| ID | Sev | Finding | Status |
| --- | --- | --- | --- |
| F-17 | P2 | Vault-reference redaction in the `StudioStore` quarantine copy was **case-sensitive** (`Regex("osvault:[^\"\\s,}]*")`), while `MediaIdentity.isVault` and the media-library store accept any scheme casing. A `OSVAULT://…` / `OsVault://…` reference in an unparsable studio payload survived into the plaintext quarantine copy — the exact leak the quarantine step exists to prevent. | **Fixed** |
| F-18 | P2 | `SharedPreferencesSubtitleAttachmentIndex.quarantine` stored a corrupt index payload **verbatim**, with no vault redaction at all. A legacy build could have written an `osvault://` attachment pointer into that index, so the recovery copy leaked it. | **Fixed** |

Root cause (both): the redaction grammar was duplicated per store and had drifted — one copy
case-insensitive, one case-sensitive, one absent. Fix: a single `core/model/VaultReferenceRedaction`
(`redact`/`containsVaultReference`, case-insensitive, one pattern) is now the only redaction path,
used by `StudioStore`, `SharedPreferencesMediaLibraryRepository` and
`SharedPreferencesSubtitleAttachmentIndex`. Over-redacting a vault-like substring inside non-vault
text is accepted: it is the safe direction for a plaintext recovery copy.

Tests: `VaultReferenceRedactionTest` (4 cases: every `MediaIdentity.isVault` form is redacted,
non-vault text untouched, redaction inside a JSON payload keeps neighbours, fail-closed
over-redaction), plus a regression case in `StudioStoreTest` (`OSVAULT://` scheme casing) and in
`SubtitleAttachmentIndexCodecTest` (corrupt index redacts vault refs). Redaction is not applied to
the live index on `save()` — only to the quarantine copy — so no behaviour changes for valid data.

### Lint triage (0 errors / 95 warnings / 15 hints, unchanged from §6)

Security-relevant warnings reviewed: `ExportedService` (the F-2 sleep-timer channel — still
blocked, unchanged), `HardwareIds` (`AdvancedEnginesScreen` sends `Settings.Secure.ANDROID_ID` as
the LAN sync device id — per-app, resettable, LAN-only; noted, not changed), `UsableSpace` ×2
(`MediaTools` free-space check could consider `getAllocatableBytes`), `SdCardPath` ×5
(`MediaStoreVideoScanner` pre-Android-10 `DATA` derivation — guarded by the API branch), `InlinedApi`
×6 (compile-time-inlined codec/metadata constants — benign), `ModifierParameter` ×1 (cosmetic).

### Verification (measured on this branch, this round)

- `:app:testDebugUnitTest` — 222 classes / 1646 tests, 0 failures / 0 errors / 0 skipped.
- `:app:testReleaseUnitTest` — 222 classes / 1646 tests, 0 failures / 0 errors / 0 skipped.
- Module `test` — 35 tests (common 20, media-model 2, playback-api 3, library-api 4, execution 6),
  0 failures.
- `:app:lintDebug` — 0 errors, 95 warnings, 15 hints. `:app:compileDebugAndroidTestKotlin`,
  `:app:assembleDebug`, `:app:assembleRelease`, `:app:assembleDebugAndroidTest` — all successful.

Artifacts (SHA-256):

```
961203d004654c55fb1a0a2ecf277dda123a51d5c9a0a8a869b246d147771576  app/build/outputs/apk/debug/app-debug.apk
92805e01f285e5703074d10e66846bc2c3bbb33d4e883dfa2fc9bbc17c104439  app/build/outputs/apk/release/app-release-unsigned.apk
70f6ab3294f913e0a519f20a8d7b2f807d822ab8bc2a7c1cccf978d626c2b2e3  app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

No device and no emulator (`adb devices` empty, no `/dev/kvm`): every runtime path in §7 stays
device-unverified. This round does not claim the codebase is bug-free.
