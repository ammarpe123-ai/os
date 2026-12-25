# OS 6.0 validation plan and test inventory (2026-12-25)

Status: **plan + first executed batch**. Not a QA sign-off. OS 6.0 remains incomplete until the
device gates in §6 are run.

Scope of this document: how the OS 6.0 test inventory is counted, which cases exist, which of them
were actually executed, and what is still missing. The authoritative machine-readable list is
`docs/validation/os6-test-inventory-2026-12-25.csv` (1,706 rows, one row per distinct test method).

## 1. ID scheme and status vocabulary

Every test method carries a stable id `VAL-nnnn` in the CSV. Ids are assigned by domain, then test
class, then case name, so an id survives edits elsewhere in the file.

| Field | Meaning |
| --- | --- |
| `domain` | Functional area derived from the test package (see §3). |
| `layer` | `jvm-unit` (local JVM, no device) or `instrumented` (needs a device/emulator). |
| `module` | Gradle module that owns the test. |
| `test_class` | Fully qualified test class. |
| `case` | Test method name exactly as it appears in the report. |
| `status` | `PASSED`, `FAILED`, `BLOCKED_NO_DEVICE`, `NOT_EXECUTED`. |
| `variants_executed` | `debug+release` when both unit-test variants ran. |
| `source_file` | Repository path of the test source. |

Definitions used in every report of this campaign:

- **authored** — the test exists in the repository and compiles.
- **executable** — it can run in the current environment (JVM tests: yes; instrumented: no device).
- **executed** — Gradle actually ran it and produced an XML result.
- **passed / failed** — taken from that XML result, never from expectation.
- **blocked** — authored but cannot run here (no device/emulator).
- **not implemented** — described in the staged plan below but not yet written.

## 2. Totals for this campaign

| Measure | Count |
| --- | --- |
| Distinct authored cases in the inventory | 1,706 |
| Distinct test classes | 242 |
| JVM cases executed (debug variant) | 1,663 |
| JVM cases executed (release variant) | 1,663 |
| JVM cases passed (both variants) | 1,663 |
| JVM cases failed at final state | 0 |
| Instrumented cases authored | 43 |
| Instrumented cases blocked (no device/emulator) | 43 |
| Distinct execution runs | 3,326 (1,663 × 2 variants) |

The 1,000-case target is met by executed JVM cases (1,663), not by padding: every row in the CSV is
a real `@Test` method that Gradle ran and reported on.

Important qualification: at the branch HEAD these 1,663 JVM cases are **not executable**. Two
production-source compile errors block the `:app` module (see the validation report, findings F-1 and
F-2). The executed numbers above come from a throwaway diagnostic clone in `/tmp` that carries a
two-line compile fix and the repository's test fixes; the repository itself was not modified in
production code. Read the report before quoting these numbers.

## 3. Coverage by domain

| Domain | Cases |
| --- | --- |
| Player/playback | 224 |
| Playback/subtitles | 214 |
| Library/scanning | 185 |
| Studio/media tools | 177 |
| Subtitle intelligence: ASR | 145 |
| Services: translation/export | 129 |
| App: other (activity-adjacent pure models) | 79 |
| Design system/a11y | 67 |
| UI: AURORA models | 66 |
| UI: intelligence/index | 56 |
| Security/privacy: vault | 44 |
| Instrumented (device) | 43 |
| LAN sync | 37 |
| Plugins | 34 |
| OS4 capability/gating | 32 |
| Embedding search | 26 |
| Core: media identity | 25 |
| Security/privacy: app lock | 23 |
| Core: common | 20 |
| Vision Q&A | 20 |
| Playback engine | 19 |
| UI: components | 14 |
| Core: IO | 11 |
| Platform: execution | 6 |
| Onboarding | 5 |
| Core: playback contract | 3 |
| Core: media model | 2 |

## 4. Test design categories

The inventory is organised by the kind of failure each case is meant to catch. Counts are
approximate because one test can exercise two ideas; the CSV is the source of truth.

