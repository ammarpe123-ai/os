# OS 5.1 — UNIT VAULT audit and remediation

- Repository: `ammarpe123-ai/os`
- Source branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
- Verified base HEAD: `2a944861ca6dd6c93564a876df40b81e35f8896b` (`git rev-parse HEAD` before any change)
- Audit branch (this unit only): `audit/os51-unit-vault`
- Scope: vault security boundary, app lock and authorization, encryption/keystore/data
  source, backup/restore, persistence/atomic writes, privacy isolation, process death and
  recovery.
- No change to version, package, schema, permission, dependency, signing or release
  settings. PR #11, `main`, the shared source branch and other units' branches were not
  touched.

This is an adversarial pass, not a bug-free claim. Only defects that were reproduced and
then fixed are counted. Risks that were reviewed but intentionally left are listed
separately and are not counted as fixes.

## Environment

```bash
export JAVA_HOME=/workspace/tools/jdk17          # Temurin 17.0.21.1
export ANDROID_HOME=/workspace/tools/android-sdk  # platform 36, build-tools 35/36
export GRADLE_USER_HOME=/workspace/tools/gradle-home
```

## Confirmed defects fixed (3)

### V1 — Vault listed and sized items whose ciphertext was gone (Medium)

Reproduction (JVM): import two items, delete one `<id>.osv` file to simulate ciphertext
loss, then call `list()`.

Observed before the fix:

```
list=[VaultItem(id=<lost>, plaintextSizeBytes=512), VaultItem(id=<kept>, ...)]
openReader(lost)=null
totalPlaintextBytes()=768
```

Root cause: `reconcileOrphans()` only removed ciphertext files that the index did not
reference. An index entry whose ciphertext had disappeared (external loss, interrupted
write, manual cleanup) was never pruned, so the vault advertised an item that could not be
played or exported and counted its bytes in the storage summary.

Fix (`VaultRepository`):

- `list()` returns only entries whose ciphertext file still exists.
- `totalPlaintextBytes()` counts only entries whose ciphertext still exists.
- `reconcileOrphans()` tracks ciphertext that is present (`presentIds`) versus ids still
  recoverable through a `.osv.deleting` marker (`markerIds`). Index entries in neither set
  are dropped from the index (best effort; a failed prune cannot break listing because
  `list()` also filters).

A marker whose rename fails stays in `markerIds`, so a retryable restore is never pruned
(existing `a failed marker rename keeps the item indexed` behaviour is preserved).

Tests (`VaultRepositoryTest`):

- `an item whose ciphertext disappeared is dropped from the list and totals`
- `an item with a delete marker is kept even when the ciphertext path is empty`

### V2 — Interrupted index writes leaked an atomic temp file forever (Low)

Reproduction (JVM): import an item, create `index.json.987654321.tmp` (the real
`AtomicFileWriter` staging name) and `index.json.tmp`, call `list()`.

Observed before the fix: `index.json.987654321.tmp` still existed after `list()`.

Root cause: `reconcileOrphans()` matched `file.name == "index.json.tmp"`, but
`AtomicFileWriter` stages `"<target>.<random>.tmp"` via `File.createTempFile`, so the exact
name never occurs. Every process death mid-index-write left a plaintext metadata copy in
the vault directory that was never reclaimed.

Fix: match `name.startsWith("index.json.") && name.endsWith(".tmp")`, which covers both the
real random-suffixed staging files and the legacy exact name. Only one writer instance
(`VaultScreen`) exists and its `list`/`import`/`delete` are `@Synchronized` on the same
repository, so a live staging file cannot be reclaimed mid-write.

Tests (`VaultRepositoryTest`):

- `stale atomic index temp files are reclaimed`

### V3 — Decrypted export staging could survive a crash in the cache (Low–Medium, privacy)

Reproduction: the vault export decrypts into `cacheDir/vault-export-*.bin` and deletes it in
a `finally`. A process death between staging and deletion skips the `finally`, leaving
decrypted vault plaintext on disk. The generic `CacheCleanupPolicy` only reclaims owned
cache files after 24 h **and** a user-initiated cleanup, so the plaintext could persist
indefinitely.

Fix: new pure `security/vault/VaultExportStaging.purgeStale(cacheDir, activePaths)` deletes
`vault-export-*` files that are not leased by a live export (`CacheLeaseRegistry`).
`VaultScreen` calls it on open, before listing. Active exports hold a lease, so an in-flight
export is never deleted.

Tests (`VaultExportStagingTest`):

