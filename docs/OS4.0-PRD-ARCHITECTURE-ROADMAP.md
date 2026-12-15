# OS 4.0 — Product Requirements, Architecture and Phased Roadmap

**Document ID:** OS4-PRD-001
**Branch:** `openhands/os-4.0-foundation-20261215`
**Base:** `openhands/os-3.1-comprehensive-bugfix-20261215` @ `a22ded2937ec41df35f24c82a42aaa2c0603e9b1`
**Target:** `openhands/os-3.1-comprehensive-bugfix-20261215` (Draft PR only, never `main`)
**Status:** Foundation milestone — truthful partial delivery. See the capability matrix for
what is implemented now versus planned, experimental or unavailable.

---

## 1. Product intent

OS 4.0 turns the OS player from a capable local player into a **local-first media
workstation**. It keeps the OS 3.1 guarantees — offline core, honest engine reporting,
Persian-first RTL UI, no fake controls — and adds five structural pillars:

1. **Professional playback engine** — capability discovery, decoder policy, precise
   transport, tracks and container awareness.
2. **Smart media library** — incremental indexing, duplicate/invalid detection, batch
   actions, Smart Resume.
3. **AI & subtitle intelligence** — real on-device ASR where a model is installed, Persian
   normalization, WER/CER, honest engine status.
4. **AI media assistant** — grounded answers from transcripts and metadata only.
5. **Media Studio** — subtitle/audio/video inspection and editing tools.
6. **Premium UX** — Simple / Advanced / Professional experience modes, accessible and
   responsive, full Persian RTL.
7. **Security & privacy** — a Private Media Vault with **real authenticated encryption**
   and Android Keystore key management.
8. **OS ecosystem** — backup/restore, optional sync boundaries, TV/tablet layout, plugin
   and model-center surfaces.

The six differentiators are: Smart Timeline, Universal Subtitle Intelligence, Semantic
Video Search, Adaptive Player, Learning Mode, and the Private Media Vault.

## 2. Non-negotiable rules

- **Never fake capability.** Every feature carries one status: `IMPLEMENTED`,
  `PARTIAL`, `EXPERIMENTAL`, `PLANNED`, or `UNAVAILABLE`, with a blocker when it cannot run.
- **No placeholder controls.** A button exists only when it changes real behaviour.
- **Local-first.** Media never leaves the device unless the user explicitly consents to a
  specific online action. The vault never uploads anything.
- **Preserve user data.** No destructive schema or storage migration. Existing
  SharedPreferences and file layouts stay readable.
- **`minSdk 26`, `com.path.player`, backup schema unchanged.**
- **Cryptography is never DIY.** The vault uses Android Keystore AES-256-GCM with a
  versioned, chunked, authenticated container. Obfuscation is never labelled encryption.

## 3. Architecture

### 3.1 Layering (unchanged contracts, extended)

```
:app (composition root, screens, MainActivity state hoist)
  ├── :core:common            OsResult, OsError, clock, dispatcher, diagnostics
  ├── :core:media-model       platform-neutral MediaItem / VideoId
  ├── :core:playback-api      PlaybackCommand / PlaybackSnapshot / PlaybackController
  ├── :core:library-api       MediaLibraryRepository contract
  └── :platform:execution     bounded task dispatcher
```

OS 4.0 adds **capability-oriented packages inside `:app`** rather than new Gradle modules,
because the existing composition root already owns playback, library and studio state and
splitting it now would risk OS 3.1 regressions:

| Package | Responsibility |
|---|---|
| `os4/` | Feature catalog, experience modes, media capability report, playback engine policy |
| `security/vault/` | Authenticated-encryption container, Keystore key provider, repository, Media3 DataSource |
| `studio/` (extended) | Semantic transcript search, Learning Mode derivation |
| `ui/studio/` (extended) | Vault screen, capability matrix screen, Learning screen |

The pure models in `os4/`, `security/vault/VaultCrypto.kt` and `studio/` carry no Android
types and are unit-tested on the JVM. Android adapters (Keystore, MediaCodec, Media3) are
thin and injectable.

### 3.2 Capability discovery

`os4/MediaCapabilityReport.kt` is a platform-neutral snapshot of what the device can
actually do: supported containers, video/audio codecs, HDR, PiP, background audio, maximum
playback speed and ABIs. `AndroidMediaCapabilityProbe` fills it from `MediaCodecList`,
`MediaExtractor`, `PackageManager` and `Build.SUPPORTED_ABIS`. The UI renders this report
instead of asserting capability from a hard-coded list.

