# OS 6.0 — Domain 5 static audit: security, privacy, backup/restore, data integrity

Date: 2026-12-26. Branch: `development/os-6.0-media-intelligence-20261223`.
Scope: domain 5 only — private-vault isolation, Android Keystore / crypto handling, app lock and
playback gating, backup / restore and archive (model) import / export, permission and data-access
boundaries, download integrity, and cross-feature data leakage.

Domains 1–4 (playback/audio/controls, library/scanning, subtitles/transcript, UI/AURORA/nav/a11y)
were **not** re-audited, and Domain 6 was not started. A change was made in another domain only
where a security/privacy defect was directly evidenced.

**Status: one confirmed defect fixed, four confirmed findings documented and not fixed (each with
the reason), one focused test method authored and NOT run. Nothing was built, compiled, linted,
tested, benchmarked, or run on an emulator, device, workflow or the app. This is not a
security-certification claim, not a "zero vulnerabilities" claim, and not a runtime-verified
claim.**

## 1. Preflight

All checks were run before any edit.

| Check | Evidence |
| --- | --- |
| Repo root | `git rev-parse --show-toplevel` → `/workspace/project/os`; `git remote -v` → `origin https://github.com/ammarpe123-ai/os.git` (fetch/push) |
| Branch | `git branch --show-current` → `development/os-6.0-media-intelligence-20261223` |
| Local HEAD | `git rev-parse HEAD` → `0568f5ebc275efbfd79a11283a453727a8a5e037` |
| Latest commit | `0568f5e fix(ui): domain 4 audit repairs (insets, typed empty action, a11y, states)` |
| Parent of HEAD | not resolvable locally: `git rev-parse --is-shallow-repository` → `true` and `.git/shallow` contains `0568f5ebc275efbfd79a11283a453727a8a5e037`, so HEAD itself is the graft point. This is a clone limitation, not a repository anomaly; no history-dependent operation was needed, so no `fetch --unshallow`/`--deepen` was issued. |
| Remote state (independently fetched) | `git fetch origin development/os-6.0-media-intelligence-20261223` succeeded; `git rev-parse FETCH_HEAD` and `git rev-parse origin/development/os-6.0-media-intelligence-20261223` → `0568f5ebc275efbfd79a11283a453727a8a5e037` |
| Ahead / behind | `git rev-list --left-right --count HEAD...FETCH_HEAD` → `0  0` (no divergence, remote did not advance unexpectedly) |
| Worktree before edits | clean, including untracked files (`git status --porcelain=v1 -uall` produced no output) |
| Expected commit match | local HEAD equals the expected `0568f5ebc275efbfd79a11283a453727a8a5e037` |

Preflight passed, so the audit proceeded. No `reset`, `clean`, `stash`, `rebase`, `amend`,
`force-push` or discard was performed at any point. `main`, the shared OS 4.1 branch, the OS 5.1
integration branch, OS 5.2, PR #7/#11, tags, signing, versions, dependencies, the manifest,
permissions and every schema were left untouched.

## 2. Method

Static reading of real call paths only. For every control, the question asked was: *what is the
code that actually executes, and what does an attacker or a corrupted file actually reach?* A
control was only recorded as "verified" when the enforcing code was read end to end, not when a
doc said it exists. Documentation claims were cross-checked against code, and doc-vs-code drift
was recorded separately from code defects.

## 3. Files inspected (main sources)

Vault and crypto
- `security/vault/VaultCrypto.kt` (364 lines), `VaultKeyProvider.kt`, `VaultRepository.kt`,
  `VaultDataSource.kt`, `VaultExportStaging.kt`
- `core/model/MediaIdentity.kt`
- `core/io/AtomicFileWriter.kt`
- `engine/playback/OsPlayerEngine.kt`, `OsPlaybackService.kt`, `PlaybackAccessGate.kt`,
  `OsPlaybackSessionCallback.kt`

App lock
- `security/lock/AppLockPolicy.kt`, `AppLockStore.kt`, `AppLockSessionState.kt`,
  `DeviceCredentialGate.kt`
- `ui/AppLockScreen.kt`, `ui/SettingsScreen.kt` (security section), `ui/studio/VaultScreen.kt`
- `MainActivity.kt` (lock state, lifecycle observers, `startPlayback`, PiP gating, intent intake,
  history/track/preference writers)

