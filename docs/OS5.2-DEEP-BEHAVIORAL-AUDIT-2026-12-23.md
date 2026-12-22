# OS 5.2 — Deep Behavioral Audit (2026-12-23)

Branch: `audit/os-5.2-deep-qa-fixes-20261223`
Base: `feature/os-5.2-translation-and-experience-20261223` @ `cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c`
Scope: translation/subtitle pipeline, Persian/English quality safeguards, subtitle journeys,
playback regressions, UI truthfulness, data integrity. This is an audit and fix pass, **not** a
bug-free claim and **not** device validation.

## Method

1. Read the real code paths first: `services/SubtitleTranslationEngine.kt`,
   `services/SubtitleTranslationPipeline.kt`, `services/TranslationQualityGuard.kt`,
   `services/MlKitTranslationProvider.kt`, `services/OsSubtitleTranslationPanel.kt`,
   `services/TranslationCache.kt`, `services/ContextualTranslation.kt`,
   `subtitles/SubtitleAttachmentStore.kt`, `subtitles/SubtitleSourceReader.kt`,
   `subtitles/SubtitleDocument.kt`, `subtitles/SubtitleTiming.kt`,
   `subtitles/SubtitleMerger.kt`, `subtitles/SubtitleQualityFixer.kt`,
   `subtitles/DialogueSearch.kt`, `engine/playback/PlaybackAccessGate.kt`,
   `feature/player/SleepTimer*.kt`, `feature/player/PlayerControlsVisibility.kt`.
2. Established a green baseline before changes: `:app:testDebugUnitTest` = 1323 tests, 0 failures.
3. Wrote throwaway probe tests against the real classes to confirm or deny each suspected defect.
   Only confirmed defects were kept; probes were deleted and replaced by permanent regression
   tests in `TranslationEngineAuditRegressionTest`, `TranslationQualityGuardAuditRegressionTest`,
   `TranslationPipelineAuditRegressionTest` and `TranslationResultGuardTest`.
4. Fixed in small cohesive changes and re-ran targeted tests, then the full suite on both
   variants, lint, androidTest compilation and both APK assemblies.

## Confirmed findings

