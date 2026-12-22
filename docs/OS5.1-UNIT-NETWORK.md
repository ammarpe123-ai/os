# OS 5.1 — Unit NETWORK audit & remediation (2026-12-22)

Independent adversarial bug hunt on the **NETWORK** scope: LAN sync protocol/crypto/transport/
discovery, plugin manifests/registry/signatures/runtime/sandbox/import, remote HTTP providers, and
network timeouts/limits/replay/error handling/lifecycle.

- Source branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
- Verified source HEAD before work: `2a944861ca6dd6c93564a876df40b81e35f8896b`
- Isolated work branch: `audit/os51-unit-network`
- Not touched: source branch, PR #11, `main`, other units' branches, signing/release settings.

This is a targeted audit, not a bug-free claim. Two confirmed defects were fixed with regression
tests; five further confirmed/low-risk issues are documented as residual risk (some in code that is
not JVM-unit-testable or not reachable through any public API). Vault encryption and playback
service internals were deliberately out of scope and untouched.

## Confirmed defects fixed

### NET-1 — `SecureChannel` accepted its own sealed frames (cross-direction replay / reflection)

- **Severity:** Medium (security).
- **Files:** `app/src/main/java/com/path/player/sync/SyncCrypto.kt`,
  `app/src/main/java/com/path/player/sync/LocalSyncTransport.kt`.
- **Root cause:** Both peers derive the *same* session key from the pairing secret and use
  independent but identically-structured counter spaces that both start at 0. The AES-256-GCM AAD
  covered `associatedData + counter + protocol version` but **not the direction** that produced the
  frame. `open()` therefore accepted a frame that the same channel had just produced: the counter
  (`0`) satisfied `counter >= receiveCounter`, and the key/AAD were identical. A LAN attacker who
  captures a frame can reflect it back to the side that sent it, and it decrypts and is processed as
  a genuine inbound message. The initial host→client `STATE` frame is the easiest target (host
  `receiveCounter` is still `0` when it is on the wire), and a reflected client `COMMAND` can be
  delivered back to the client. The class doc claimed replay protection, but replay was only blocked
  *within* one direction.
- **Evidence the defect was real (pre-fix):** the pre-existing tests
  `seal and open round-trips` and `counters are scoped to a single session channel` called
  `channel.open(channel.seal(...))` on the *same* `SecureChannel` and asserted success — i.e. the
  test suite itself encoded the reflection weakness.
- **Fix:** bind the direction into the authenticated data. `SecureChannel(key, Direction)` now takes
  a `Direction` (`HOST`/`CLIENT`); `seal` authenticates `localDirection.tag`, `open` authenticates
  `peerDirection.tag`. `SyncHandshake.host` builds a `HOST` channel and `SyncHandshake.client` a
  `CLIENT` channel, so a host frame only verifies on the client and vice versa. Reflecting a frame
  back to its sender now fails the GCM tag and surfaces as `SecurityException`.
- **Tests (`SyncCryptoTest`):** `a channel rejects its own sealed frame to block reflection`,
  `a host frame is rejected when reflected back to the host`, plus `host seal and client open
  round-trips` / `client seal and host open round-trips`. All other crypto tests were adapted to the
  directional model without weakening them (tamper, replay, nonce, wrong-key, cross-session replay).
- **Residual:** direction binding closes reflection; cross-session replay was already blocked by the
  random per-handshake salt. Nothing outside `SyncHandshake` constructs a `SecureChannel`.

### NET-2 — `SyncSettingsSnapshot` accepted payloads the wire protocol cannot encode

- **Severity:** Low (correctness / robustness).
- **Files:** `app/src/main/java/com/path/player/sync/SyncState.kt`,
  `app/src/main/java/com/path/player/sync/SyncProtocol.kt`.
- **Root cause:** `SyncSettingsSnapshot` limited the payload to `64 * 1024` **characters**, while
  `SyncProtocol` bounds a single field value to `MAX_VALUE_BYTES = 8 * 1024` **bytes** (and the
  length prefix is a 16-bit unsigned short). A snapshot whose payload was between 8 193 bytes and
  64 K characters constructed successfully but `SyncProtocol.encode(SyncProtocol.state(snapshot))`
  threw `IllegalArgumentException`. On the host path (`LocalSyncHost.serve`) the initial-state write
  then failed and the connection was dropped silently; `LocalSyncClient.sendState` threw. The two
  size limits disagreed and nothing enforced the invariant "constructible ⇒ encodable".
- **Reproduction:** `SyncSettingsSnapshot(0, 0, "x".repeat(9000))` constructs, then
  `SyncProtocol.encode(SyncProtocol.state(it))` throws.
- **Fix:** validate the payload's **UTF-8 byte length** against the protocol's per-field ceiling at
  construction (single source of truth). `SyncProtocol.MAX_VALUE_BYTES` is now `internal` and
  documented; `MAX_PAYLOAD_CHARACTERS` is replaced by `SyncSettingsSnapshot.MAX_PAYLOAD_BYTES`.
  Every snapshot the model accepts is now encodable.
- **Tests (`SyncProtocolTest`):** `a maximum-size settings payload fits the wire field limit`
  (a 4 096-character Persian payload = exactly 8 192 bytes round-trips) and
  `a settings payload one byte over the wire limit is rejected at construction` (fails pre-fix,
  because the old model accepted it and only `encode` threw later).
