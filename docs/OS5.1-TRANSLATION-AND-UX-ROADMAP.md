# OS 5.1 — Translation engine and UX roadmap

Date: 2026-12-23
Scope: Persian↔English subtitle translation, subtitle/video/audio/UI improvements requested for
OS 5.1. This is an engineering audit, not a claim of translation quality.

## 1. What exists today (verified in code)

- `studio/AiProviders.kt` defines the speech provider and a legacy translation contract; the live
  path uses `services/OnlineFeatureContracts.kt` → `services.SubtitleTranslationProvider`.
- `services/MlKitTranslationProvider.kt` is **real on-device neural machine translation** via ML Kit.
  The first use of a language pair downloads that pair's model; after that the pair runs offline.
  It is not dictionary substitution. `TranslationLanguages.kt` lists 59 ML Kit languages including
  Persian.
- `services/OsTranslationProvider.kt` is an optional HTTPS backend provider. Credentials are not
  in the APK. Plain HTTP is only accepted for localhost/emulator hosts.
- `services/SubtitleTranslationEngine.kt` batches cues (20 cues / 8000 characters by default),
  enforces unchanged cue count and timestamps, rejects blank output, and reports progress.
- `services/MlKitTranslationProvider.kt` additionally groups up to a small context window of cues,
  joins them for one model call, and splits the result back with `TranslatedCueAligner`; if a group
  cannot be aligned, it retries cue by cue.
- `services/TranslationChunker.kt` splits over-long lines on sentence/word boundaries.
- `services/TranslationQualityGuard.kt` has blocking checks (empty, source echoed, number/name loss,
  etc.) and advisory checks (CPS/layout). A rejected cue is marked `untranslated` and the caller
  keeps the source line plus a warning.
- `subtitles/PersianTextNormalizer.kt` and `forms`/`PersianSubtitleFormatter` handle Persian spacing,
  punctuation and style (formal/colloquial) without rewriting words.
- Evaluation: `app/src/test/.../SubtitleEvaluationHarnessTest.kt` with synthetic fixtures in
  `app/src/test/resources/subtitle-eval/`; no human evaluation corpus and no claim of high accuracy.
- UI: `ui/studio/AutoSubtitlePanel.kt` (one-tap ASR + optional translation, source override, target
  chips, consent dialog, real phases, pause/cancel) and `services/OsSubtitleTranslationPanel.kt`
  (file translation, on-device or personal server).
- Whisper.cpp remains unavailable. No Whisper model is routed to or claimed.

### What was added in OS 5.1

- `subtitles/TranslationGlossary.kt`: local terminology memory for names/places/fixed phrases.
  Deterministic behaviour:
  1. translation already contains the agreed term → accepted;
  2. model left the source name untranslated → replaced with the agreed term;
  3. model paraphrased/dropped a required term → cue rejected (`untranslated`), source line kept and
     the existing warning shown. It never invents a translation.
- `subtitles/TranslationGlossaryStore.kt`: local JSON store, 200-entry cap, malformed data → empty.
- `ui/studio/TranslationGlossaryEditor.kt`: add/delete terms; embedded in the auto-subtitle panel
  (target language selected) and the manual translation panel.
- `SubtitleTranslationEngine` / `SubtitleTranslationPipeline` accept the glossary; the one-tap ASR
  service and the manual file path load the same local store.
- Regression tests: `TranslationGlossaryTest`, `TranslationGlossaryStoreTest`,
  `SubtitleTranslationEngineTest` (repair and reject cases).

### Honest limitation

ML Kit exposes no per-app glossary. The glossary therefore **verifies and repairs**, it does not
force the model to choose a term. A required term that the model paraphrases yields a source-line
fallback and a warning. This is deliberately safer than silently showing a renamed character.

## 2. Candidate base models — evidence checked

Checked from the Hugging Face model API on 2026-12-23 (metadata only; no model was downloaded or
run):

| Candidate | Licence (API) | Repository weight file (API) | Feasibility |
| --- | --- | --- | --- |
| `facebook/nllb-200-distilled-600M` | `cc-by-nc-4.0` | `pytorch_model.bin` ≈ 2460.5 MB | Non-commercial licence and ~2.5 GB fp32; needs conversion/quantization + tokenizer + runtime. Not shipped. |
| `facebook/m2m100_418M` | `mit` | `pytorch_model.bin` ≈ 1935.8 MB | Permissive licence but ~1.9 GB fp32; same conversion/runtime burden. Not shipped. |
| `Helsinki-NLP/opus-mt-*` | not verified | not verified | The model API returned HTTP 401 in this environment, so licence, size and Persian quality were **not** verified. Must be checked before any adoption. |
| ML Kit pair model | Google ML Kit terms | downloaded per pair at first use | Already integrated, real NMT, offline after download. Current baseline. |

