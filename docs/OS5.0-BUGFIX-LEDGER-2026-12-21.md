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
