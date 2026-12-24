# OS 6.0 Phase 5 — Privacy and Recovery Hardening

Date: 2026-12-24
Branch: `development/os-6.0-media-intelligence-20261223`
Base: `290a292c9caee1e918160307b2323d29912f4f9d` (Phase 4)
Installed `versionName` is unchanged (`4.1.0`); no release step was performed.

This increment implements only Phase 5 of
[`OS6.0-IMPLEMENTATION-ROADMAP.md`](OS6.0-IMPLEMENTATION-ROADMAP.md). It does **not** complete
OS 6.0. By explicit user decision it was **not compiled, not tested, not linted and not run on a
device**. The roadmap's Phase 5 acceptance ("device evidence attached to the ledger") therefore
remains **open**: the code and the test sources exist, the run does not.

---

## 1. What changed

| Area | File | Change |
| --- | --- | --- |
| Vault export | `security/vault/VaultRepository.kt` | New `VaultExportOutcome` + `exportChecked`; the whole container authenticates before the first plaintext byte. |
| Vault UI | `ui/studio/VaultScreen.kt` | Export uses `exportChecked` and reports not-found / unavailable / integrity failure / partial write as distinct, non-leaky Persian messages. |
| App lock | `security/lock/AppLockPolicy.kt` | `enforceDeviceSecure(...)` refuses to persist an enabled lock the platform cannot verify. |
| App lock | `security/lock/AppLockSessionState.kt` (new) | Saved-state codec extracted from `MainActivity`, so rotation vs process death is testable. |
| App lock | `MainActivity.kt` | `updateAppLock` enforces device security; the playback gate is published **synchronously** on `ON_STOP`, `ON_START`, unlock, disable and settings change instead of waiting for a recomposition. |
| Backup | `studio/BackupModels.kt` | Tolerant `decodeReporting` with `BackupDecodeReport` / `BackupSkippedRecord` / `BackupSkipReason`; strict `decode` unchanged. |
| Backup UI | `ui/studio/BackupScreen.kt` | Import uses the tolerant decode and shows a Persian per-section breakdown of skipped records, before and after restore. |
| Capability catalog | `os4/OsFeatureCatalog.kt` + `app/src/test/resources/os4-capability-matrix.json` | Three truthful entries: `security.vault.export`, `security.playback.gate`, `ecosystem.backup.recovery` (all `PARTIAL`). |

No dependency, permission, signing, release, package, manifest or schema change. No network
upload, no telemetry, no bundled model.

## 2. Vault export and restore (A)

### Implemented

- `VaultRepository.exportChecked(id, output): VaultExportOutcome` verifies **every chunk** of the
  container before writing a single byte, then copies the authenticated plaintext. Outcomes:
  `EXPORTED`, `NOT_FOUND` (no item or no ciphertext), `UNAVAILABLE` (Keystore key unreadable),
  `INTEGRITY_FAILED` (header, length or any chunk failed authentication), `IO_FAILED` (the
  destination refused bytes).
- A container whose header or length fails validation now reports `INTEGRITY_FAILED` rather than
  looking like a deleted item.
- `export(id, output)` keeps its existing streaming behaviour and its documented failure mode
  (it throws when it reaches a corrupt chunk). It exists for callers that stage the output, and the
  difference is documented where the code lives.
- `VaultScreen` exports through app-private staging and the checked variant. A corrupt item now
  produces the message «دادهٔ رمزنگاری‌شده یکپارچه نیست (آسیب یا دست‌کاری). به‌دلیل امنیت، هیچ بایتی
  از خروجی نوشته نشد.» and never a partial document. Messages never contain a vault id, path or
  plaintext.

### What "restore" means here

The vault has no encrypted-container import, by design: a `.osv` file is only readable with the
device Keystore key that produced it. Restore means re-importing exported plaintext, which the
repository re-encrypts with a fresh file id, nonce and data key. Both halves are covered by the
authored instrumentation test (export → re-import → export → byte equality).

### Explicit limitations

- A device factory reset destroys the Keystore-wrapped data key; ciphertext becomes unrecoverable.
  This phase does not add key escrow or a recovery phrase, and the UI continues to say so.
- `exportChecked` reads the container twice (verify, then copy). That is the price of "no partial
  plaintext for any caller"; large vault files export slower.
- The integrity check is per chunk plus the authenticated header. It detects corruption and
  tampering, not a malicious replacement by an attacker who also holds the Keystore.
