# OS 5.2 — Translation quality and experience

Date: 2026-12-23
Repository: `ammarpe123-ai/os`
Package: `com.path.player`
Starting branch: `integration/os-5.1-full-behavior-audit-20261223`
Starting commit: `c5c5cd3a31ae76796c806b8647aa1014eb568fdd`
Feature branch: `feature/os-5.2-translation-and-experience-20261223`

This is an implementation increment, not a rewrite. `main`, the shared OS 4.1 source branch,
the OS 5.1 integration branch, PR #11, tags, signing and release settings were not changed.

## 1. What was actually wrong

The previous path already called ML Kit and stored a glossary, so the glossary was not assumed to
be the root cause. The audit found these concrete problems:

| ID | Evidence | Root cause | Fix |
| --- | --- | --- | --- |
| T-1 | Every cue constructed a new `MlKitTranslationProvider` in the one-tap service and the manual panel; each provider could create a new ML Kit client. | No translator/client reuse across a job. | One provider per transcription service, closed in `onDestroy`; manual job closes its provider in `finally`. A translator map is keyed by source→target and dropped on failure. |
| T-2 | ML Kit has no multi-cue context API. Earlier code could imply context it did not have. | Capability was not represented. | `TranslationCapabilities` now states `contextWindowCues = 1`, `offlineAfterDownload = true`, `requiresNetworkAlways = false`, and the UI renders that sentence. |
| T-3 | A glossary entry could affect every language pair, and deleting one entry could delete another pair's entry. | Entries had no pair identity. | `TranslationTerm` carries optional source/target tags; `forPair` filters; `remove` requires the exact pair; old unscoped entries remain valid. |
| T-4 | Two entries for the same word and pair silently overwrote each other. | Last-write-wins map. | `TranslationGlossary.of` keeps the first spelling and returns `GlossaryConflict`; the editor shows the conflict instead of silently renaming a character. |
| T-5 | A short untranslated English phrase such as “Hello world” passed the Persian gate because it had fewer than 12 Latin letters. | Length-only heuristic. | Multi-word Latin output is accepted only when every word is an acronym/product label (`NASA TV`), or the source has no letters. A short ordinary sentence is blocking. |
| T-6 | Manual translation created a provider but never closed it. | Missing lifecycle ownership. | `Closeable` provider is closed in `finally`, including on failure/cancellation. |
| T-7 | Cue cache keys did not include provider/model/glossary revision. | Text-only cache. | `TranslationCacheKey` includes source, target, provider id, model version, glossary version, exact text and context fingerprint. Cache is in-memory and bounded. |
| T-8 | A failed context split could put half a sentence on the wrong cue. | Proportional character split. | `ContextualCueGroupPlanner` joins only short fragments; `ContextualCueAssembler` refuses a split unless every part is non-blank, unique and passes the target-language check. On failure the engine translates cue by cue. |
| T-9 | Persisted repeat mode was read without validation; a corrupted value could be sent to Media3. | No value clamp. | `PlayerQueuePolicy.repeatMode` falls back to `REPEAT_MODE_OFF`; shuffle is exposed only for a queue larger than one. |
| T-10 | Dialogue search removed only ASCII spaces and missed Arabic yeh/kaf and Persian/Arabic digits. | Narrow folding. | `DialogueSearch.fold` normalizes Arabic letter forms, removes ZWNJ/bidi marks/diacritics, and maps Persian/Arabic digits to ASCII. |

## 2. Translation engine and provider abstraction

- `SubtitleTranslationProvider` now exposes `id`, `displayName`, `modelVersion` and
  `TranslationCapabilities`. Existing providers keep working through defaults.
- `MlKitTranslationProvider` is the only active engine. It caches translators per language pair,
  downloads a pair only after user consent, and translates locally after the download.
- `OsTranslationProvider` is the explicit personal-server path. Its capability says text leaves
  the device and HTTPS is required (HTTP only for localhost).
- `TranslationEngineCatalog` records candidates with evidence. It is Android-free and unit-tested.
- The engine keeps cue count, ids, timestamps and order. It rejects a provider that changes them.
- `TranslationCache` is process-local and bounded (2,000 entries / 500,000 characters). Subtitle
  text is not written to disk or synced by this cache.