| ID | Severity | Symptom | Root cause | Fix | Regression test |
|----|----------|---------|------------|-----|-----------------|
| TR-1 | High | A subtitle file with one cue longer than the per-batch character budget (default 8,000) failed entirely with «یکی از دیالوگ‌ها به‌تنهایی از ظرفیت ترجمه بیشتر است.» | `SubtitleTranslationEngine` required every single cue to fit `maxCharactersPerBatch` inside the batching loop. | A single cue may exceed the batch budget; only a hard ceiling (`MAX_SINGLE_CUE_CHARACTERS = 20_000`, above the parser's 16 KiB per-cue limit) is refused. Providers chunk long text internally. | `a single cue over the batch character budget is translated instead of aborting`, `an absurdly long cue is still refused` |
| TR-2 | Medium | A long but valid Persian translation (>320 chars) was a **blocking** quality failure, so the one-tap flow replaced it with the source line and the manual pipeline could reject the file. | Overlong check lived in `TranslationQualityGuard.cueIssues` (blocking) instead of the readability advisory. | Moved the overlong check to `advisoryIssues`. Correctness checks (empty, replacement char, wrong script, duplicate) stay blocking. | `an overlong but valid translation is advisory not blocking` |
| TR-3 | Medium | A legitimate Latin proper noun ("New York") was rejected as «خروجی ترجمه به فارسی نیست» for a Persian target, discarding a valid translation. | `isPersianTargetSatisfied` accepted only single tokens, acronym phrases, or sources without letters. | Accept a title-case Latin phrase of ≤ `MAX_PROPER_NOUN_WORDS` (6) words when the source is not Persian. A title-case English sentence translated from a Persian source is still rejected. | `a title case proper noun phrase is not rejected for a persian target`, `a title case english sentence from a persian source is still rejected` |
| TR-4 | High | The manual translation pipeline accepted a provider's echoed/English output for a Persian target as a complete translation; only provider-set `untranslated` flags were trusted. | `SubtitleTranslationPipeline.translate` never ran `TranslationQualityGuard`; it only counted `untranslated`. | Validate every cue with `failingCueIndices`; replace failing cues with the source line and mark them untranslated; count them and refuse only when **all** cues fail. | `the pipeline refuses a fully echoed source for a persian target`, `the pipeline keeps a partially echoed file and counts the rejected cue` |
| TR-5 | High | A Persian echo of a Persian source passed as an English translation (the guard enforced script only for a Persian target). | `TranslationQualityGuard.cueIssues` had no English-target script check. | Add the symmetric English gate: any Latin letter passes, letterless text passes, letters-without-Latin fails unless the source had no letters. | `a persian echo is rejected for an english target`, `a valid english translation passes an english target`, `the pipeline refuses a persian echo for an english target` |
| SUB-1 | Medium | Bilingual WebVTT export dropped the source `STYLE`/`REGION`/`NOTE` header blocks. | `OsSubtitleTranslationPanel` called `WebVttWriter.write(cues, emptyList())`; the outcome did not expose header blocks. | `SubtitleTranslationOutcome.headerBlocks` added and passed to the writer. | `the pipeline exposes webvtt header blocks for bilingual export` |
| UI-1 | Medium | After a manual translation finished, changing the source/target language or the bilingual line order left the old pending result saveable under the new labels (stale bytes, misleading control). | Only `bilingual`, engine and server-URL changes reset the pending result; no request signature was checked. | Reset the pending result on source/target/order change and gate the save block with `TranslationRequestSignature` + `TranslationResultGuard`. | `the result guard rejects a changed language order or engine` |

### Notes on UI-1

The Compose state wiring (resets and `takeIf` gate) is compiled and lint-checked but **not**
device-verified. The pure decision logic is unit-tested. A device/emulator is still required to
confirm the rendered behavior.

## Areas audited with no confirmed defect

These were inspected and probed; expected behavior held. Listed so the audit is not read as
"only six things were looked at".

- **ML Kit lifecycle / threading**: `MlKitTranslationProvider` runs `Translator.translate` on
  `Dispatchers.IO`, closes the translator in `finally`, reports readiness truthfully, and the
  panel closes the provider (`Closeable`) after each job. Model download is consent-gated.
- **Language pairs**: `TranslationLanguages` reduces regional tags to base codes and rejects
  unsupported pairs instead of silently using a wrong model. `fa`/`en` present.
- **Caching**: `TranslationCache` keys on source/target/provider/model/glossary revision/text and
  exposes bounded accounting; a cached value is never reused across a different key.
- **Cancellation**: `CancellationException` propagates (no catch), so a cancelled job does not
  write a partial attachment.
- **Context batching**: `BoundedSentenceBatcher`/`ContextualCueGroupPlanner` never cross a
  sentence boundary or the character cap; a split is refused when there are fewer words than cues.
- **Subtitle import/parse**: `SubtitleSourceReader` enforces a 10 MB byte limit, BOM-aware
  UTF-8/UTF-16 with strict decoding, and a 4M-character limit; `SubtitleDocument` bounds cues to
  16 KiB text and 4 KiB lines; malformed input throws a clear error.
- **Timing/offset**: `SubtitleAttachmentStore.applyTimingOffset` rebases on an immutable origin,
  is idempotent for an absolute offset, and never stores a shifted base as a new origin.
- **Merge/quality/fixer**: `SubtitleMerger` keeps cue order and caps at 50,000 cues;
  `SubtitleQuality`/`SubtitleQualityFixer` only dedupe and repair overlaps.
- **Dialogue search**: `DialogueSearch` folds Arabic/Persian letter and digit forms before match.
- **Playback gate / sleep timer / controls**: `PlaybackAccessPolicy` allows only read-only and
  `COMMAND_STOP`; `SleepTimerOption`/scheduler arm a wall-clock deadline; controls visibility is
  suppressed while paused/locked/under a sheet/accessibility on.
- **URL normalization**: `normalizeBaseUrl` keeps a path prefix and requires `http(s)`; the panel
  sends the trimmed URL. No defect found.

## Behavioral test matrix (journeys and edge cases)

| Journey | Cases exercised | Where |
|---------|-----------------|-------|
| One-tap ASR → translate → attach | long cue, overlong output, echoed output, proper noun, partial failure | `TranslationEngineAuditRegressionTest`, `TranslationQualityGuardAuditRegressionTest`, `SubtitleTranslationPipelineTest`, `TranslationQualityGuardTest` |
| Manual file translation | fully echoed, partially echoed, VTT header blocks, stale form state | `TranslationPipelineAuditRegressionTest`, `TranslationResultGuardTest`, `SubtitleTranslationPipelineTest` |
| Subtitle import | SRT/VTT/ASS/SSA/TTML, BOM/UTF-16, CRLF, empty, oversized, malformed | `SubtitleImportValidatorTest`, `SubtitleDocumentTest`, `SubtitleSourceReaderTest` |
| Offset / sync | absolute offset, re-apply, lost origin, out-of-range | `SubtitleAttachmentStoreTest`, `SubtitleTimingTest`, `SubtitleOffsetApplyPolicyTest` |
| Merge / fix | bilingual order, offset, dedupe, overlap | `SubtitleMergerTest`, `SubtitleQualityFixerTest` |
| Bilingual export | SRT and VTT, both line orders, header preservation | `BilingualSubtitleComposerTest`, `TranslationPipelineAuditRegressionTest` |
| Translation evaluation | 23 reviewed samples across 9 categories, both directions | `TranslationBenchmarkTest`, `translation-eval/fa-en-corpus.tsv` |

The evaluation corpus grew from 18 to 23 samples (numbers, mixed script, punctuation, long
caption, ambiguity). This is a harness sanity check, **not** a quality proof; see
`docs/OS5.2-TRANSLATION-ENGINE-DECISION-2026-12-23.md`.

## Verification (this environment)

Environment: `JAVA_HOME=/tmp/jdk17`, `ANDROID_HOME=/tmp/android-sdk` (build-tools 35.0.0),
`GRADLE_USER_HOME=/tmp/gradle-home`, `./gradlew --no-daemon`.

| Command | Result |
|---------|--------|
| `:app:testDebugUnitTest` (baseline, before changes) | 1323 tests, 0 failures |
| `:app:testDebugUnitTest` (after changes) | **1335 tests, 0 failures, 0 errors, 0 skipped** (189 classes) |
| `:app:testReleaseUnitTest` | **1335 tests, 0 failures, 0 errors, 0 skipped** |
| `:app:lintDebug` | **0 errors**, 94 warnings, 14 hints |
| `:app:compileDebugAndroidTestKotlin` | success |
| `:app:assembleDebug` | success |
| `:app:assembleRelease` | success (unsigned) |

Artifacts:

| Artifact | Size | SHA-256 |
|----------|------|---------|
| `app/build/outputs/apk/debug/app-debug.apk` | 179,533,745 bytes | `edf334b3dab1b1709d253f205068a23c4873c08e3410d5a008de16fe1e133ee0` |
| `app/build/outputs/apk/release/app-release-unsigned.apk` | 170,492,579 bytes | `d0536f276de19d14cfa9c77177af3bfcd7181854345fa0ce93018afc23fe0c2e` |

Package `com.path.player`, `versionCode 9`, `versionName 4.1.0`, `minSdk 26`, native ABIs
`arm64-v8a`/`armeabi-v7a`. No signing configuration was changed; the release APK is unsigned.

One pre-existing warning is visible during the build and is unrelated to this audit:
`ui/studio/AdvancedEnginesScreen.kt:757 'supportedHdrTypes' is deprecated`.

## Environment limitations

- **No emulator and no physical device.** `/dev/kvm` is absent. Nothing here is device- or
  emulator-verified. ML Kit's actual translation runtime, audio focus, PiP, MediaSession gating,
  TalkBack traversal and RTL rendering are **not** exercised by these JVM tests.
- The 1332 JVM tests exercise pure logic and the provider-agnostic engine with fake providers;
  they do not measure ML Kit translation quality.
- No physical-device QA was performed; the vault, app lock, PiP, sleep-timer alarm, LAN sync,
  diarization and vision paths remain device-untested (unchanged from prior OS 4.x/5.x status).

## Residual risks

1. ML Kit quality for Persian is unmeasured here; the guard catches wrong-script/echo output but
   cannot judge meaning.
2. A pathological single word longer than ~4,000 characters is still split by the provider and
   rejoined with a space (no cue-level abort anymore, but spacing may differ).
3. Glossary matching is exact-term based; inflected forms are not matched (documented behavior,
   not a regression).
4. A cancelled offset job racing with a concurrent attach can leave the newest file; no data loss
   of the origin, but the race is not covered by a device test.
5. Corrupt attachment index records are quarantined as a group; one bad record can hide valid
   siblings until re-import.
6. UI-1's rendered behavior is unverified on a device.

## What this audit does not claim

- It does not claim the app is bug-free.
- It does not claim neural or context-aware translation beyond what ML Kit provides.
- It does not claim translation quality from the 23-sample harness.
- It does not claim any device or emulator validation.
