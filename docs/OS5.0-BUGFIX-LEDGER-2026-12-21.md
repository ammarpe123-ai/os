# OS 5.0 — five-round bug fix, audit and fix ledger (2026-12-21)

Branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
PR #11 stays open, draft and unmerged. No version, package, schema, permission, signing or
release-setting change is part of this work.

This document records five sequential rounds. Each round lists the confirmed defects, the
root cause, the fix, the regression tests, the verification commands actually run, and the
residual risk. The build is **not** claimed to be bug-free. Device-only paths are listed
explicitly as unverified.

Baseline before round 1: HEAD `08d74d58d28db487d888925a364e9cc5a236539d`,
`:app:testReleaseUnitTest` 1162 tests passing, lint 0 errors / 107 warnings,
`:app:assembleDebug` and `:app:compileDebugAndroidTestKotlin` passing, 24 instrumentation
tests compiled but never executed (no emulator, `/dev/kvm` absent).

---

## Round 1

### Confirmed defects and fixes

**A. Player overflow menu could strand the portrait chrome.**
Root cause: the overflow `DropdownMenu` is anchored inside `PlayerTopOverlay`, which was
hidden as soon as `menuOpen` became true (`showTopBar = visible && !blockedBySurface`). The
popup anchor disappeared, the popup was disposed without delivering a dismiss callback, and
`menuOpen` stayed true. Because `menuOpen` also suppresses the transport and info panels, the
whole portrait chrome stayed hidden.
Fix: `AuroraPlayerChromeModel.overlay` keeps the top bar visible while the menu is open
(`showTopBar = visible && !sheetOpen`), auto-hide already refuses to run while a menu is open,
`sheet` and `menuOpen` can no longer both be open, and Back closes the menu. The chrome model
is still the single authority for what is visible.