### Candidate model evidence

Fetched 2026-12-22 from the model host. Sizes are the published `pytorch_model.bin` content
lengths, not an APK estimate.

| Candidate | Persian↔English | License | Published fp32 checkpoint | Status |
| --- | --- | --- | --- | --- |
| NLLB-200 distilled 600M | Yes: `pes_Arab` and `eng_Latn` in the model card language list | `cc-by-nc-4.0` | 2,460,457,927 bytes | Not integrated. Non-commercial license and ~2.46 GB fp32 checkpoint. |
| M2M100 418M | Yes: `fa` and `en` in the model card language list | `mit` | 1,935,796,948 bytes | Not integrated. Permissive license, but ~1.94 GB fp32 checkpoint and no ONNX/tokenizer/install path. |
| OPUS-MT en→fa | Unverified | Unverified | Unverified | Model card returned HTTP 401 in this environment; no claim is made. |

Sources:

- https://huggingface.co/facebook/nllb-200-distilled-600M
- https://huggingface.co/facebook/m2m100_418M
- https://huggingface.co/Helsinki-NLP/opus-mt-en-fa

ONNX Runtime Android is already a dependency for the embedding engine, but a translation model
needs an encoder-decoder graph, tokenizer assets and an install/download path. None exist in the
repository, so `subtitles.translation.local.neural` is reported **UNAVAILABLE** with that blocker.
No fake neural provider was added.

## 3. Contextual translation and quality guards

- Live ML Kit output is cue-by-cue because that is what ML Kit supports. The engine still has a
  tested context path for a future provider with `contextWindowCues > 1`.
- A context group is bounded to three cues / 600 characters. It is never formed across terminal
  punctuation, a dialogue dash, a speaker label or a likely new sentence.
- A joined translation is split back only when the split passes timing, non-blank, duplicate and
  Persian-script checks. Otherwise the engine falls back to individual cues; it never guesses.
- `TranslationQualityGuard` separates blocking correctness issues from advisory readability
  warnings. One bad cue keeps the source line plus a warning; it does not discard the file.
- Persian formatting converts punctuation only when the token or its neighbor is Persian, so a
  Latin brand name keeps its own punctuation. Names and numbers are not rewritten.

## 4. Subtitle experience

- Bilingual output is a single text track with two lines per cue. Order is configurable
  (`ترجمه اول` / `متن اصلی اول`); timing, cue count, identifiers and settings are preserved.
  A translation equal to the source is not duplicated.
- Media3's caption renderer does not expose per-line font sizing. This increment does **not**
  claim configurable per-line sizing; it only claims the two-line order control.
- Manual SRT/VTT translation shows provider capabilities, consent for the one-time ML Kit model
  download, progress, cancellation (coroutine cancellation), untranslated-cue count and bilingual
  export.
- The glossary editor is the explicit correction path. New entries are scoped to the current
  language pair; conflicts are shown. There is no automatic “learn from every edited cue” step,
  so no silent learning is claimed.

## 5. Playback and UX

- Repeat mode (off/all/one) and shuffle are persisted and applied to the real player. Shuffle is
  shown only for a real queue. Corrupted persisted values fall back to off.
- “پرش به دیالوگ” searches only the active video's stored transcript and seeks to the selected
  cue. It never invents cues. Arabic/Persian letter and digit forms are folded for matching.
- Existing resume, speed, track selection, PiP, sleep timer and decoder recovery paths were
  reviewed, not redesigned. No new audio claims (EQ, loudness, gapless) were added.

## 6. Benchmark and evaluation

- Corpus: `app/src/test/resources/translation-eval/fa-en-corpus.tsv`, 18 engineering samples
  covering ambiguity, idiom, colloquial speech, names, numbers, multi-cue, punctuation, mixed
  script and long captions, in both directions.
- Harness: `TranslationBenchmark` computes chrF, token F1, exact match, number preservation,
  script compliance and glossary compliance. It is provider-agnostic and offline.