### 3.3 Playback engine policy

`os4/PlaybackEnginePolicy.kt` is the single source of truth for:

- speed range (0.25×–4.0×) and clamping,
- frame-step duration derived from the reported frame rate,
- decoder preference (hardware first, software fallback),
- precise-seek tolerance,
- resize/aspect mode validation.

`MainActivity` reads the policy instead of the previous 0.25×–2.0× clamp.

### 3.4 Experience modes

`os4/OsExperienceMode.kt` defines `SIMPLE`, `ADVANCED`, `PROFESSIONAL`. It is persisted in
`OsAppearance` (same `os_appearance` SharedPreferences file, additive key). The mode gates
navigation destinations and the visibility of advanced settings sections. It never removes
a capability the user explicitly enabled; it only reduces clutter.

### 3.5 Private Media Vault

Container format (`VaultCrypto`):

```
magic  "OSVLT4\0" (8 bytes)
version u16 = 1
chunkSize u32 (plaintext bytes per chunk, default 1 MiB)
plaintextLength u64
baseNonce 12 bytes (random)
headerTag 16 bytes (AES-GCM tag over the header, AAD = "OSVLT4-header")
--- chunks ---
per chunk: AES-GCM ciphertext = chunk plaintext + 16-byte tag
  nonce = baseNonce XOR big-endian chunk index (96-bit, no reuse)
  AAD   = header digest (SHA-256 of the 8+2+4+8+12 header bytes) || chunkIndex u64 || finalChunk u8
```

- Key: AES-256 from **Android Keystore** (`AndroidKeyStore`, `AES/GCM/NoPadding`,
  `setRandomizedEncryptionRequired(true)`), generated on first vault use.
- The header is authenticated before any chunk is trusted; a truncated or reordered file
  fails authentication instead of returning attacker-chosen plaintext.
- Random access: any chunk can be decrypted independently, which is what makes Media3
  seeking work without writing plaintext to disk.
- The `VaultMediaDataSource` decrypts on demand inside the MediaSessionService; plaintext
  exists only in memory buffers.

Threat model and residual risks: `docs/OS4.0-PRIVATE-VAULT-SECURITY.md`.

### 3.6 Data and migration strategy

- No new database. Vault metadata lives in `filesDir/vault/index.json`; vault blobs in
  `filesDir/vault/<id>.osv`.
- Existing `os_appearance` prefs gain one optional key with a safe default; older values
  remain valid.
- Backup (`allowBackup=false`) is unchanged. Vault blobs are excluded from the existing
  Studio backup export by design (keys live in Keystore and are not portable).

## 4. Phased roadmap

| Phase | Scope | Status in this milestone |
|---|---|---|
| P0 | Recon, PRD, architecture, capability matrix, decision ledger | **Delivered** |
| P1 | Experience modes, feature catalog, media capability probe, playback engine policy | **Delivered** |
| P2 | Private Media Vault (crypto, Keystore, repository, DataSource, UI) | **Delivered** (device playback flagged for QA) |
| P3 | Semantic transcript search (TF-IDF), Learning Mode notes/flashcards | **Delivered** |
| P4 | Capability matrix + vault + learning surfaces inside Studio | **Delivered** |
| P5 | Real embedding-based semantic search, diarization, translation engine | Planned / unavailable (blockers documented) |
| P6 | TV/DLNA cast, second-device control, cloud sync | Planned (no backend/protocol library) |
| P7 | Plugin API, external subtitle-engine install | Planned |
| P8 | Completion slice: app lock (keyguard), Smart Timeline, catalog/docs truth sync | **Delivered** (lock prompt is device-QA) |

## 5. Acceptance criteria (measurable)

- `./gradlew test testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest` succeeds.
- New pure models have JVM tests; vault crypto has tamper/truncation/reorder tests.
- Version identity is `4.0.0` / code `7` on this branch only.
- Debug APK built from the final commit with recorded SHA-256 and package/signature facts.
- Instrumentation tests compile; device-only tests are marked **unrun** (no emulator/KVM).

## 6. Out of scope for this milestone (honest)

- No emulator/device is available, so vault playback, PiP and gesture behaviour need
  physical-device QA.
- No embedding model is bundled, so "semantic" search is TF-IDF lexical ranking and is
  labelled as such.
- Whisper.cpp remains experimental/unavailable; translation has no engine in this build.
- DLNA/Cast, cloud sync and a plugin runtime have no protocol library or backend here and
  remain planned.