| Category | Where it lives | Representative coverage |
| --- | --- | --- |
| Unit behaviour | every `jvm-unit` class | policies, models, codecs, parsers |
| Property / boundary | `*PolicyTest`, `*ModelTest`, `SeriesModelTest`, `SubtitleQualityTest` | caps, off-by-one, empty input, digit folding |
| Integration (in-process) | `StudioStoreTest`, `Backup*Test`, `SyncProtocolTest`, `VaultRepositoryTest` | real JSON, real files under `TemporaryFolder`, real crypto |
| Lifecycle | `PlaybackServiceLifecyclePolicyTest`, `AppLockSessionState` tests, `IncomingMediaPolicyTest` | task removal, rotation vs process death, launch intent reuse |
| Persistence / recovery | `LibraryMigrationTest`, `BackupCodecReportingTest`, `SubtitleAttachmentStoreTest`, `TranslationCache` tests | legacy payloads, quarantine, revision history |
| Security / privacy | `security/vault/*`, `security/lock/*`, `SyncCryptoTest`, `PluginSignatureTest` | AES-GCM chunk auth, Keystore wrapping, anti-replay, vault exclusion |
| UI / navigation / accessibility | `ui/aurora2/*`, `ui/os6/*`, `designsystem/*` | empty vs loading vs error states, Persian labels, 48 dp floor |
| Playback / subtitle / library | `feature/player/*`, `subtitles/*`, `library/*` | resume policy, sleep timer, cue timing, series detection |
| Concurrency | `PlaybackAccessGateTest`, `BoundedOsTaskDispatcherTest`, `TranscriptionStatePolicyTest` | gate publication, single-slot jobs, bounded queues |
| Error handling | `OsErrorTest`, `VaultExportIntegrityTest`, `TranslationQualityGuardTest` | typed outcomes, no partial plaintext, no silent fallback |
| Performance / resource | `MediaIntelligenceIndexBenchmarkTest` | index build/query timing (correctness only, no assertion) |

## 5. What this inventory does **not** cover

Honest list of the largest holes. None of these can be closed on this machine (no `/dev/kvm`, no
device, no `adb` device attached):

1. Anything that needs a real `MediaCodec`, `MediaMuxer`, `MediaExtractor` or `Transformer` run
   (transcoding, HDR tone mapping, trim export, HDR display output).
2. Compose rendering, layout, insets, RTL mirroring and contrast on a real screen.
3. Vault playback through Media3 (`osvault://` `DataSource`), app-lock keyguard prompt, PiP.
4. ML Kit translation/language-id, Vosk ASR, ONNX embeddings, ML Kit vision — all device-only.
5. LAN sync discovery and pairing over a real network.
6. TV D-pad focus traversal; rotation and process death.
7. Frame times, memory and battery; the performance protocol has never been run.
8. Notification/MediaSession behaviour and background playback.

## 6. Staged plan to close the remaining coverage

**Stage 2 — instrumentation on a device (blocks: nothing new to author, needs hardware).**
Run the 43 authored instrumented cases (`VAL-*` rows with layer `instrumented`), starting with
`VaultRepository` chunk corruption, `AppLock` matrix, `BackupRecovery` and
`OsPlaybackSessionGateInstrumentedTest`. Command:
`./gradlew :app:connectedDebugAndroidTest`.

**Stage 3 — real media smoke on a device.** Install the debug APK, open a local video, exercise
play/pause/seek, subtitle attach, speed, sleep timer, PiP, vault import + vault playback, app lock
timeout, background playback, task swipe. Record logcat per scenario.

**Stage 4 — performance per `docs/OS6.0-PERFORMANCE-PROTOCOL.md`.** No numbers exist yet; do not
quote any.

**Stage 5 — gap-filling JVM tests (authorable now, low risk).** Candidates that still have no direct
test: `feature/player/TrackSelectionModels` (track fingerprint/preference keys), `studio/StorageAnalysis`,
`library/MediaLibraryIndex`, `services/OnlineFeatureContracts` capability reporting, and
`studio/ModelDownload` transition table edges. These are queued, not written, because the compile
blocker must be fixed first for them to be verifiable at HEAD.

## 7. Cases added in this campaign

| Class | Cases | Why |
| --- | --- | --- |
| `feature/player/HdrToneMappingPolicyTest` | 17 (new) | The HDR decision had **no** test although `HdrToneMapping.kt` claims "every branch is JVM-tested". Covers the API 31 floor, display passthrough precedence, OpenGL fallback, lossy labelling, Persian reasons and argument validation. |
| `services/ContextualCueGroupPlannerTest` | +16 (25 total) | Grouping/assembly is the guard against mis-attributing a translated sentence to the wrong cue. Added the comma nuance, fragment-limit boundary, speaker-label window, character budget, argument validation, index completeness and four assembler refusals. |
| `library/LibrarySearchNormalizerTest` | +10 (15 total) | Persian/Arabic folding is what makes search work at all. Added exact tatweel/ZWNJ/diacritic removal, NFKC ligature folding, idempotence, four-spelling collapse and the pinned limitation that Persian digits are not folded. |

No production code was changed for these tests; each assertion encodes documented product intent
from `AGENTS.md` and the source comments.