- The reference-vs-reference test scores 1.0, and degraded hypotheses lose the expected
  constraints. These are harness checks, **not** a measurement of ML Kit quality.
- No ML Kit quality score is reported here: ML Kit model download/inference needs a device or
  emulator, and none is available in this environment. Automatic metrics are supporting evidence
  only; no human review was performed, so no human-level quality claim is made.

## 7. Verification

Environment: JDK 17, Android SDK build-tools 35, Gradle 8.13.

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:testReleaseUnitTest
./gradlew --no-daemon :app:lintDebug :app:compileDebugAndroidTestKotlin \
  :app:assembleDebug :app:assembleRelease
```

Results on this branch:

- Debug JVM tests: 1,323 tests, 0 failures, 0 errors, 0 skipped (185 XML suites).
- Release JVM tests: 1,323 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug`: BUILD SUCCESSFUL; 108 lint findings, all Warning/Hint, 0 Error.
- `:app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL (compile-only; not run).
- `:app:assembleDebug`: BUILD SUCCESSFUL.
- `:app:assembleRelease`: BUILD SUCCESSFUL, unsigned release APK.
- No emulator or physical device was available (`/dev/kvm` absent). Instrumentation tests were
  not executed. ML Kit download/inference, playback, RTL rendering and TalkBack remain
  device-QA pending.

APK metadata:

| Artifact | Package | Version | Size | SHA-256 |
| --- | --- | --- | --- | --- |
| `app-debug.apk` | `com.path.player` | 9 / 4.1.0 | 180,043,620 bytes | `86d792b8b31900f5d7a9a15bf5c22cb2b9b89f9985e0891b777dcbbfc55c86f1` |
| `app-release-unsigned.apk` | `com.path.player` | 9 / 4.1.0 | 170,492,579 bytes | `1b7fa01446206fdad855ac3791e9616cce7afcc0791fff8a38ef12e4bf3c20df` |

The debug APK is debug-signed; the release APK is unsigned because no signing key exists in the
repository. No production signing or publishing was performed. The APK remains large because it
packages Vosk, ONNX Runtime and ML Kit native libraries; no model was bundled.

## 8. Feature status (truthful)

| Capability | Status | Evidence / limitation |
| --- | --- | --- |
| On-device ML Kit translation | PARTIAL | Real and offline after download, but quality is not device-benchmarked and context is one cue. |
| Pair-scoped glossary | IMPLEMENTED | Deterministic verification/repair with boundary matching, conflict reporting and old-data compatibility. |
| Bilingual two-line output | IMPLEMENTED | Order control, timing preserved; no per-line font sizing. |
| Local neural translation (NLLB/M2M100) | UNAVAILABLE | Evidence recorded; no ONNX graph/tokenizer/install path. NLLB is non-commercial; M2M100 is ~1.94 GB fp32. |
| OPUS-MT | UNVERIFIED | Model card unavailable (HTTP 401); no claim. |
| Dialogue search / jump | IMPLEMENTED | Searches stored cues only; Arabic/Persian folding; seeks to cue start. |
| Queue repeat / shuffle | IMPLEMENTED | Persisted, validated, applied to the real player. |
| Global search index | NOT DONE | No real index/query path was added; dialogue search is per-video only. |
| Automatic glossary learning from edits | NOT DONE | Manual editor only; no silent learning. |
| Loudness/EQ/gapless claims | NOT DONE | Not technically validated in this phase; no UI was added. |

## 9. Residual risks and device QA

- ML Kit model download and translation quality were not exercised on a device. The quality guard
  is heuristic and may reject a legitimate Latin-only proper name or accept a subtly wrong
  Persian sentence. Human review is required before any quality claim.
- The two-line bilingual track depends on the caption renderer's line layout; long cues may be
  clipped. Device rendering QA is pending.
- Contextual batching is exercised by unit tests with a fake provider, not by ML Kit.
- The manual panel's progress callback writes Compose state from the IO worker; this is
  thread-safe in Compose but was not device-profiled.
- Repeat/shuffle and dialogue search were compiled and unit-tested; playback interaction was not
  device-tested.
- The feature branch is isolated. No merge, tag, release, signing change or production publish
  was performed.