- `reclaims unleased vault export staging and keeps everything else`
- `missing cache directory is a no-op`
- `an active lease is never deleted even if the file is stale`

## Reviewed, not fixed (risks, not counted)

- R1 — `PlaybackAccessPolicy` evaluates `COMMAND_SET_MEDIA_ITEM` /
  `COMMAND_CHANGE_MEDIA_ITEMS` against the *current* media, not the item being loaded. A
  trusted controller could therefore set a vault item while the vault gate is armed; the
  transition/`playWhenReady`/`isPlaying` listeners then pause it, and `prepare` is blocked
  once the current item is the vault URI, so no decryption is started. Fixing this cleanly
  needs the pending media item, which `onPlayerCommandRequest` does not receive. Left as a
  documented residual risk; not an exploitable path for the trusted system controllers that
  are actually allowed.
- R2 — The service's `VaultRepository` and `VaultScreen`'s `VaultRepository` are separate
  instances, so their `@Synchronized` locks do not coordinate. The service only calls
  `openReader` (read), never `list`/`import`/`delete`/`reconcile`, so no write/read race was
  reproduced. Not changed.
- R3 — `vault/index.json` stores metadata (display name, mime, plaintext size, created
  time) unencrypted in app-private storage. The vault encrypts media content only. Changing
  the index to ciphertext is a schema change and out of scope for a bug-fix pass.
- R4 — There is no directory fsync between ciphertext creation and the index commit, so a
  crash can leave an index entry whose ciphertext directory entry was not durable. V1 now
  prunes such a phantom entry on the next open; the narrow window itself is unchanged.
- R5 — `AppLockStore.save` persists through `SharedPreferences.apply()` (asynchronous). A
  process death within milliseconds of enabling the lock could lose it. The store is shared
  with appearance settings, so it was not changed here; `commit()` for the security flag is
  a suggested follow-up.
- R6 — V3 bounds, but does not eliminate, decrypted export plaintext on disk: it is removed
  the next time the vault is opened rather than at the instant of the crash. Eliminating it
  entirely would mean streaming decryption straight into the SAF target, which changes the
  documented "a failed export must not truncate the user's chosen document" trade-off.

## Verification (commands actually run)

```bash
./gradlew --no-daemon :app:testDebugUnitTest --tests 'com.path.player.security.vault.*'
./gradlew --no-daemon :app:testDebugUnitTest \
    :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug
```

Results:

- Focused vault tests: BUILD SUCCESSFUL (all `VaultCryptoTest`, `VaultKeyEnvelopeTest`,
  `VaultRepositoryTest`, `VaultExportStagingTest` green).
- Full `:app:testDebugUnitTest`: **1205 tests, 0 failures, 0 errors, 0 skipped** (171 suites).
- `:app:lintDebug`: **BUILD SUCCESSFUL**, 0 errors (93 warnings, 14 hints — pre-existing).
- `:app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL (instrumented vault tests compile).
- `:app:assembleDebug`: BUILD SUCCESSFUL.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`, SHA-256
  `07c545e5f79b70ac5752fcf6f6a16d2e6d6dcf377de6dc5b9f6ec135469f08fc` (debug-signed).

## Files changed

- `app/src/main/java/com/path/player/security/vault/VaultRepository.kt` (V1, V2)
- `app/src/main/java/com/path/player/security/vault/VaultExportStaging.kt` (new, V3)
- `app/src/main/java/com/path/player/ui/studio/VaultScreen.kt` (V3 wiring)
- `app/src/test/java/com/path/player/security/vault/VaultRepositoryTest.kt` (V1, V2 tests)
- `app/src/test/java/com/path/player/security/vault/VaultExportStagingTest.kt` (new, V3 tests)

## Residual risk / device QA

No emulator or physical device is available in this environment (`/dev/kvm` absent), so the
instrumented vault tests (`AndroidKeystoreVaultKeyProviderTest`, `VaultDataSourceTest`,
`OsPlaybackSessionGateInstrumentedTest`) compile but were **not executed**. Vault playback
through `osvault://`, Keystore reset behaviour, app-lock keyguard round-trips, PiP exclusion
and rotation re-gating remain **device-QA pending** and are not claimed as verified here.

## Final head

Base commit: `2a944861ca6dd6c93564a876df40b81e35f8896b`.
Substantive commit (code + tests + this document): `188453a6924ac6813d334a0fdeb8ba65e539f084`.
Branch tip: see `git rev-parse HEAD` on `audit/os51-unit-vault`.