Backup / restore / import / export
- `studio/BackupModels.kt` (596), `studio/BackupRestoreJournal.kt`, `ui/studio/BackupScreen.kt`
- `studio/StudioStore.kt`, `studio/TranscriptFileSet.kt`
- `subtitles/SubtitleAttachmentStore.kt`, `SubtitleImportValidator.kt`,
  `SubtitleImportGate.kt`, `SubtitleSourceReader.kt`, `SubtitleDelayPreferenceKey.kt`
- `services/MediaTrimExporter.kt`, `ui/studio/MediaExportScreen.kt`,
  `ui/studio/AdvancedEnginesScreen.kt`

Download / model install integrity
- `studio/ModelInstaller.kt`, `studio/ModelCatalog.kt`, `studio/MediaTools.kt`
  (`LocalModelPackageStore`), `studio/asr/VoskModelArchive.kt`, `studio/asr/VoskRuntime.kt`,
  `studio/asr/TranscriptionService.kt`, `studio/asr/TranscriptionCheckpointStore.kt`

Cross-feature leakage / other boundaries
- `ui/os6/MediaIntelligenceIndex.kt`, `feature/player/PlaybackHistorySnapshot.kt`,
  `feature/player/PipEligibilityPolicy.kt`, `feature/player/IncomingMediaPolicy.kt`,
  `MediaIntentResolver.kt`, `MediaIntentUriPolicy.kt`,
  `data/library/SharedPreferencesMediaLibraryRepository.kt`,
  `data/library/SharedPreferencesLocalPlaylistStore.kt`
- `sync/SyncCrypto.kt`, `Pairing.kt`, `SyncProtocol.kt`, `SyncState.kt`,
  `LocalSyncTransport.kt`, `SyncDiscovery.kt`, `RemoteCommand.kt`
- `plugin/PluginManifest.kt`, `PluginSignature.kt`, `PluginRegistry.kt`, `PluginRuntime.kt`
- `studio/vision/RemoteVisionQa.kt`, `studio/vision/BoundedHttpBody.kt`,
  `studio/embedding/OnnxEmbeddingEngine.kt`, `subtitles/TranslationGlossaryStore.kt`,
  `services/TranslationCache.kt`, `feature/player/SleepTimerScheduler.kt`,
  `core/io/CacheCleanupPolicy.kt`, `app/OsApplication.kt`, `app/OsAppContainer.kt`
- `AndroidManifest.xml`, `app/build.gradle.kts`, `docs/OS4.0-PRIVATE-VAULT-SECURITY.md`

Search sweeps (whole `app/src/main`): `FLAG_SECURE`, `android.util.Log`, `println`,
`System.load`/`loadLibrary`, `getExternalFilesDir`/`Environment`, `MODE_WORLD*`,
`isVault`/`vaultItemId`/`vaultUri`/`osvault` (every hit triaged), `TODO`/`FIXME`/`HACK` inside
security packages (none), writers keyed by a media URI.

## 4. Findings

Severity: CRITICAL / HIGH would mean an unauthenticated attacker or a corrupted file can read
vault plaintext, bypass the lock, or destroy data. None was found. The findings below are MEDIUM
and LOW.

### D5-01 — MEDIUM — no `FLAG_SECURE`: vault playback, vault list and the pairing secret are capturable (CONFIRMED, NOT FIXED)

Evidence
- `grep -rn "FLAG_SECURE\|setRecentsScreenshotEnabled\|setHideOverlayWindows" app/src` → **zero
  matches**. `AndroidManifest.xml` sets no `android:excludeFromRecents` and no window flag is
  applied anywhere.
- `MainActivity` renders the whole app — including the vault player and `VaultScreen` — in one
  window; `ui/studio/AdvancedEnginesScreen.kt:540-542` prints the sync pairing code **and the raw
  256-bit pairing key** (`it.exportBase64()`) as text on that window.