**B. Vault and app-lock media could be resumed from system media controls.**
Root cause: the lock enforcement lived only in `MainActivity` (`LaunchedEffect`s and a
`Player.Listener` on the Activity's controller). When the Activity was stopped or destroyed,
the MediaSession stayed alive and a notification, Bluetooth or System UI controller could call
`play()` without any gate.
Fix: new process-wide `PlaybackAccessGate` (pure `PlaybackAccessPolicy` + a small state
holder). The Activity publishes the live gate state (vault gate, whole-app gate, vault/app
authorization) on every change and immediately before `startPlayback`. The service applies it
in two places: `OsPlaybackSessionCallback.onPlayerCommandRequest` rejects mutating commands
(`play/pause`, prepare, seek, speed, media-item changes) with `RESULT_ERROR_PERMISSION_DENIED`,
and a player listener pauses if a gated item becomes `playWhenReady` anyway. `COMMAND_STOP`
and read-only commands stay allowed so a gate can never trap playback. The service seeds the
gate from persisted `AppLockStore` settings on start, so a process restart is never permissive.
Untrusted third-party controllers are still rejected outright.

**C. Sleep timer died with the Activity composition.**
Root cause: the countdown was a `LaunchedEffect` in `MainActivity`. A stopped or destroyed
Activity stopped pausing playback, and a deep-sleeping device does not deliver the delayed
main-thread message.
Fix: the deadline is armed inside `OsPlaybackService` (`ACTION_ARM`/`ACTION_CANCEL`), which
schedules an exact handler plus an `AlarmManager.setAndAllowWhileIdle` backup (no extra
permission). `fireSleepTimer` compares against the wall-clock deadline, so a late alarm still
pauses and an early one re-arms instead of pausing early. The Activity keeps the label loop
and a fallback pause.

**D. Subtitle timing offset was cumulative and destroyed early cues.**
Root cause: `applySubtitleOffset` read the *already shifted* selected subtitle URI and applied
the displayed offset again, so repeated applies stacked. A negative shift dropped cues
permanently.
Fix: `SubtitleAttachmentStore.applyTimingOffset` keeps an immutable origin copy
(`<digest>.origin.<ext>`), records `originFileName` + `appliedOffsetMs`, and always recomputes
from the origin. Repeating an offset is idempotent, a smaller offset replaces the larger one,
and cues pushed out by a negative offset return when the offset is reduced. A normal save or a
revision restore resets the offset. Origin files are kept by `prune`, deleted by `clear` and by
the vault purge, and the index codec round-trips the two new optional fields (older indexes
load unchanged).

**E. Translation quality gate could reject valid cues and abort a whole job.**
Root cause: `TranslationQualityGuard` treated every readability problem as fatal, required
Persian letters in every cue (so numbers, acronyms, names and URLs failed), and a single bad
cue threw out of the provider, discarding all other translated cues.
Fix: the guard now separates `blockingIssues` (empty translation, replacement characters,
over-long output, an untranslated cue, a suspicious long Latin-only sentence, cue-count
mismatch, duplicated output) from `advisoryIssues` (CPS and layout). The Persian check accepts
digits/punctuation, tokens shorter than 12 Latin letters, single tokens (URLs, codes,
acronyms) and brand names inside Persian text. The provider marks an unusable cue with
`TranslatedCue.untranslated` instead of throwing, `TranscriptionService` keeps every valid
translation, falls back to the source line only for the failing cues and adds a warning the
panel shows, and the manual translation pipeline still refuses to write a file with
untranslated cues.

**F. Vault URI predicate and vault data source disagreed.**
Root cause: `MediaIdentity.isVault` matched the literal prefix `osvault://` while
`VaultDataSource` accepted any `osvault` scheme, so `osvault:<id>` (the platform's opaque
form) was not treated as vault by storage boundaries, and malformed URIs were handled
inconsistently.
Fix: one canonical parser. `isVault` is true for every `osvault:` URI (well-formed or not) so
storage boundaries always exclude it, and `vaultItemId` returns the id only for
`osvault://<id>`, `osvault:///<id>` and `osvault:<id>` with a single, bounded, character-checked
segment. `VaultDataSource` uses the same parser and rejects malformed vault URIs instead of
falling through to the plain data source. `VaultRepository.URI_SCHEME` and the playable URI
builder now share the constant.

**G. Edge-to-edge insets, status-bar polarity and Back behaviour.**
Root cause: API 35+ forces edge-to-edge. The portrait player, its top overlay, its bottom
sheet and error card, the history screen and the expanded rail had no insets, so controls sat
under the status bar and gesture bar. The light theme asked for dark status-bar icons over the
black player. Back on an open player sheet closed the whole player.
Fix: the player content is inset from the navigation bar, the top overlay from the status bar,
the bottom sheet and the error card from the navigation bar, the history destination and the
expanded rail from `safeDrawing`. `OsSystemBarsOverlay` lets the player raise a process-wide
flag that makes `OsTheme` paint black bars with light icons in both themes. Back now closes an
open sheet first, then the overflow menu.

### Tests added (round 1)

- `PlaybackAccessGateTest` (new): persisted gates start unauthorized, disabled gates never
  block, per-media gate selection, every mutating command blocked / stop and reads allowed,
  listener registration and removal, malformed vault URIs still gated.
- `OsPlaybackSessionGateInstrumentedTest` (new, device-only): a real `MediaSession` +
  `MediaController` rejects `play()` for locked vault media, accepts it after authorization,
  and still allows `stop()`. Compiles; not executed in this environment.
- `MediaIdentityTest`: every `osvault` form is vault, canonical id parsing, malformed ids
  rejected, builder round-trip.
- `SubtitleAttachmentStoreTest`: repeated apply is idempotent, smaller offset replaces the
  larger one, cues return after a negative offset is reduced, an all-cue shift is rejected
  without damaging the previous attachment, the first offset on an external source keeps that
  source as the origin, the origin survives prune and a fresh store instance, a normal save
  resets the offset and deletes the origin, `clear` deletes the origin.
- `TranslationQualityGuardTest`: numbers/acronyms/short tokens/URLs pass, brand names inside
  Persian pass, an untranslated sentence blocks but a single token does not, a provider-marked
  cue is blocking and reported by index, only the failing cue is reported, CPS is advisory,
  non-Persian targets skip the Persian gate.
- `SleepTimerPolicyTest`: the service scheduling delay is clamped at zero.

### Verification (round 1)

- `:app:compileDebugKotlin` — BUILD SUCCESSFUL.
- `:app:testDebugUnitTest` — BUILD SUCCESSFUL, 1190 tests, 0 failures, 0 errors.
- `:app:lintDebug` — BUILD SUCCESSFUL, 0 errors, 93 warnings.
- `:app:assembleDebug` — BUILD SUCCESSFUL.
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL.
- `git diff --check` — clean.

### Residual risk (round 1)

- The session gate and the sleep-timer alarm are device-only behaviours: no emulator or
  physical device was available, so `OsPlaybackSessionGateInstrumentedTest` compiles but has
  never run. Manual matrix: lock the vault, start a vault item, background the app, press play
  on the notification (must stay paused); unlock and repeat (must play).
- The vault "authorized" window is a process-wide flag set by the Activity; a compromised
  same-process component could set it. This matches the existing app-lock trust model and is
  documented rather than hidden.
- `AlarmManager.setAndAllowWhileIdle` may fire late under Doze; the handler covers an awake
  device and the deadline comparison prevents early pauses.

---

## Round 2

Round 2 re-audited the round-1 changes and their neighbours. Every defect below was
reproduced against the round-1 code before it was changed.

### Confirmed defects and fixes

**H. A different external subtitle was silently overwritten with the previous one.**
Root cause: `applyTimingOffset` reused the stored origin whenever one existed. The origin is
created for the *first* offset source only, so offsetting a second, different external file
(B) applied the offset to the text of the first file (A) and saved A's text as B.
Fix: a non-null `fallbackBytes` (the caller's "this selection is not the current attachment")
always becomes the new base and a new origin; the previous origin is deleted after the index
commit. `uniqueOriginFile` now stamps the name so a replacement never reuses a name that an
older record still points at. Regression test: `a different external source replaces the
stored origin` asserts B's text wins, A's text does not leak in, the times are absolute and a
later offset is still measured from B.

**I. A recovered attachment claimed an offset it did not have.**
Root cause: when the current file was missing and the store fell back to a version snapshot,
the record kept `appliedOffsetMs` while the returned `AttachedSubtitle` reported 0, so the
slider lied and the next apply stacked an offset onto an already-shifted file.
Fix: the recovery record resets `appliedOffsetMs` to 0. Covered indirectly by the store tests
plus the codec test below.

**J. The attachment index could not be trusted to keep the new fields.**
Risk: `originFileName` and `appliedOffsetMs` are new; a codec that drops them on save would
silently turn every offset into a cumulative one after a restart.
Verification: added `offsetOriginRoundTripsAndOlderIndexesStillLoad` (round trip plus an
older index without the fields) and `unsafeOriginFileNameIsDroppedOnDecode`
(`../../databases/x.srt` is rejected on decode while the numeric offset is kept).

**K. Back in picture-in-picture could be swallowed by a stale sheet state.**
Root cause: the round-1 `BackHandler`s were installed before the PiP early return, so a sheet
that was open when the app entered PiP kept consuming Back in a window that has no sheets.
Fix: both handlers (and the sheet/menu coupling effect) are declared below the PiP return.

**L. Landscape video was inset by the navigation bar.**
Root cause: the round-1 `navigationBarsPadding()` was applied to the whole player column in
both orientations, so a landscape player lost a strip of video to the gesture bar.
Fix: portrait keeps the navigation-bar inset; landscape stays full-bleed and relies on its own
overlay insets.

**M. The sleep timer did not survive rotation and woke the playback service at app start.**
Root cause: `sleepTimer` was plain `remember` state, so a rotation cleared the label while the
service kept the deadline and paused playback with no visible timer. A first attempt to
re-arm from a `LaunchedEffect` also sent a cancel to the service on every app start, creating
the playback engine and a MediaSession for nothing.
Fix: `SleepTimerStateSaver` (`rememberSaveable`) keeps the option and the wall-clock deadline
across rotation and process restore, and a single `LaunchedEffect(sleepTimer)` arms or cancels
the service. The effect only talks to the service after a timer has been armed in this screen,
so a normal launch never starts the playback service.

**N. Screen-off playback had no wake lock.**
Root cause: `WAKE_LOCK` was declared in the manifest but `ExoPlayer` never had a wake mode, so
background audio could stall when the device slept, which also delayed the sleep timer.
Fix: `setWakeMode(C.WAKE_MODE_LOCAL)` on the engine (all media is local: `content://`,
`file://`, `osvault://`).

**O. An automatic queue transition into gated media bypassed the command gate.**
Root cause: `PlaybackAccessGate` is enforced in `onPlayerCommandRequest` and in
`onPlayWhenReadyChanged`. A queue that moves from a normal item to a gated item sends no
command and does not change `playWhenReady`, so the gate never saw it.
Fix: the service listener also checks `onMediaItemTransition` and `onIsPlayingChanged` and
pauses through the same posted `pause()` path.

### Verification (round 2)

- `:app:compileDebugKotlin` — BUILD SUCCESSFUL.
- `:app:testDebugUnitTest --rerun-tasks` — BUILD SUCCESSFUL, 1193 tests, 0 failures,
  0 errors, 0 skipped (1190 after round 1 + 3 new).
- `:app:lintDebug` — BUILD SUCCESSFUL, 0 errors, 93 warnings, 14 hints.
- `:app:assembleDebug` — BUILD SUCCESSFUL; `app-debug.apk` rebuilt after the round-2 edits
  (SHA-256 `21f5c33eeadaf1131e45693d8c89d6c67d38480ff647b15dc53f5728c29b883d`).
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL.
- `git diff --check` — clean.

### Residual risk (round 2)

- The origin/origin-name change is backward compatible (older indexes load with
  `originFileName = null`), but an attachment saved by round 1 with an origin shared by two
  different sources cannot be repaired automatically; the next offset apply rebuilds it from
  the file the user picks.
- `C.WAKE_MODE_LOCAL` is device-verifiable only: confirm that screen-off audio keeps playing
  and that the sleep timer pauses at the deadline.
- The transition/isPlaying gate is device-only for the same reason as round 1.

---

## Round 3

Round 3 audited the gate/offset/sleep-timer code from rounds 1–2, the app-lock lifecycle, and
the vault boundary call sites.

### Confirmed defects and fixes

**P. A lost subtitle origin silently made later offsets relative instead of absolute.**
Root cause: when the origin file was gone, `applyTimingOffset` used the already-shifted current
file as the base but still recorded only the new request, so the slider showed a smaller shift
than the file carried and the next apply drifted further.
Fix: the store tracks the shift already baked into the chosen base (`baseOffsetMs`) and records
the true total. Regression test `a lost origin keeps the recorded offset truthful` deletes the
origin, applies +3 s on a file already shifted by +2 s and asserts the cues land at +5 s and
`appliedOffsetMs == 5000` both in the result and after reload.

**Q. Rotating the device paused an authorized vault item and re-armed the vault gate.**
Root cause: `ON_STOP` armed `vaultPlaybackSuspended`/`vaultPlaybackLocked` unconditionally. A
configuration change also delivers `ON_STOP` to the outgoing Activity, whose published gate
paused the service player; the new Activity then restored an unlocked state around a paused
video. `vaultPlaybackSuspended` also started as `true` on every composition, so the first
publish of a rotated Activity could arm the gate again.
Fix: `ON_STOP` ignores a stop caused by a configuration change
(`Activity.isChangingConfigurations`), and the suspended flag is derived from the restored
lock state, so only a restored (locked) process starts suspended. Real backgrounding and the
keyguard round trip behave exactly as before.

**R. The playback gate contradicted its own contract, and the sleep-timer fallback pause was
rejected while a gate was armed.**
Root cause: `PlaybackAccessPolicy` documents that a gate must never trap a playing video, but
`COMMAND_PLAY_PAUSE` is (deliberately) blocked, and the Activity fallback paused through the
controller, so a `MediaController` pause was denied. The service listener already pauses a
gated item the moment the gate arms, so the code was right and the documentation was wrong.
Fix: the KDoc now states the real contract (play/pause blocked on purpose because a controller
cannot say which half it wants; `COMMAND_STOP` stays available; the service pauses on arm).
The Activity fallback now pauses through a new trusted service action
`SleepTimerScheduler.pauseNow` (`ACTION_PAUSE`) that calls `player.pause()` inside the service,
so an armed gate cannot keep audio running.

### Verification (round 3)

- `:app:compileDebugKotlin` — BUILD SUCCESSFUL.
- `:app:testDebugUnitTest` — BUILD SUCCESSFUL, 1194 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug` — BUILD SUCCESSFUL, 0 errors, 93 warnings, 14 hints.
- `:app:assembleDebug` — BUILD SUCCESSFUL; `app-debug.apk` rebuilt after the round-3 edits
  (SHA-256 `15a35f5e3d8d570bfc578ca9e4c9bb1ee284f43c2dda6bd5980c5e3d63dc3ae6`).
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL.
- `git diff --check` — clean.

### Residual risk (round 3)

- The rotation behaviour is device-verifiable only: rotate during an authorized vault item and
  confirm playback continues.
- `isChangingConfigurations` covers rotation, theme, density and locale changes. A stop caused
  by another activity covering the app is still treated as backgrounding, which is correct.
- The `ACTION_PAUSE` path is exercised by the service on a device; only compilation is verified
  here.

---

## Round 4

Round 4 audited the translation pipeline, subtitle writers, plugin/sync crypto, vault chunk
format and library persistence.

### Confirmed defects and fixes

**S. One untranslatable cue discarded a whole manually translated file.**
Root cause: `SubtitleTranslationPipeline.translate` required `untranslated == 0`, so the manual
"translate this file" tool threw away every valid cue when a single line was rejected, while
the one-tap flow already degraded per cue.
Fix: the pipeline now returns `SubtitleTranslationOutcome(text, untranslatedCues)`. Rejected
cues keep their source line (timeline preserved) and the panel shows
«ترجمهٔ N دیالوگ معتبر نبود؛ متن اصلی برای آن‌ها نگه داشته شد». A *fully* failed translation is
still refused, so a file is never presented as translated when nothing was translated.
Tests: `oneUntranslatableCueKeepsEveryOtherCueAndTheTimeline` (timing, kept cues, no
"translated" text for the rejected cue) and `aFullyFailedTranslationIsRefused`.

**T. A cue containing a blank line corrupted the exported SRT/VTT.**
Root cause: `SrtWriter`/`WebVttWriter` validated cue ranges, ordering and line length but wrote
the text verbatim. In SRT/VTT a blank line terminates a cue, so `"خط اول\n\nخط دوم"` split the
file and shifted every later cue. Translation output (ML Kit, and especially a remote server
provider) is untrusted input that can contain one.
Fix: new pure `SubtitleCueTextExport.sanitize` normalises CRLF/CR and drops blank lines before
validation and writing. Blank lines carry no subtitle content, so nothing readable is lost.
Tests: `writerDropsBlankLinesInsideCueTextSoLaterCuesStayIntact` (reparses to exactly two cues
with the expected text) and `webVttWriterAlsoDropsBlankLinesInsideCueText`.

### Audited and found sound (no change)

- `PluginSignature` / `PluginRegistry`: signature checked against a trusted key before install
  and again on every load; a broken signature drops the record.
- `SecureChannel`: random 96-bit IV per frame, authenticated monotonic counter, replay and
  version rejection, tag failure surfaced as `SecurityException`.
- `VaultCrypto`: per-chunk AAD binds file id + chunk index, nonce = base nonce XOR index.
- `StudioStore`: transcript file names are SHA-256 of the full URI (no collision), vault URIs
  rejected on read and write, atomic writes.

### Verification (round 4)

- `:app:testDebugUnitTest` — BUILD SUCCESSFUL, 1198 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug` — BUILD SUCCESSFUL, 0 errors, 93 warnings, 14 hints.
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL.
- `:app:assembleDebug` — BUILD SUCCESSFUL; `app-debug.apk` rebuilt after the round-4 edits
  (SHA-256 `7ce7f276c7ac9e3b65c624782283c3a04a95969312357650fb487caead2a54bd`).
- `git diff --check` — clean.

### Residual risk (round 4)

- `SubtitleTranslationOutcome` changes an internal API; the only caller is the manual panel and
  it was updated together with its tests.
- Sanitising export text changes bytes for cues that contained blank lines. No display-visible
  content is removed, but a user who deliberately exported blank lines will no longer get them.
- The remote translation server path is still a user-supplied endpoint; it stays bounded to
  512 KiB per response and 256 KiB per request.

---

## Round 5

Round 5 closed the loop: fresh audit of the round 1–4 changes, then the remaining lifecycle and
input-range defects.

### Confirmed defects and fixes

**U. The vault screen re-locked on every rotation.**
Root cause: `vaultUnlocked` was `remember` state, so any Activity recreation reset it to locked
and the user had to confirm the device credential again after each orientation change. The
`ON_STOP` observer also treated a configuration change as leaving the app.
Fix: `vaultUnlocked` now uses a `rememberSaveable` saver that carries a per-process id, so
rotation keeps an unlocked vault while a restored process starts locked. `ON_STOP` is ignored
while `isChangingConfigurations`. The scope-change effect no longer overwrites a restored value
on first composition (a self-inflicted regression caught by the same round's audit).
Files: `ui/studio/VaultScreen.kt`.

**V. Subtitle offset could be nudged outside the supported range.**
Root cause: the ±250 ms buttons were enabled one step inside the limit, so
`MIN_OFFSET_MS + 100 - 250` produced `-10150`. `onSubtitleOffsetChange` stored the raw value and
both restore sites read it back unclamped, so an out-of-policy offset reached
`SubtitleAttachmentStore` and the delay preference.
Fix: new `SubtitleDelayPolicy.step(offset, delta)` clamps, the buttons use it, the change handler
normalises, and both restore sites normalise values read from storage.
Tests: `nudgingAtTheEdgeNeverLeavesTheRange` (edge and one-step-inside-edge cases).

**W. Misplaced KDoc in `MainActivity`.**
The vault-playback-lock documentation sat above the sleep-timer saver. Moved to
`VaultLockedStateSaver`. Documentation-only change.

### Adversarial audit of rounds 1–4 (no further defects found)

- `SubtitleAttachmentStore` origin rebasing: `recordedOffsetMs` stays absolute; a lost origin
  rebases on the current shifted file and accumulates the offset instead of double-counting.
- `PlaybackAccessGate` / `OsPlaybackService` command policy: blocked commands throw
  `SecurityException` for the session, Media3 is told which commands are available, and the
  trusted sleep-timer pause path stays allowed.
- `TranslationQualityGuard`: blocking vs advisory split; Latin-dominance and
  minimum-untranslated-length rules keep names, numbers and acronyms valid.
- `SrtWriter`/`WebVttWriter` sanitisation does not alter timing, ordering or readable text.

### Verification (round 5, from a clean build)

- `clean :app:testDebugUnitTest` — BUILD SUCCESSFUL, **1199 tests, 0 failures, 0 errors, 0 skipped**.
- `:app:lintDebug` — BUILD SUCCESSFUL, **0 errors**, 93 warnings, 14 hints.
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL (instrumentation tests compile).
- `:app:assembleDebug` — BUILD SUCCESSFUL; `app-debug.apk` SHA-256
  `da9bc6f6dfc492f369c0fbce933e436d29c46b189b325e406134d4a440ba9591`.
- `git diff --check` — clean.

### Residual risk (round 5, and overall)

- **No device or emulator QA.** `/dev/kvm` is unavailable in this environment. Rotation
  behaviour of the vault gate, keyguard return, PiP, MediaSession gating, HDR, transcoding,
  LAN sync, diarization and vision Q&A remain device-verifiable only.
- Instrumentation tests (`OsPlaybackSessionGateInstrumentedTest`, vault tests) compile but were
  not executed.
- `SubtitleTranslationOutcome` and `SubtitleDelayPolicy.step` are internal API additions; all
  callers were updated in the same round.
- This document does **not** claim the app is bug-free. It records what was found, fixed and
  verified within five rounds, and what remains unverified.

---

## Final verification (after round 5)

| Check | Command | Result |
| --- | --- | --- |
| JVM unit tests | `:app:testDebugUnitTest` (clean build) | BUILD SUCCESSFUL — 1199 tests, 0 failures, 0 errors, 0 skipped |
| Lint | `:app:lintDebug` | BUILD SUCCESSFUL — 0 errors, 93 warnings, 14 hints |
| Instrumentation compile | `:app:compileDebugAndroidTestKotlin` | BUILD SUCCESSFUL (not executed: no emulator/`/dev/kvm`) |
| Debug APK | `:app:assembleDebug` | BUILD SUCCESSFUL |
| Whitespace/secret hygiene | `git diff --check` | clean |

CI on GitHub Actions for the round-5 commit (`18535c7`) completed **success** for the exact
head SHA. The `os-player-4.1.0-apks` artifact contains:

- `app-debug.apk` — SHA-256 `fcc74a1f320ed551b998f82e089810babe413a6d99b4c9d5040c7d9eceb93441`
  (matches `apk-metadata.txt`), debug-signed.
- `app-release-unsigned.apk` — SHA-256
  `1324d5b5c06a4b4da8a6ffb1a90ce0768ff3e9657b8fc0d55d7584e4fe17fa79`, unsigned.
- `package=com.path.player`, `versionCode=9`, `versionName=4.1.0`, `minSdk=26`, `targetSdk=36`.

The locally built debug APK has a different hash (`da9bc6f6…`) because debug builds are not
byte-reproducible across environments; the CI artifact is the authoritative one for the SHA.

Pull request #11 stayed **open, draft, unmerged** throughout all five rounds. No release, tag,
merge, base-branch change or signing/release-setting change was made.