`app` already contains ONNX Runtime Mobile for the embedding engine
(`studio/embedding/OnnxEmbeddingEngine.kt`), but there is **no translation model, tokenizer package,
install path, or validated inference graph**. Reusing the runtime does not make a translation model
exist.

Acceptance gate before any portable model ships:

1. licence compatible with distribution and commercial use;
2. quantized artifact size and RAM measured on a low-end API 26 device;
3. SentencePiece/tokenizer packaged and versioned;
4. Persian↔English quality measured on the existing eval corpus plus a human-reviewed sample;
5. deterministic cue count/timing and cancellation behaviour equal to the current engine;
6. honest UI status if the model is absent.

## 3. Target architecture (provider-neutral)

```
UI (AutoSubtitlePanel / OsSubtitleTranslationPanel)
        │
        ▼
SubtitleTranslationPipeline  ── parse/format, glossary, reporting
        │
        ▼
SubtitleTranslationEngine    ── batching, timing/count invariants, glossary enforcement
        │
        ▼
SubtitleTranslationProvider  ── capability descriptor + translate(request)
        ├── MlKitTranslationProvider (offline after one-time download)
        ├── OsTranslationProvider (opt-in personal HTTPS backend)
        └── future OnnxOpusMtProvider (only after the acceptance gate)
```

Provider-neutral requirements already met: the UI depends on the contract, not on ML Kit; the engine
does not know which provider is used; provider failure keeps cue identity.

Next interface additions (designed, not implemented):

- `TranslationCapabilities(sourceTags, targetTags, offline, contextWindow, glossarySupport)` so the UI
  can disable unsupported pairs truthfully.
- `TranslationRequest.context: List<SubtitleCue>` for neighbours, with bounded size, instead of
  provider-specific grouping.
- `TranslationCacheKey` (media hash + source/target + provider/model version + glossary revision) for
  a bounded local cache.

## 4. The 40 requested ideas — classification and priority

Status legend: **موجود** (already real), **جزئی** (partial/needs improvement), **بساز** (build next),
**ناممکن فعلی** (not feasible now without a model/product decision).

### A. Subtitles

| # | Idea | Status | Priority | Note |
| --- | --- | --- | --- | --- |
| A1 | Context-aware translation with previous/next dialogue | جزئی | P1 | Provider joins a small cue group; no long-range context or discourse model. |
| A2 | Idioms/non-literal phrases | جزئی | P2 | MT handles common cases; glossary can pin known idioms; no idiom classifier. |
| A3 | Terminology memory for names/places | موجود | — | Implemented in OS 5.1 with local editor and deterministic enforcement. |
| A4 | Preserve tone (humour/anger/fear/intimacy) | ناممکن فعلی | P3 | ML Kit is style-neutral; needs an LLM/seq2seq model with style prompting and evaluation. |
| A5 | Repair sentences split across cues | جزئی | P1 | Cue grouping + aligner; true sentence merge needs cross-cue re-segmentation care. |
| A6 | Quality control for omission/addition/unnatural text | موجود | — | `TranslationQualityGuard` blocking/advisory; source fallback with warning. |
| A7 | Live edit translation and save correction | بساز | P2 | Editor for glossary exists; inline cue editing of a generated file is not implemented. |
| A8 | Subtitle timing and delay management | موجود | — | Offset store, absolute rebasing, origin copy, ±250 ms controls. |
| A9 | Bilingual display with size/layout | جزئی | P2 | Merge tool preserves simultaneous bilingual rows; the player renders one text track. True dual render needs a custom renderer. |
| A10 | Multiple subtitle management (select/reorder/merge/detect language) | موجود | — | Attachment store/history, merge with offset, format detection; no per-track language tag UI beyond detection. |

### B. Video playback

| # | Idea | Status | Priority | Note |
| --- | --- | --- | --- | --- |
| B1 | Precise customizable brightness/volume/seek gestures | موجود | — | Gesture modes, control scale, real `PlayerView` behavior; device QA pending. |
| B2 | Search by time/subtitle/indexed dialogue | جزئی | P1 | Smart Timeline chapters + transcript search exist; player-side jump-to-dialogue needs wiring. |
| B3 | Resume position, subtitle, speed, audio track | موجود | — | Position in history, speed persisted, attachments and track preferences per media. |
| B4 | Reliable audio/subtitle track management | موجود | — | Track panel and per-media preference keys; device QA pending. |
| B5 | Speed with pitch preservation | موجود | — | Media3 playback parameters; platform audio processor preserves pitch. |
| B6 | Stable PiP and lifecycle | جزئی | P1 | PiP eligibility fixed; vault excluded; device QA pending. |
| B7 | Smart aspect ratio without stretching | موجود | — | Resize/PiP aspect policies and video-size callback; device QA pending. |
| B8 | Queue and series management | جزئی | P1 | Queue + auto-advance + stop-at-end; no shuffle/repeat UI. |
| B9 | Study/dialogue mode with precise rewind | موجود | — | Learning Mode, transcript, subtitle quick controls; device QA pending. |
| B10 | Error recovery with real fallbacks | موجود | — | Classifier, retry-at-position, no fake codec fallback. |