- Playback of vault media is still **not device-verified** in this environment.

## 3. App lock (B)

### Implemented / verified by construction

- **No secure lock screen**: the settings screen already blocked enabling; now the write path is
  also guarded. `AppLockPolicy.enforceDeviceSecure(settings, deviceSecure)` returns the requested
  settings only when they are enforceable, otherwise `OFF`. `MainActivity.updateAppLock` applies it
  before persisting, so no code path can store an unenforceable lock. `AppLockScreen` still refuses
  to unlock when `KeyguardManager.isDeviceSecure` is false and offers Android security settings
  plus an explicit "disable OS lock" action.
- **Timeout**: unchanged semantics (immediate / 30 s / 1 m / 5 m, `>=` comparison), still persisted
  synchronously in `os_app_lock`.
- **Rotation**: the saved lock flags live in `rememberSaveable` with a per-process id. Rotation keeps
  the process, so an unlocked session stays unlocked; a rotation is also explicitly not treated as
  backgrounding (`isChangingConfigurations`). The codec is now `AppLockSessionState`, used by both
  savers.
- **Process death**: a restored process has a new id, so `AppLockSessionState.restore` returns null
  and the UI falls back to the persisted state, which is locked. The app lock and the vault playback
  lock both re-arm.
- **Notification resume**: `PlaybackAccessGate` is now published synchronously in `ON_STOP` (vault
  gate) and `ON_START` (timeout decision), plus on unlock, disable and settings change. The playback
  service still rejects mutating commands for gated media and pauses a gated item that starts
  playing, and `COMMAND_STOP`/read-only commands remain allowed so the system can always end a
  session.

### Explicit limitations

- OS never implements its own PIN/biometric stack and does not claim any: verification is delegated
  to `KeyguardManager`. A compromised platform keystore/lock screen is out of scope.
- Library metadata, history, playlists, subtitles and settings remain unencrypted at rest; only the
  vault container is encrypted. The app lock gates the UI, not the files.
- If the platform wrongly reports "no secure lock screen" the lock is stored as off (fail-safe for
  security, but possible UX surprise). Nothing unlocks silently.
- `rememberSaveable` rotation behaviour itself is Compose runtime behaviour; the tests assert the
  codec MainActivity uses, not the framework. End-to-end rotation/notification UI automation is
  still pending.
- Device QA for the keyguard prompt, session gating, PiP and rotation remains pending.

## 4. Backup and recovery (C)

### Implemented

- `BackupCodec.decodeReporting(serialized): BackupDecodeReport` keeps valid records and reports each
  skipped one as `BackupSkippedRecord(section, index, reason)`. `BackupSkipReason` is a code
  (`MISSING_URI`, `MISSING_ID`, `MISSING_NAME`, `UNKNOWN_RULE`, `TOO_MANY_CUES`, `INVALID_RECORD`);
  no record text, URI or file name is retained for the report.
- File-level checks stay strict for **both** decoders: blank/oversized file, missing or wrong
  checksum, unsupported schema version, and a section that exceeds its count limit reject the whole
  file. Corrupt records are the only thing the tolerant path absorbs.
- A transcript is skipped **whole**, never partially: restoring a subset of cues would silently
  change subtitle timing.
- `BackupCodec.decode` (strict) is unchanged and still used by `BackupRestoreJournal`, so a rollback
  snapshot is still all-or-nothing.
- `BackupScreen` shows «رکوردهای ناخوانا نادیده گرفته می‌شوند: تاریخچه ۲، زیرنویس ۱» before the
  user confirms, and repeats the skipped count in the success notice. Counts use Persian digits.
- Vault isolation is unchanged: `osvault://` references are still filtered out of history,
  playlists, metadata, transcripts and favourites before anything is written.

### Explicit limitations

- Merge semantics are unchanged (last-writer-wins by timestamp). Reported skips do not change which
  surviving record wins.
- The restore journal rollback remains strict: a corrupt journal is quarantined as
  `backup-restore.journal.corrupt-<timestamp>` and never applied, and no UI surfaces that
  quarantine file yet.
- No schema change was made, so no migration was needed; the existing `LibraryMigrationTest` keeps
  covering transcript JSON loading.
- A skipped record is unrecoverable from that file. The UI reports the loss; it does not repair it.

## 5. Capability states (truthful)

