# OS 4.1 — Advanced Engines & Ecosystem (2026-12-16)

Branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
Base: `openhands/os-4.0-final-completion-20261216`
Version: `4.1.0` (`app-version-code = 9`)

This pass replaces deferred/placeholder OS 4.0 capabilities with real runtimes where the
environment permits, and marks the rest truthfully. Nothing here is a mock, a dictionary
substitution, or a UI-only control.

## Status summary

| # | Capability | Status | Real runtime | Tests |
|---|---|---|---|---|
| 1 | Whisper.cpp ASR | **BLOCKED** | no trusted native/JNI binding; opt-in NDK workflow builds static libs only; Vosk ASR remains IMPLEMENTED | `whisper-ndk.yml` (build) |
| 2 | Neural translation (fa) | **COMPLETE** | ML Kit Translate, on-device after model download | `TranslationLanguagesTest` |
| 3 | Vector semantic search | **UNAVAILABLE in-app** | ONNX Runtime + WordPiece + persistent vector index (engine real and tested) but no bundled model, no in-app install path, and not wired to live search; live search is labelled BM25 | `EmbeddingIndexTest`, `HybridTranscriptSearchTest`, `VectorMathTest`, `WordPieceTokenizerTest` |
| 4 | Speaker diarization | **PARTIAL** | MFCC → speaker embedding → agglomerative clustering | `MfccExtractorTest`, `SpeakerClustererTest`, `DiarizationEvaluatorTest`, `DiarizationPipelineTest` |
| 5 | Visual video Q&A | **PARTIAL** | Frame extraction + ML Kit labels/OCR + grounded citations | `VisionGroundingTest` |
| 6 | Real transcoding | **PARTIAL** | Media3 Transformer decode→effect→encode→mux | `TranscodePlanTest` |
| 7 | HDR tone mapping | **PARTIAL** | `HdrToneMappingPolicy` → Transformer `hdrMode` | `HdrToneMappingTest` |
| 8 | LAN sync / remote | **PARTIAL** | Pairing + AES-256-GCM + bounded commands + LWW merge + NSD | `SyncCryptoTest`, `SyncProtocolTest` |
| 9 | Plugin system | **PARTIAL** | Manifest + ECDSA trust + registry + bounded sandbox | `PluginManifestTest`, `PluginSignatureTest`, `PluginRegistryTest`, `PluginSandboxTest` |

## Exact blockers and honest limits

- **Whisper.cpp (BLOCKED).** No trusted prebuilt `whisper.cpp`/`ggml` library is in the repo, so
  shipping unverified binaries would be unsafe and offline ASR ships through Vosk. A reproducible
  opt-in workflow (`.github/workflows/whisper-ndk.yml`) fetches pinned `whisper.cpp` `v1.9.6`
  (SHA-256 `7ab15dc88022d2425ad94dcffd8abbf1b6d7018089b4e48d6b40780738e0b445`), builds static
  libraries for `arm64-v8a` and `armeabi-v7a` with NDK `27.2.12479018` + CMake `3.22.1`, and uploads
  them as artifacts. The libraries are **not** wired into the APK: there is no JNI binding yet and no
  device validation, so the app truthfully reports Whisper.cpp as unavailable.
- **Embeddings (UNAVAILABLE in-app).** The inference pipeline is real (ONNX Runtime Mobile, WordPiece,
  attention-masked mean pooling, cosine index) and unit-tested, but the ONNX encoder and `vocab.txt`
  are not bundled, there is no in-app install path for them, and the vector engine is not wired into
  live search. Live search therefore runs the lexical BM25 path and labels it as such; vector mode is
  reported unavailable rather than pretending.
- **Diarization (PARTIAL).** The path is genuinely acoustic (MFCC + clustering), but it is not a
  DNN speaker-embedding model (e.g. ECAPA-TDNN). Short or low-confidence windows are labelled
  «نامشخص». Accuracy depends on audio quality; evaluation tests use synthetic fixtures.
- **Vision Q&A (PARTIAL).** Answers come from real extracted frames analysed with ML Kit image
  labelling and Latin-script OCR. There is no generative VLM and no Persian OCR, so answers are
  descriptive/extractive and only cite inspected frames. A remote opt-in provider interface exists
  but no backend is configured, so it is not advertised as usable.
- **Transcoding (PARTIAL).** Media3 Transformer re-encodes with the device's MediaCodec encoder.
  Output container is MP4; codec availability is probed and unsupported combinations fail with a
  clear Persian error. Device QA on real hardware is pending.
- **HDR (PARTIAL).** The decision path is real and drives Media3 `hdrMode`; whether tone mapping
  actually runs depends on the device/GPU/API level. Device HDR QA is pending.
- **Sync/remote (PARTIAL).** Pairing, encryption, framing, state merge and command application to
  the live player are implemented and unit-tested. Two physical devices were not available, so
  end-to-end LAN QA is pending. There is no cloud backend; sync is LAN-only.
- **Plugins (PARTIAL).** Manifests, ECDSA signatures, trust store, lifecycle and a bounded
  declarative transform sandbox are real. Arbitrary third-party DEX is intentionally **not**
  executed in-process, because no defensible Android sandbox was available.

## Security notes

- Sync uses a shared pairing secret → HKDF-SHA256 → AES-256-GCM. Each frame carries a monotonic
  counter; a replayed or reordered frame is rejected. Commands are an allowlist with range checks.
- Plugin install requires an ECDSA P-256 signature over the exact manifest bytes and a key present
  in the user's trust store. Re-installing an id with a different key is rejected. The registry
  re-verifies every stored manifest on load and loads as empty if corrupt.
- Plugin execution is limited to literal find/replace rules with fixed input/output size limits;
  there is no IO, network, reflection, or timing access.
- No feature uploads media or transcripts. Translation models download only with explicit consent.
- The private vault and app lock from OS 4.0 are unchanged.

## Verification performed

- `:app:testDebugUnitTest` — full suite passes (JVM).
- `:app:lintDebug`, `:app:assembleDebug`, `:app:assembleRelease`,
  `:app:assembleDebugAndroidTest` — see delivery report below.
- No physical device or emulator (`/dev/kvm` absent). Device-dependent behavior is compiled and
  unit-tested but not device-QA'd; this is stated per feature.

## UI

All new surfaces are Persian, RTL and use the AURORA design system. Entry point:
Studio → «موتورهای پیشرفتهٔ OS 4.1» (`ui/studio/AdvancedEnginesScreen.kt`). Sections:
diarization, visual Q&A, transcoding, sync/remote, plugins, HDR status, embedding status.