### C. Audio playback

| # | Idea | Status | Priority | Note |
| --- | --- | --- | --- | --- |
| C1 | Multi-band EQ and saved profiles | موجود | — | Real `Equalizer` + presets, per-media persistence; OS 5.1 stopped pre-session normalization from erasing saved levels. |
| C2 | Speech clarity without claiming source separation | جزئی | — | VOICE EQ preset only; documented as EQ, not separation. |
| C3 | Audio track/language selection | موجود | — | Track panel and persistence. |
| C4 | Loudness normalization with clipping protection | جزئی | P1 | `LoudnessEnhancer` gain only, no measured normalization/clip guard; cap exists. |
| C5 | Gapless playback where supported | جزئی | P2 | Media3/decoder dependent; no explicit gapless configuration or test. |
| C6 | Sleep timer by time/end of track/end of queue | موجود | — | Duration options + end-of-video boundary; service-side alarm. |
| C7 | Flexible queue, reorder, repeat, shuffle | جزئی | P1 | Queue/reorder exists; shuffle/repeat absent. |
| C8 | Real audio file specifications | جزئی | P2 | Metadata surfaces exist but no dedicated audio inspector. |
| C9 | Headphone/Bluetooth output and audio focus | موجود | — | Media3 session/audio focus; no custom routing claims. |
| C10 | Focused listening mode with easy controls | جزئی | P2 | Sleep timer/track/quick controls; no dedicated audio-only screen. |

### D. User interface

| # | Idea | Status | Priority | Note |
| --- | --- | --- | --- | --- |
| D1 | Unified design across pages | موجود | — | AURORA 2.0 components/tokens. |
| D2 | Personal dashboard (continue/recent/shelves) | موجود | — | Effortless Home from real data only. |
| D3 | Theme/color/text size/layout personalization | موجود | — | `OsAppearance` + system bars + persisted model. |
| D4 | Global search across media/folders/playlists/subtitles | جزئی | P1 | Library search + transcript search are separate; no single global result surface. |
| D5 | Simple predictable navigation | موجود | — | Shell, rail/breakpoint, deep links, overflow tools. |
| D6 | Phone and Android TV/remote parity | جزئی | P1 | Manifest leanback/banner/launcher; TV D-pad QA pending. |
| D7 | Short clear interaction feedback | موجود | — | Notices/snackbars/state messages; no claim of exhaustive coverage. |
| D8 | Accessibility: contrast/text/touch/TalkBack | جزئی | P1 | Contrast tests, touch-target floor, labels; no TalkBack device audit. |
| D9 | Light/low-power mode for weak devices | بساز | P2 | Reduce effects/animations/scanning; needs a real capability/performance policy. |
| D10 | Empty/loading/error and permission recovery | موجود | — | Empty states, permission gates, recovery actions; device QA pending. |

## 5. What was implemented vs designed

| Item | Designed | Implemented | Tested (JVM) | Device |
| --- | --- | --- | --- | --- |
| Terminology memory + editor | yes | yes | yes | no |
| Glossary enforcement in both translation paths | yes | yes | yes (engine) | no |
| Provider-neutral architecture | already present; extensions documented | partial (capabilities/context/cache not added) | existing tests | no |
| Portable neural model | evaluated metadata only | no | n/a | no |
| Context/tone layer | documented | only existing cue grouping | existing aligner tests | no |
| Bilingual dual rendering | documented | no | n/a | no |
| Shuffle/repeat | documented | no | n/a | no |
| Global search surface | documented | no | n/a | no |
| Low-power mode | documented | no | n/a | no |

## 6. Evaluation and next steps

Already usable:

- synthetic Persian/English eval fixtures and `SubtitleEvaluationHarnessTest`;
- glossary unit/store/engine tests;
- quality guard tests;
- cue-timing invariant tests.

Not done:

- no human evaluation of ML Kit output in this environment;
- no device measurement of model download size, latency or memory;
- no comparison against a baseline corpus with reported BLEU/COMET/chrF (and such a score would not
  replace human review);
- no device test of glossary fallback behaviour.

Recommended order:

1. Device QA of the current one-tap pipeline (download, offline translation, cancellation, glossary).
2. Add a real global search surface and player jump-to-dialogue (P1, low risk).
3. Add shuffle/repeat and audio loudness/clipping guard (P1, testable pure policy first).
4. Build a model-evaluation harness around a quantized OPUS-MT/M2M100 candidate **without shipping**;
   publish licence/size/quality evidence before enabling.
5. Only then consider a provider capability descriptor, bounded translation cache and a true
   context window.