| Id | Status | Meaning |
| --- | --- | --- |
| `security.vault` | `IMPLEMENTED` | Unchanged container/playback claim; device playback still unverified. |
| `security.app.lock` | `PARTIAL` | Unchanged claim; real keyguard prompt needs a device with a secure lock screen. |
| `security.vault.export` | `PARTIAL` | Integrity-checked export implemented; device export/restore run pending. |
| `security.playback.gate` | `PARTIAL` | Service-level gate implemented; end-to-end MediaSession/notification proof pending. |
| `ecosystem.backup` | `IMPLEMENTED` | Existing export/restore claim. |
| `ecosystem.backup.recovery` | `PARTIAL` | Tolerant decode + reporting implemented; device run pending. |

"Partial" is not modesty: the code exists and is exercised by authored tests, but no run happened
in this increment.

## 6. Tests authored, **not executed**

User decision: defer app/device testing until the complete OS 6.0 build. No Gradle task, unit test,
lint, instrumentation test, emulator or device check was run for this phase.

New:

- `app/src/test/java/com/path/player/security/vault/VaultExportIntegrityTest.kt` — corrupt last chunk
  yields `INTEGRITY_FAILED` with zero bytes written; streaming `export` still throws; healthy export
  is byte-exact; missing id / unusable keystore / truncated container outcomes.
- `app/src/test/java/com/path/player/studio/BackupCodecReportingTest.kt` — skip + report for missing
  URI, unknown rule, invalid cue and non-object record; strict decode still throws; checksum/schema/
  section-limit rejection; clean round trip has no skips; reports carry no record content.
- `app/src/test/java/com/path/player/security/lock/AppLockDevicePolicyTest.kt` — no-secure-lock
  enforcement, scope/timeout matrix, rotation (same process id) vs process death (new id),
  cold-start lock, notification-resume command matrix.
- `app/src/androidTest/java/com/path/player/security/vault/VaultCorruptChunkExportInstrumentedTest.kt`
  — real Keystore: corrupt chunk rejected with zero bytes, metadata still listed, healthy export
  restores into the vault, missing/truncated containers reported without exceptions.
- `app/src/androidTest/java/com/path/player/security/lock/AppLockMatrixInstrumentedTest.kt` — device
  matrix: keyguard consistency and no-secure-lock path, synchronous timeout persistence, rotation
  flag, process death, notification resume while armed. Uses its own preferences file and never
  modifies device security.
- `app/src/androidTest/java/com/path/player/studio/BackupRecoveryInstrumentedTest.kt` — device
  `org.json`/SharedPreferences: corrupt record reported and valid one restored, corrupt journal
  quarantined with data preserved, section limit and checksum rejection. Restores the previous
  history in `@After`.

Updated:

- `app/src/test/java/com/path/player/engine/playback/PlaybackAccessGateTest.kt` — notification resume
  cannot mutate gated media, `COMMAND_STOP`/reads stay allowed, an armed gate notifies the service.
- `app/src/androidTest/.../engine/playback/OsPlaybackSessionGateInstrumentedTest.kt` — whole-app gate
  rejects ordinary media, gate arm/unlock applies to the same connected controller, read-only
  commands stay available while gated.

Recommended first run (when verification is allowed):

```bash
./gradlew --no-daemon :app:testDebugUnitTest --tests '*VaultExportIntegrityTest' \
  --tests '*BackupCodecReportingTest' --tests '*AppLockDevicePolicyTest' --tests '*PlaybackAccessGateTest'
./gradlew --no-daemon :app:compileDebugAndroidTestKotlin
./gradlew --no-daemon :app:connectedDebugAndroidTest
./gradlew --no-daemon :app:lintDebug
```

## 7. Residual risks

1. No execution: every claim above is a code reading, not a measured result. Compilation errors in
   the new/changed test sources are possible.
2. Vault playback, app lock, PiP, notification resume and rotation remain device-unverified.
3. `exportChecked` doubles read I/O for large items; a very large vault item exports noticeably
   slower.
4. Backup skip reporting is per record; a corrupted byte inside a record silently used to reject
   the file — now that record is dropped and reported, which is a deliberate trade-off the user
   must see and acknowledge.
5. Platform limitations stand: no key recovery after Keystore loss, no app-level cryptographic
   protection for library metadata, no biometric guarantee beyond `KeyguardManager`.

## 8. Phase 5 completion statement

Phase 5 code and test sources are complete for review. Phase 5 is **not verified**, and completing
Phase 5 does **not** complete OS 6.0: Phase 6 (large screens and TV) and the whole-build verification
gate remain open.
