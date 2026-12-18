# OS 4.1 Part 2 — runtime, media, AI, sync and plugin audit

Date: 2026-12-17
Branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
Part 1 head: `d8b98074a844217ad3d00aa182f7299cec4b84cf`
PR: #11 (draft, open, unmerged)
Baseline: `docs/OS4.1-PART2-SUBTITLE-TOOLS-AUDIT-2026-12-17.md` and
`docs/OS4.1-AUDIT-REMEDIATION-2026-12-17.md`

This ledger covers Part 2 only: runtime behavior, MediaStore/library scanning, player
overlays, ML Kit/ONNX/vision engines, local sync, plugins and CI instrumentation. Part 1
data-integrity work is not repeated or reverted.

## Confirmed findings and fixes

| ID | Severity | File / line | Reproduction and root cause | Fix | Regression test / evidence |
|---|---|---|---|---|---|
| P2-23 | High | `MainActivity.kt:1806-1811`, `library/MediaStoreVideoScanner.kt:16-19,61-67` | A second device scan cancels the first job, but the scanner's cursor loop kept reading up to 20,000 rows because it never observed the coroutine job. A large library could therefore keep an obsolete scan alive and delay the new one. | `scan()` accepts a `shouldContinue` predicate and checks it before every cursor row. `scanDeviceMedia()` captures its `Job` and passes `{ job.isActive }`; cancellation now closes the cursor promptly through `use`. | `MediaStoreScanLimitTest` covers the hard limit; cancellation path is compile-verified and **device/MediaStore QA pending**. |
| P2-24 | Medium | `MainActivity.kt:1865-1871` | A generic scan failure (including the explicit 20,000-item limit) left `deviceScanCompleted` at its previous `true` value. The old list was intentionally preserved, but the UI state could still be read as a completed refresh. | A failed scan now sets `deviceScanCompleted = false` before publishing the error. The previous index is still preserved; no partial result is persisted. | Compile + existing `MediaStoreScanLimitTest`; **device QA pending**. |
| P2-25 | High | `studio/vision/OnDeviceVisionQa.kt:42-78`, `studio/vision/FrameSampler.kt:30-53` | `runCatching` around both ML Kit `await()` calls swallowed `CancellationException`, so cancelling vision Q&A continued processing frames. Bitmaps for frames not yet reached were never recycled; a cancelled or failed session could leak large native bitmaps. | Cancellation is rethrown explicitly. Frame processing checks `ensureActive()`. All sampled frames are recycled in `finally`, including frames skipped after cancellation. `FrameSampler.sample()` also stops before the next extraction and recycles already-extracted frames if it throws. | `VisionQueryPolicyTest`; cancellation/bitmap behaviour is Android-runtime/dtrace **device QA pending**. |
| P2-26 | High | `studio/vision/OnDeviceVisionQa.kt:82-135`, `ui/studio/AdvancedEnginesScreen.kt:192-239`, `studio/vision/VisionQueryPolicy.kt:1-19` | A Persian question automatically triggered a separate Persian→English ML Kit model download. There was no opt-in and no Wi-Fi condition in this path. | `answer()` defaults `allowPersianQueryTranslation=false`; `VisionQueryPolicy.shouldTranslate()` requires both explicit opt-in and Persian script. The UI exposes a default-off checkbox with network disclosure. Downloads require Wi-Fi by default; the question text is not uploaded. | `VisionQueryPolicyTest` (no opt-in never translates; Wi-Fi policy); UI is compile-verified. |
| P2-27 | High | `studio/embedding/OnnxEmbeddingEngine.kt:52-70,110-145`, `studio/embedding/VectorMath.kt:35-45`, `studio/embedding/EmbeddingIndex.kt:66-80,148-156` | NaN, infinite and zero-norm vectors were normalized into meaningless query/index values; rank 4+ outputs were blindly treated as sequence output; a failure after session creation could leave the ONNX session and options open; a batch-shaped `[N, seq, hidden]` output could be pooled as if `N=1`. | Added finite/non-zero vector validation for index entries, queries and model output. Rank 1/2 is normalized, rank 3 must be single-batch and sequence-shaped, other ranks are rejected. Session/options are closed on every partial-init failure. | `VectorMathTest`, `EmbeddingIndexTest` (new rejection cases); ONNX session/device inference remains **device QA pending**. |
| P2-28 | High | `plugin/PluginManifest.kt:106-112` | `rulesJson.optJSONObject(index) ?: continue` silently skipped a malformed rule. A plugin could declare a transform capability while one or more rules were ignored, changing what the user believed was installed. | A non-object rule now rejects the whole manifest with a clear error. | `PluginManifestTest` (malformed rule entry). |
| P2-29 | High | `plugin/PluginRegistry.kt:103-137,151-171` | Invalid/untrusted stored records were silently skipped during `loadStrict()`. A later install/remove then persisted the filtered list and erased the evidence. Registry size was also unbounded. | Invalid signature or untrusted key now raises `IOException` and preserves the file; `loadError()` exposes the reason in the plugin UI. Registry size is bounded to 4 MiB and 500 records. | `PluginRegistryTest` (tampered record preserved and reported); manifest/signature tests. |
| P2-30 | High | `plugin/PluginBundle.kt:1-27`, `ui/studio/AdvancedEnginesScreen.kt:580-603` | OpenDocument content was read with unbounded `readText()` on the main thread, then signature/registry work also ran on the main thread. A large provider document could block or exhaust the UI process. | `PluginBundleReader` reads UTF-8 through an 8 KiB buffer with a 128 KiB hard limit. The whole import, parse, signature verification and registry write run in `Dispatchers.IO`; state is published on the Compose scope. | `PluginBundleReaderTest` (exact limit and over-limit). |
| P2-31 | Critical | `sync/LocalSyncTransport.kt:150-190`, `sync/SyncProtocol.kt:108-114` | The host wrote an ACK after `runCatching { onCommand(command) }`, regardless of whether playback rejected or threw. A remote client could believe a failed command succeeded. State updates had the same pattern. | ACK is written only after the callback returns normally. Execution, parse and state failures now produce a bounded `ERROR` frame instead of an ACK. | `LocalSyncTransportTest` (success ACK and failed-command ERROR over real localhost sockets). |
| P2-32 | Medium | `sync/LocalSyncTransport.kt:124-127,219`, `sync/SyncProtocol.kt:65-90` | The accept worker could wait the full 30 s read timeout for a peer that never completes a handshake. Duplicate field names and malformed UTF-8 were accepted/replaced rather than rejected. | Handshake reads use a 10 s timeout; normal session reads keep 30 s. Decode rejects duplicate keys and malformed UTF-8. | `SyncProtocolTest` (duplicate field and malformed UTF-8); handshake timeout is code-verified, **socket/TCP QA pending** on hostile peers. |
| P2-33 | Medium | `ui/PlayerScreen.kt:297-305,1103-1109`, `feature/player/PlayerControlsVisibility.kt` | Media3's native controller is already disabled and the Compose overlay is authoritative, but top/overlay actions did not reset the 4 s auto-hide nonce. A user could tap favorite/fullscreen/PiP and have controls disappear immediately afterwards. A duplicate `heightIn` import was also present. | Top actions and fullscreen resize/orientation/lock now call `markInteraction()` / `onInteraction()`; duplicate import removed. The single `showOverlay` policy remains authoritative. | `PlayerControlsVisibilityTest`; touch/accessibility **device QA pending**. |
| P2-34 | Medium | `.github/workflows/android-ci.yml`, `.github/workflows/android-instrumentation.yml` | Android CI only runs `:app:assembleDebugAndroidTest`, which compiles instrumentation tests but does not execute them. No local emulator or `/dev/kvm` exists in this environment. | Added a manual `Android instrumentation (manual)` workflow using an API 34 emulator and `:app:connectedDebugAndroidTest`. It is opt-in because emulator boot/KVM support is runner-dependent and it is not a release artifact build. | Workflow is compile/lint-verified only. An attempted hosted run `50195434513` failed before tests: `Software CPU emulation (-accel off) is not supported. A hardware CPU accelerator is required`; execution is **BLOCKED/NOT VERIFIED** in this environment. |