- **Residual:** the effective payload ceiling is now the honest wire limit (8 KiB bytes) instead of
  64 K characters. No production path builds a payload above a few bytes (the UI sends `"{}"`), so
  this is a latent robustness fix, not a functional regression.

## Confirmed issues documented, not fixed (with rationale)

These are real but either not reachable through a public API, or live in code that is not
JVM-unit-testable without a refactor. Suggested patches are given so a follow-up can act.

- **RISK-1 — `HttpRemoteVisionProvider` (`studio/vision/RemoteVisionQa.kt`), unwired.**
  (a) It performs blocking `HttpURLConnection` IO inside a `suspend fun` with no
  `withContext(Dispatchers.IO)`, so a future caller on a Main-dispatcher coroutine gets
  `NetworkOnMainThreadException`. (b) `instanceFollowRedirects` defaults to `true`, so an HTTPS
  endpoint that answers `3xx` could cause the frame `POST` to be re-sent to a non-consented
  (possibly `http`) target, breaking the consent contract that the endpoint is HTTPS.
  *Suggested patch:* wrap the body in `withContext(Dispatchers.IO)` and set
  `instanceFollowRedirects = false`, treating any `3xx` as an `IOException`. Not fixed here because
  the class depends on `android.graphics.Bitmap` / `android.util.Base64`, so it cannot be
  JVM-unit-tested without first extracting the payload/redirect logic, which would be a speculative
  refactor of unwired code.
- **RISK-2 — sealed-frame overhead vs read cap (`LocalSyncTransport.SyncFraming.read`).** Reads are
  capped at `SyncProtocol.MAX_FRAME_BYTES`, but a sealed frame is the plaintext plus 37 bytes
  (1 version + 8 counter + 12 IV + 16 tag). A near-max plaintext would seal above the cap and be
  rejected. Not reachable today (the largest real message is a ≤8 KiB `STATE`); *suggested patch:*
  cap reads at `MAX_FRAME_BYTES + SEAL_OVERHEAD`.
- **RISK-3 — `LocalSyncHost` REVOKE leaves the listening socket bound.** On `REVOKE` the host sets
  `running = false` and exits the worker but never closes `serverSocket`, so the port stays bound
  until `close()` is called. No public API sends `REVOKE`, so it is not exercised; *suggested patch:*
  close the server socket when handling `REVOKE`.
- **RISK-4 — `PairingSecret.verifyCode` pads short input.** A shorter candidate is left-padded to
  6 digits, so a code with leading zeros (e.g. `012345`) is accepted from the 5-digit input
  `12345`. Low impact (human confirmation only, never a key boundary). Not fixed to avoid a
  provider-dependent, non-deterministic test; *suggested patch:* require exactly 6 digits after
  filtering.
- **RISK-5 — `PluginRegistry.remove(id)` cannot drop a record with an unparseable manifest.**
  `rawId` returns `null` for such a record, so it is never matched and cannot be removed through the
  API, tainting `loadError` indefinitely; `recoverCorruptRegistry` only handles a *wholly* unreadable
  file. *Suggested patch:* add an explicit "purge invalid records" action that drops entries whose
  manifest fails to parse.

## Verification (exact commands / results)

Environment: JDK 17 (Temurin) + Android SDK (platform 36, build-tools 35.0.0), Gradle 8.13,
`--no-daemon`.

```
# Focused (scope)
./gradlew --no-daemon :app:testDebugUnitTest --tests 'com.path.player.sync.*'
  -> BUILD SUCCESSFUL

# Full unit suite
./gradlew --no-daemon :app:testDebugUnitTest
  -> BUILD SUCCESSFUL; 1204 tests, 0 failures, 0 errors, 0 skipped
     (baseline before changes: 1199 tests; +5 net new sync tests)

# Lint + androidTest compile + debug assembly
./gradlew --no-daemon :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug
  -> BUILD SUCCESSFUL; lint 0 errors (93 warnings, 14 hints)
  -> app/build/outputs/apk/debug/app-debug.apk
     sha256 8b1ce4d9f30ae38e1d9244f3b601ec7e3a886573935190ce68023ca5f6712205
```

No physical-device or emulator QA was performed (no `/dev/kvm` in this environment). All sync,
plugin and vision code paths touched or reviewed here remain device-verifiable only for real
socket/NSD/HTTP behaviour.

## Files changed

- `app/src/main/java/com/path/player/sync/SyncCrypto.kt` — directional `SecureChannel`.
- `app/src/main/java/com/path/player/sync/LocalSyncTransport.kt` — handshake passes HOST/CLIENT.
- `app/src/main/java/com/path/player/sync/SyncProtocol.kt` — `MAX_VALUE_BYTES` internal + doc.
- `app/src/main/java/com/path/player/sync/SyncState.kt` — byte-based payload bound.
- `app/src/test/java/com/path/player/sync/SyncCryptoTest.kt` — directional + reflection tests.
- `app/src/test/java/com/path/player/sync/SyncProtocolTest.kt` — payload/wire-limit tests.

Confirmed defects fixed: **2**. Device QA: **pending**.
