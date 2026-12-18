# OS 4.1 — Part 2: subtitle workflow and in-player tools audit

Date: 2026-12-17
Branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
Part 1 base HEAD: `2848a666863962487bbf92154e73e31793e1b5df`
Part 1 ledger: `docs/OS4.1-AUDIT-REMEDIATION-2026-12-17.md` (unchanged)

This document covers Part 2 only: the subtitle/translation/track workflow, the advanced-engine
boundaries, and the in-player tools surface. Part 1 findings are not repeated or reverted.

## Findings fixed

| ID | Severity | Area | Root cause | Fix | Regression test |
|----|----------|------|------------|-----|-----------------|
| P2-01 | High | Generated subtitle attach | `attachGeneratedSubtitle` captured the player URI before the file-resolution IO and used it to decide the attach. A media switch during that IO could restart the old video or show the new subtitle on the wrong item. | Re-read the live player identity immediately before `startPlayback` and gate on `SubtitleAttachTargetPolicy.isActiveTarget`. The durable attachment still stays with the media it was generated for. | `SubtitleAttachTargetPolicyTest` |
| P2-02 | High | Imported subtitle attach | `importSubtitle` checked the media before the save IO but not after, so a switch during the write could restart the previous video. | Same live re-check; when the media changed, keep the stored attachment and report it instead of restarting playback. | `SubtitleAttachTargetPolicyTest` |
| P2-03 | Medium | Transcription progress truthfulness | The service is a single process-wide job. `AutoSubtitlePanel` showed its progress under whatever video was open, so a job for video A looked like a job for video B and the generate button said "transcribing" for B. | `TranscriptionPresentationPolicy` separates "running" from "running for this video". The panel now shows progress only for the matching media and states clearly that another video is busy. | `TranscriptionPresentationPolicyTest` |
| P2-04 | Medium | Remote vision response bound | `HttpRemoteVisionProvider` read the whole response with unbounded `readBytes()` and accepted arbitrarily long answer text. A misbehaving endpoint could exhaust the heap. | `BoundedHttpBody` caps the body at 1 MiB and fails loudly; the answer text is capped at 8,000 characters. | `BoundedHttpBodyTest` |
| P2-05 | Low | Attachment isolation | No test proved that a generated subtitle for media A cannot appear for media B, or that a failed save for B leaves A intact. | Added a cross-media isolation + rollback test. Behaviour was already correct; the test guards it. | `SubtitleAttachmentStoreTest` |
| P2-06 | Low | In-player tools inventory | The Studio hub still read as a second playback-tools menu, and no test guarded the action-to-home mapping. | Hub is labelled as management; `OsCapabilityInventory` records every visible action and its home. | `OsCapabilityInventoryTest` |

## Subtitle workflow audit

Verified (no change needed):

- Import validates extension/MIME, rejects mismatches, bounds input to 10 MiB / `MAX_SOURCE_CHARACTERS`,
  and decodes UTF-8/UTF-16 strictly.
- `SubtitleTranslationEngine` preserves cue count and timing, rejects blank/partial output, and
  propagates cancellation. A cancellation test was added.
- `SubtitleAttachmentStore` writes through a staging file, commits the index last, rolls back on any
  failure, keeps a bounded revision history, and refuses vault media.
- Generated subtitles are only attached after the service wrote a durable SRT; a missing attachment
  path is reported as an error, never as success.
- Vault media is excluded from transcription, subtitle storage and attach.

Known limitation: the transcription service is single-slot. Starting a second video while one job
runs is refused (the UI says so); it does not queue. This is intentional and honest, not a silent drop.

## In-player tools mapping

Playback-time actions live behind the single floating chevron and never require leaving the player:

- speed, tracks (audio/embedded subtitles), subtitles (source model, target language, generate,
  translate, import, appearance, timing offset), audio studio, sleep timer, technical details,
  chapters/smart timeline, queue navigation.

Management-only actions stay in the Studio hub, now labelled «مدیریت»:

- model center, library subtitle studio, processing queue, transcript search, chapter editor,
  metadata, collections, storage, analytics, backup, health, private vault, learning mode,
  subtitle quality/glossary, media export, advanced engines, capability matrix, Cast info.

`OsCapabilityInventory` is the single list. The test fails if a Studio page has no home, if a
management capability has no destination, or if a playback tool is duplicated into the hub.

The Studio hub is not removed. Removing it would leave model downloads, the vault, backup, storage
and plugin management without a destination, which the requirement forbids. It is therefore kept as
the management surface, not as a tools menu.

## Engine boundaries checked

- Vosk/ASR: real provider, resources closed in `finally`, checkpoints throttled (30 s / min words).
- Translation: ML Kit, model download only after the user taps generate; cue timing enforced.
- Diarization, embeddings, transcoding, plugin runtime, sync: unchanged in Part 2; existing tests
  still pass. No capability claim was upgraded.
- Vision: on-device labels/OCR plus opt-in remote VLM; remote path now bounded (P2-04).
- Whisper.cpp remains unavailable in-app; nothing in this change claims otherwise.

## Verification

- `./gradlew --no-daemon testDebugUnitTest`: **874 tests, 0 failures, 0 errors, 0 skipped**
  (Part 1 baseline was 849; +25 new tests).
- `./gradlew --no-daemon :app:lintDebug`: **BUILD SUCCESSFUL, 0 errors**, 86 warnings, 13 hints.
  None of the warnings or hints are in the new or changed files.
- `./gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest`: **BUILD SUCCESSFUL**.
  Debug APK `app/build/outputs/apk/debug/app-debug.apk`, versionCode 9 / versionName 4.1.0,
  SHA-256 `a3f991cddaf6f0eda0ac3b7322c62dfe2db3d15b4f32da8461faeaaedf500bbf`, debug-signed.
- `./gradlew --no-daemon test :app:assembleRelease`: **BUILD SUCCESSFUL**; 1,783 test results
  across all modules and variants (debug + release), 0 failures, 0 errors. Release APK is unsigned:
  `app/build/outputs/apk/release/app-release-unsigned.apk`, SHA-256
  `d85f36f96729b078c1a20cb0d7f737a9381dcfb50543f57d3cbec62140975864`.
- Combined re-run of `testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
  :app:assembleDebugAndroidTest`: `BUILD SUCCESSFUL in 14s`, `EXIT=0`.

No emulator or physical device is available in this environment. Vault playback, app lock, HDR,
transcoding, LAN sync, diarization, vision Q&A and gesture behaviour remain device-QA pending.
The in-player chevron/sheet interaction and the generated-subtitle progress states are verified by
compilation, unit tests and lint only, not by touch interaction on a device.

## 2026-12-17 runtime follow-up

The engine statement above was the Part 2 subtitle-tool boundary at the time. A later Part 2 runtime
pass fixed cooperative MediaStore cancellation, vision cancellation/bitmap cleanup and Persian-query
download consent, ONNX vector/rank validation, strict plugin rule/registry handling, bounded plugin
bundle import, sync ACK truthfulness, and player interaction timing. See
`docs/OS4.1-PART2-RUNTIME-AUDIT-2026-12-17.md` for the before/after ledger, tests and residual risks.