- The gap is already recorded as an accepted deferral:
  `docs/OS4.0-PRIVATE-VAULT-SECURITY.md:72` ("Screen capture of vault playback | Out of scope for
  this milestone (FLAG_SECURE not yet applied)") and `:99` (residual risk 3).

Impact
The vault's at-rest protection is real (AES-256-GCM, Keystore-wrapped data key), but while content
is on screen it can be captured by: screenshots, a screen recorder, an accessibility/automation
service, and the recents task thumbnail (which keeps the last frame, e.g. decrypted video or the
vault item list with display names). The same window also exposes the sync pairing secret, so a
screen recording of the pairing screen is equivalent to handing over the LAN sync key.

Why it was not fixed
This is not a repair of a regression; it is an explicitly deferred product decision, and its
implementation is a window-flag lifecycle change whose failure mode (a flag that is set and never
cleared, permanently blocking screenshots and PiP/recents rendering for the whole app) can only be
validated on a device. The audit rules forbid device QA and forbid changing behaviour that is both
uncertain and a documented product deferral. Recorded as residual risk R1 with a concrete plan.

Recommended fix (not applied)
Apply `WindowManager.LayoutParams.FLAG_SECURE` only while a vault item is playing or a vault/sync
surface is composed, driven by `DisposableEffect(isVaultMedia)` inside `MainActivity` so the flag
is cleared in `onDispose`, plus `Activity.setRecentsScreenshotEnabled(false)` on API 33+. Verify on
a device: enter vault playback → screenshot must fail; leave → screenshot must succeed.

### D5-02 — LOW — vault-lock status copy promised a grace window the app never grants (CONFIRMED, **FIXED**)

Evidence (before the fix)
- `security/lock/AppLockPolicy.kt:98-104` — the vault branch of `statusLabel` said
  «گنجینهٔ خصوصی قفل می‌شود؛ بازگشت پس از ${settings.timeout.label} قفل می‌کند.» ("the vault
  re-locks after the selected timeout").
- `MainActivity.kt:652-667` — `ON_STOP` sets `vaultPlaybackSuspended = true` and
  `vaultPlaybackLocked = true` for vault media **unconditionally**, with the comment "unlike the
  whole-app timeout, this gate re-arms immediately".
- `ui/studio/VaultScreen.kt:114-128` — the vault screen itself sets `vaultUnlocked = false` on any
  `ON_STOP` that is not a configuration change.
- Net effect: `AppLockTimeout` has no effect on vault content at all. The settings screen still
  shows a timeout selector for `VAULT_ONLY` (`ui/SettingsScreen.kt:569-581`).

Impact
A truthfulness/security-copy defect: the UI told the user a 5-minute grace window existed for the
vault when the vault re-locked on every return. No exposure (the code is stricter than the copy),
but the repo's rule is that a security surface must state real behaviour, and a user who relies on
the copy would be wrong about when re-authentication is required.

Fix applied
`AppLockPolicy.statusLabel` now documents and states the real behaviour: the whole-app branch keeps
the timeout label; the vault branch says every return re-locks the vault
(«هر بازگشت به برنامه، گنجینه را دوباره قفل می‌کند»). A test pins the invariant (see §5).
The stricter runtime behaviour was deliberately **not** weakened to match the old copy.
Not changed (recorded as follow-up F-1): the timeout selector is still rendered for `VAULT_ONLY`
where it only pre-sets the value used if the user later switches to the whole-app scope. Hiding or
re-labelling that control is a UI decision outside this audit's authorized diff.

### D5-03 — LOW — the exported media service accepts sleep-timer control intents from any app (CONFIRMED, NOT FIXED)

Evidence
- `AndroidManifest.xml:27-34` — `OsPlaybackService` is `android:exported="true"` (required so
  System UI / Bluetooth / Auto can bind a `MediaSession`).
- `engine/playback/OsPlaybackService.kt:111-122` — `onStartCommand` honours
  `SleepTimerScheduler.ACTION_ARM/CANCEL/EXPIRED/PAUSE` with **no caller check of any kind**.
  `ACTION_ARM` with a non-positive deadline clears `sleepDeadlineEpochMs` and removes the handler
  callback without cancelling the alarm, and `fireSleepTimer` then returns immediately because the
  deadline is `0` — i.e. the user's sleep timer is silently disarmed, not just cancelled.

Impact
A third-party app on the same device can pause playback at will and can silently disable an armed
sleep timer (annoyance / denial of an expected behaviour). **No data exposure**: attacker
controllers are rejected (`OsPlaybackSessionCallback.kt:25-32` rejects `!controller.isTrusted`),
the vault/app-lock gate still vetoes mutating commands (`PlaybackAccessGate`), and only `pause`
(never play) is reachable through these actions.

Why it was not fixed
Every viable fix needs scope this audit may not touch: a signature-level permission on the service
(manifest + permission change), or a persisted per-install token in the intent (a new preference/
schema plus `PendingIntent`/alarm reconstruction after process death). Guessing at either without a
device would be an uncertain behavioural change. Recorded as residual risk R2 with a recommended
design: keep `exported=true` for `MediaSessionService`, gate only the custom
`com.path.player.action.SLEEP_TIMER_*` actions behind an explicit `android:permission` that only
the app's own signature holds, and treat an unknown/mismatched action as a no-op.

### D5-04 — LOW — two different vault-id grammars behind "one canonical parser" (CONFIRMED, NOT FIXED)

Evidence
- `core/model/MediaIdentity.kt:40-57` — `isVault()` is deliberately broad (any `osvault:` scheme,
  case-insensitive, fragment stripped), and `vaultItemId()` accepts `[A-Za-z0-9-_.]` up to
  `MAX_VAULT_ID_LENGTH = 128`.
- `security/vault/VaultRepository.kt:29` — `VaultItem.ID_PATTERN = Regex("[A-Za-z0-9-]{1,64}")`,
  re-validated in `fileFor()` (`:208-211`) and in `openReader()` (`:104`).
- Consequence in `security/vault/VaultDataSource.kt:50-53`: for `osvault://a.b`,
  `vaultItemId()` returns `"a.b"`, so the data source takes the vault branch and then fails with
  `FileNotFoundException` instead of "not a valid item id". `AGENTS.md` states this parser is the
  single canonical one.

Impact
None today: the repository is the authoritative validator, every mismatch fails **closed**
(`..` and multi-segment ids are rejected, so no path traversal), and no other main-source caller
uses `vaultItemId` (grep). The cost is imprecise error classification and a documented invariant
that the code does not literally hold — a maintenance hazard for a future caller that trusts
`vaultItemId()` to be the storage grammar.

Why it was not fixed
The looser grammar is a deliberate, commented choice, the existing unit tests
(`MediaIdentityTest.vault item id is parsed canonically`, `malformed vault ids are rejected`) pin
it, and the behaviour is already fail-closed. Aligning the two grammars is churn with no security
gain; recorded instead so the next change to vault identity starts from the fact of the mismatch.

### D5-05 — LOW — a corrupted `os_app_lock` scope silently disables the lock (CONFIRMED fail-open, NOT FIXED)

Evidence
- `security/lock/AppLockPolicy.kt:19-21` — `AppLockScope.fromStorage(value)` maps **any** unknown
  or missing value to `OFF`.
- `security/lock/AppLockPolicy.kt:36-38` — `AppLockTimeout.fromStorage` maps unknown values to
  `IMMEDIATE`, i.e. the timeout half of the same record fails closed while the scope half fails
  open.
- `AppLockStore.save` (`:124-128`) writes the two keys with two separate committed edits
  (`SharedPreferencesOsPreferenceStore` with `synchronousWrites = true`), so an interrupted write
  can leave a mixed record.

Impact
If `os_app_lock` is lost or rolled back (a documented Android `SharedPreferences` failure mode) or
the write is interrupted between the two commits, "lock enabled" becomes "lock off" with no
prompt. The vault's at-rest protection is unaffected (it does not depend on this flag), but the
UI gate silently disappears. Exploitation requires local corruption or root; there is no remote
path.

Why it was not fixed
Distinguishing "absent" (fresh install → must be OFF) from "present but unreadable" (→ should stay
locked) changes persistence semantics — an adjacent-schema decision — and a fail-closed default
risks locking a user out of their own app after corruption unless the `onDisableLock` escape hatch
is guaranteed reachable. Recorded as residual risk R3 with the recommended design: persist one
versioned record (`{v:1,scope,timeout}`) in a single committed edit, and treat a present-but-
invalid record as "enabled, device-secure check first".

## 5. Tests

- Authored (NOT run): `app/src/test/java/com/path/player/security/lock/AppLockPolicyTest.kt` —
  new `vault status copy never promises a grace window it does not grant`, which fails if the
  vault branch ever advertises `AppLockTimeout.label` again and asserts the whole-app branch still
  does.
- No other test source was necessary: D5-01, D5-03, D5-04 and D5-05 are documented, not changed,
  so pinning them now would encode the defects as expectations.
- **Tests executed: none.** See §7.

## 6. Verified controls (no finding — read end to end)

Vault container and keys
- `VaultCrypto`: per-chunk AES-256-GCM, nonce = random 96-bit base XOR 64-bit chunk index,
  AAD = `fileId ‖ index`, header tag on a disjoint nonce domain (`HEADER_NONCE_INDEX = -1`), v2
  header tag authenticates the exact prefix, and the reader rejects a file whose length is not
  exactly `header + plaintextLength + chunkCount*16`. Reorder / splice / truncate / header tamper
  all fail authentication.
- `AndroidKeystoreVaultKeyProvider`: non-exportable AES-256 Keystore **wrapping** key
  (`os.vault.wrap`, `setRandomizedEncryptionRequired(true)`), random 256-bit data key wrapped with
  GCM and stored as a versioned envelope in app-private prefs; failures surface as
  `VaultUnavailableException` (no weak fallback, no silent software key in the shipping path —
  `SoftwareVaultKeyProvider` says "Never used by the shipping app").
- `VaultRepository`: index is written through `AtomicFileWriter` (temp + fsync + rename + directory
  fsync); destructive reconciliation runs only after the whole index passes strict validation; a
  deletion is renames-first and recoverable; an import that fails leaves no index entry.
- `VaultRepository.exportChecked` authenticates **every** chunk (`verifyIntegrity`) before the
  first plaintext byte reaches the caller's stream, and distinguishes NOT_FOUND / UNAVAILABLE /
  INTEGRITY_FAILED / IO_FAILED. `VaultScreen` additionally stages into an app-private cache file
  so a failure cannot truncate the user's chosen document, and `CacheLeaseRegistry` prevents the
  stale-staging sweep from deleting a live export.

Vault isolation at every storage boundary (each site read)
- history (`PlaybackHistorySnapshot`), favorites and playlists
  (`SharedPreferences*`), Studio metadata / transcripts / watch events / user collections and the
  legacy-purge passes (`StudioStore`), subtitle attachments (`SubtitleAttachmentStore.requireKey`
  rejects, plus a process-wide `STORE_LOCK`), backup export **and** restore **and** restore-journal
  replay (`BackupScreen`, `BackupRestoreJournal`), track and subtitle-delay preference keys
  (SHA-256 digests, no URI in plaintext prefs), semantic/intelligence search index build, PiP
  eligibility and `onUserLeaveHint`, external intent intake
  (`MainActivity.isIncomingMediaPlayable` rejects any vault URI), the playback queue
  (`safeQueuedMediaUris`), and transcription (`TranscriptionService` rejects vault even though it
  is `exported=false`).

Playback gating and app lock
- `PlaybackAccessGate` is process-wide, seeded from `AppLockStore` in `OsPlaybackService.onCreate`,
  published synchronously by the Activity on `ON_STOP`/`ON_START`/unlock/disable/settings change,
  enforced inside the session command policy (mutating commands denied), by a player listener
  (`onPlayWhenReadyChanged` / `onMediaItemTransition` / `onIsPlayingChanged`), and by an Activity
  guard — so a notification or Bluetooth resume cannot start gated or vault media.
- App lock never verifies its own secret: `DeviceCredentialGate` delegates to `KeyguardManager`,
  the result is re-checked against `isDeviceSecure()` at result time, and
  `AppLockPolicy.enforceDeviceSecure` refuses to persist an enabled lock on a device without a
  secure lock screen. Only `scope` + `timeout` are persisted, via synchronous commits.
- Session continuity: `AppLockSessionState` carries a per-process id, so rotation keeps an unlocked
  session and process death restores the locked state.

Backup / restore
- `BackupCodec`: unkeyed SHA-256 checksum over canonical JSON, strict schema range, per-section
  count limits, pre-parse size estimate, and a tolerant `decodeReporting` that skips a record with
  a reason code (never record text/URIs) while keeping file-level checks strict; a transcript is
  skipped whole.
- Restore is journaled: a durable pre-restore snapshot is written before the first store is
  replaced, removed only after every store commits, and replayed on next start; a corrupt journal
  is quarantined, never read as "empty". Vault references are stripped on restore, on journal
  replay, and in `favorites.uris`.
- No secret is part of the backup: `StudioStore` settings contain only user-facing values
  (`favorites.uris` is the only producer), and the vault blobs are excluded by design.

Download and archive import
- `HttpModelArchiveSource`: HTTPS required, `instanceFollowRedirects = false` with a manual
  redirect loop that re-requires HTTPS and caps hops at 3, hard byte ceiling
  (`MAX_DOWNLOAD_BYTES`, 2 GiB) enforced while streaming, Range resume only on a real `206`, and a
  truncated body is an error. `ModelDefinition` requires `https://` URLs.
- `VoskModelArchive`: pre-flight opens the ZIP, bounds entry count and declared size, requires the
  Vosk layout, and extraction canonicalises every target and rejects anything outside the
  destination root. `LocalModelPackageStore` re-validates every persisted `fileName` through
  `safeModelFile` before it is used or deleted, and sanitises imported display names to
  `[A-Za-z0-9._-]`.
- No unsigned/unverified executable is loaded: `VoskRuntime` only reflects the bundled
  `org.vosk.LibVosk`; there is no `System.load`/`loadLibrary`/`dlopen` anywhere in `app/src/main`.

Other boundaries
- Plugin trust: a manifest is installable only when its bytes verify (`SHA256withECDSA`) against a
  public key already in the user's trust store, an existing id cannot be taken over by a different
  key, and **every load re-verifies** the stored manifest bytes, quarantining (not deleting) a bad
  row. The manifest parser rejects unknown permissions/capabilities, path-like entry points and
  oversized fields; no DEX is executed in-process.
- LAN sync: HKDF-SHA256 session key from a 256-bit pairing secret, AES-256-GCM per frame with a
  fresh random IV, authenticated monotonic counter (replay/rollback rejection), direction tag
  (frame reflection), bounded frames (`MAX_FRAME_BYTES` / `MAX_SEALED_FRAME_BYTES`), handshake and
  read timeouts, a fixed remote-command allowlist with range-checked parameters, and `REVOKE`
  closing the listening socket. Untrusted `MediaSession` controllers are rejected outright.
- Remote vision is HTTPS-only with redirects treated as errors, a 1 MiB bounded body and an 8k
  answer cap; it cannot be constructed without an explicit consent object recording that data
  leaves the device.
- Least privilege: the manifest requests only `READ_EXTERNAL_STORAGE` (≤ API 32),
  `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`, `INTERNET`, the two foreground-service
  types actually used, `POST_NOTIFICATIONS` and `WAKE_LOCK`. No `WRITE_EXTERNAL_STORAGE`, no
  `MANAGE_EXTERNAL_STORAGE`, no location/contacts/etc. `android:allowBackup="false"`.
- No sensitive logging: there is **no** `android.util.Log` and no `println` in `app/src/main`, and
  the production `DiagnosticLogger` is `NoOpDiagnosticLogger`.
- Parsers that accept untrusted input are bounded: subtitle import (10 MB, strict encoding,
  structural checks), backup import (25 MiB read cap), plugin manifest (32 KiB), vault index and
  transcript files (size caps + quarantine on corruption).

## 7. Explicit non-execution statement

Nothing was executed. Specifically: **no Gradle task, no build, no compile, no Kotlin
compilation, no lint, no unit test, no instrumentation test, no emulator, no device, no benchmark,
no workflow, and no app run.** No test result, build hash, APK, coverage number or frame timing is
claimed anywhere in this document, because producing one would have required a prohibited command.
The single applied edit and the single authored test are therefore **unverified by execution**;
they are small and were reviewed by reading only.

## 8. Residual risks (not fixed, deliberately)

- **R1 (MEDIUM)** — screen capture / recents thumbnail / screen recording of vault playback, the
  vault list, and the sync pairing secret (D5-01). Concrete plan in D5-01.
- **R2 (LOW)** — exported `MediaSessionService` accepts sleep-timer actions from any app (D5-03).
- **R3 (LOW)** — corrupted `os_app_lock` scope fails open to `OFF` (D5-05).
- **R4** — Keystore loss (factory reset, key invalidation, `clearWrappedKey`) makes vault content
  unrecoverable by design; the UI states this. Never claim recovery.
- **R5** — the vault data key is not `setUserAuthenticationRequired` (required for background
  playback). Device at-rest protection is therefore app-sandbox + Keystore, not a user secret: a
  rooted/unlocked device or a debuggable build can decrypt the vault. Out of scope for the app.
- **R6** — whole-file rollback of a vault container is not detected (no monotonic counter), and
  the plaintext length is observable from the header.
- **R7** — `MediaIdentity` vs `VaultRepository` id grammar mismatch (D5-04): fail-closed today, but
  a future caller that trusts `vaultItemId()` as the storage grammar would be wrong.
- **R8** — the sync pairing secret is transferred by copy/paste and displayed in plaintext on
  screen; combined with R1 a screen recording is equivalent to leaking it. A QR/one-time-code
  handshake would remove the on-screen secret.
- **R9** — `StudioStore` serialises each instance with `@Synchronized`, but several instances exist
  per process (Activity, Studio screen, backup screen, restore journal), so concurrent
  read-modify-write of metadata/settings can lose an update. Transcript file access is safe
  (static `TRANSCRIPT_LOCK`), and each individual `putString` is atomic, so this is a lost-update
  integrity risk, not corruption.
- **R10** — the backup file is unencrypted JSON containing library URIs, user metadata and stored
  transcript text. The export copy warns about URIs and that media files are not copied, but does
  not say in so many words that the file itself is plain text; exporting to a cloud provider
  therefore discloses subtitle text. A one-line copy addition or an optional passphrase/keystore
  encryption is recommended (product decision, not applied).
- **R11** — device QA for this whole domain is still pending: vault playback, Keystore
  create/unwrap, app lock and the keyguard round-trip, sleep-timer alarm with the screen off,
  notification/Bluetooth resume under the gate, and the exported-service behaviour.

## 9. Doc-vs-code drift observed (informational)

- `docs/OS4.0-PRIVATE-VAULT-SECURITY.md` still describes the original design: Keystore alias
  `os.vault.master` and container version 1. The code now uses a **wrapping key** `os.vault.wrap`
  plus a wrapped 256-bit data key, and writes **version 2** headers (v1 stays readable with its
  legacy prefix-less tag). The document should be refreshed on the next docs pass.
- The same document's threat table says "no exported provider or service". That is no longer
  literally true: `OsPlaybackService` is exported (required for `MediaSession`) and is protected by
  `onConnectAsync` rejecting untrusted controllers plus the playback gate, not by being
  unexported.

## 10. Verdict

No CRITICAL or HIGH defect was found in Domain 5, and no confirmed defect that is both
exploitable/correctness-impacting and safely fixable within the authorized, non-executable scope
remained. One LOW truthfulness defect was fixed (`AppLockPolicy.statusLabel`), with a test
authored to pin it. Four confirmed findings (one MEDIUM) are documented with the reason they were
not repaired. This is an honest static result, not a security certification, and the vault, app
lock, backup and sync paths remain unverified on a device.

## 11. Change log for this audit

- `app/src/main/java/com/path/player/security/lock/AppLockPolicy.kt` — vault branch of
  `statusLabel` now states that the vault re-locks on every return; doc comment records that
  `AppLockTimeout` applies to the whole-app gate only. (D5-02)
- `app/src/test/java/com/path/player/security/lock/AppLockPolicyTest.kt` — new test
  `vault status copy never promises a grace window it does not grant`. Authored, not run.
- `docs/OS6.0-DOMAIN5-SECURITY-PRIVACY-AUDIT-2026-12-26.md` — this report.

No manifest, permission, dependency, schema, version, signing, release, workflow, tag, PR, merge or
branch change was made.

## 12. Commit and push status

| Item | Value |
| --- | --- |
| Branch | `development/os-6.0-media-intelligence-20261223` (the only branch written or pushed) |
| Base (preflight) | `0568f5ebc275efbfd79a11283a453727a8a5e037` |
| Audit commit | `dedfb76825d33d163ec51894c69af234fa8c1dda` — `fix(security): domain 5 audit repairs (vault-lock status truthfulness)`; contains the code fix, the authored test and this report |
| Push | `git push origin HEAD:development/os-6.0-media-intelligence-20261223` → `0568f5e..dedfb76  HEAD -> development/os-6.0-media-intelligence-20261223` (fast-forward, no force) |
| Local vs remote HEAD | `git rev-parse HEAD` = `git ls-remote origin refs/heads/…` = `dedfb76825d33d163ec51894c69af234fa8c1dda`; `git rev-list --left-right --count HEAD...FETCH_HEAD` → `0  0` |
| Worktree after the push | clean, no untracked files (`git status --porcelain=v1 -uall` empty) |
| Follow-up | a second, documentation-only commit records this table (§12 was written after the audit commit, so its own SHA is intentionally not embedded; read it from `git log`). Branch equality was re-verified the same way after it. |

Everything above was verified with `git` plumbing only — no build, test, lint, emulator or device
command was used to produce this status.
