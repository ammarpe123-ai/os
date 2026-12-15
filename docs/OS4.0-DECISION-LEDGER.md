# OS 4.0 Decision & Findings Ledger

Running record of design decisions, discovered constraints and verification results for the
OS 4.0 foundation milestone.

## D-001 — Branch isolation
- **Decision:** build only on `openhands/os-4.0-foundation-20261215`, branched from
  `openhands/os-3.1-comprehensive-bugfix-20261215` @ `a22ded2`.
- **Why:** the user required an isolated, reversible milestone that cannot disturb `main`
  or the OS 3.1 lines.
- **Consequence:** Draft PR targets the OS 3.1 bugfix branch, never `main`.

## D-002 — No new Gradle modules for OS 4.0 foundation
- **Decision:** add `os4/` and `security/vault/` packages inside `:app` instead of new
  modules.
- **Why:** `MainActivity` hoists playback, library and studio state; new modules would
  require moving that state and risk OS 3.1 regressions. The repository guide explicitly
  keeps state hoisted.
- **Revisit:** when the feature set stabilises, extract `:feature:private-vault` and
  `:core:capability` as the modular-architecture doc proposes.

## D-003 — Capability truthfulness
- **Decision:** `os4/OsFeatureCatalog` and `os4/MediaCapabilityReport` are the only source
  of capability claims; the UI renders them verbatim.
- **Why:** OS 3.1 established "never fake inference or metrics"; OS 4.0 extends that to
  containers/codecs/HDR.
- **Consequence:** AV1/HDR are reported per-device from `MediaCodecList`, never hard-coded.

## D-004 — Vault crypto construction
- **Decision:** AES-256-GCM from Android Keystore; chunked container with per-chunk nonce
  derived from a random base nonce XOR chunk index; AAD binds header digest + index +
  final flag.
- **Why:** authenticated encryption is the only safe primitive for "real encryption";
  chunking enables random access for playback without plaintext temp files.
- **Rejected:** XOR/obfuscation (not encryption), password-derived keys without a KDF,
  encrypt-to-cache-then-play (leaves plaintext at rest).

## D-005 — Vault playback path
- **Decision:** register `osvault://` with a Media3 `DataSource.Factory` in `OsPlayerEngine`;
  the service owns decryption.
- **Why:** MediaSessionService is the sole player owner; keeping decryption there preserves
  background playback and avoids exporting a provider.
- **Risk:** device playback unverified here (no emulator); flagged for QA.

## D-006 — Semantic search scope
- **Decision:** implement TF-IDF cosine ranking over transcript segments and label it
  "semantic ranking (lexical)"; do not claim embeddings.
- **Why:** no embedding model is bundled and bundling one would be a dependency change
  without a validated runtime.

## D-007 — Experience modes persistence
- **Decision:** store the experience mode inside the existing `os_appearance` preferences
  with an additive key and a `ADVANCED` default.
- **Why:** zero migration; older installs keep current behaviour.

## F-001 — Toolchain
- **Finding:** the sandbox had no JDK or Android SDK. Installed Temurin JDK 17 and
  cmdline-tools with `platforms;android-36` / `build-tools;36.0.0`.
- **Result:** baseline `:app:assembleDebug` succeeded before changes.

## F-002 — No emulator
- **Finding:** `/dev/kvm` absent, so instrumentation tests cannot run.
- **Consequence:** instrumentation tests are compiled (`assembleDebugAndroidTest`) and
  marked **unrun**; device QA is required for vault playback, PiP and gestures.

## F-003 — Existing speed clamp
- **Finding:** `MainActivity` clamped speed to 0.25×–2.0×, below the OS 4.0 0.25×–4.0× goal.
- **Action:** replaced the literal clamp with `PlaybackEnginePolicy.clampSpeed`.

## S-001 — Header nonce reuse
- **Finding:** the first container draft encrypted the header tag with the same GCM nonce
  as chunk 0 (`baseNonce XOR 0`), which is catastrophic nonce reuse under AES-GCM.
- **Action:** the header now uses a disjoint nonce domain (`chunk index -1`), and
  `VaultCryptoTest` asserts the header nonce differs from the chunk-0 nonce.
- **Status:** fixed and covered by JVM tests.

## S-002 — Vault UI and concurrency hardening
- **Finding:** `VaultScreen` called `repository.isAvailable()` during composition, which can
  generate a Keystore key on the main thread, and concurrent imports could lose index entries.
- **Action:** availability is now resolved on `Dispatchers.IO` with a loading state, and
  `VaultRepository.import` / `delete` / `removeAll` are `@Synchronized`.
- **Status:** covered by compilation, lint and the existing repository tests.

## V-001 — Verification log
- Baseline build: PASS (before changes).
- Final `:app:testDebugUnitTest`: PASS — 554 tests, 0 failures, 0 skipped
  (54 are new OS 4.0 / vault / learning / semantic tests).
- Final root `test` (core modules): PASS.
- `:app:lintDebug`: PASS (no lint errors).
- `:app:assembleDebug`: PASS.
- `:app:assembleRelease`: PASS.
- `:app:assembleDebugAndroidTest`: PASS (compiled only).
- Instrumentation tests `AndroidKeystoreVaultKeyProviderTest` and `VaultDataSourceTest`:
  **unrun** — the environment has no emulator and no `/dev/kvm`.
- Debug APK: `com.path.player` 4.0.0 (code 7), minSdk 26, targetSdk 36,
  signed with the Android debug certificate. Exact size/hash are recorded in the PR and
  release notes because the APK is rebuilt from the final docs commit.