## Verified non-findings and limitations

- **20,000-item MediaStore cap is explicit, not silent.** `MediaStoreScanLimit.ensureCanAppend` throws before item 20,001. `scanDeviceMedia` never persists the partial list on an exception; it keeps the previous snapshot and now marks the scan incomplete. This is a documented scalability limit, not a truncation success path.
- **MediaStore volume identity is preserved.** API 29+ uses `VOLUME_NAME`/`RELATIVE_PATH`; API 26–28 derives both from `DATA`; null-volume SAF entries keep their provider URI prefix. Existing `MediaStoreLegacyPathTest`, `MediaLibraryIdentityTest` and `FolderBrowseModelTest` remain green.
- **Player native controller is not a second authority.** `VideoSurface` sets `useController=false` in both factory and update; the Compose `showOverlay` policy controls both portrait and fullscreen. There is no native controller visibility to race.
- **ML Kit translator adapters are resource-safe on the inspected paths.** They use `suspendCancellableCoroutine`, propagate task failure/cancel, and close the translator in `finally`; model downloads use `requireWifi` unless explicitly allowed. No confirmed leak was reproduced. Device ML Kit inference remains **device QA pending**.
- **ONNX model/vocab are not bundled and semantic search remains unavailable** in the capability catalog. The vector engine is real and unit-tested, but it is not wired to live search and no install path is claimed.
- **Translation remains ML Kit on-device; Vosk remains ASR only; Whisper.cpp remains unavailable.** No capability claim was upgraded.
- **Transcoding/HDR, SAF provider failures, Vault/Keystore, app-lock, PiP, notification resume, LAN sync hostile-peer behaviour, diarization and vision accuracy are device-only QA.**

## Verification

Commands run from `/workspace/project/os` with JDK 17 and the Android SDK:

```bash
./gradlew --no-daemon test
./gradlew --no-daemon :app:testDebugUnitTest --rerun-tasks
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:compileDebugAndroidTestKotlin
```

- `test` — **BUILD SUCCESSFUL, exit 0**; debug and release each **944 tests, 0 failures, 0 errors, 0 skipped** (143 XML files per variant).
- `testDebugUnitTest --rerun-tasks` — **BUILD SUCCESSFUL, exit 0**; 944 tests.
- `lintDebug` — **BUILD SUCCESSFUL, exit 0**, **0 errors**, 86 warnings / 13 hints (baseline; no new errors).
- `compileDebugAndroidTestKotlin` — **BUILD SUCCESSFUL, exit 0**.
- Instrumentation execution — **BLOCKED/NOT VERIFIED**: no local emulator, no `/dev/kvm`. The manual hosted workflow run `50195434513` reached the emulator step but failed with `Software CPU emulation (-accel off) is not supported`; no test was executed. CI continues to compile `androidTest` only.
- No APK/release artifact, signing key, release publication, merge, or `main` change was produced in Part 2.

Verification date: 2026-12-17. No physical-device verification is claimed.
