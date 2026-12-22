# OS 5.2 — Translation Engine Decision (2026-12-23)

Question: can a genuinely better **local neural** Persian↔English translator be integrated
safely on `minSdk 26` with realistic APK size, memory, latency, license, download and offline
constraints?

Decision: **no change now.** Keep the on-device ML Kit translator that OS 5.2 already ships.
Do not bundle or silently download a large neural model. Record a concrete, gated architecture
for a future opt-in pack instead.

This document separates **verified facts** from **unverified estimates**. Estimates are labelled.

## Verified facts

| Item | Fact | Source |
|------|------|--------|
| ML Kit translation | On-device, 50+ languages, works without an internet connection; language packs are downloaded and managed dynamically. | https://developers.google.com/ml-kit/language/translation |
| ML Kit privacy | Translations run on the device and do not require sending text to a remote server. | https://developers.google.com/ml-kit/language/translation |
| ML Kit positioning | Google describes it as suitable for "casual translations". | https://developers.google.com/ml-kit/language/translation |
| ML Kit Persian | `fa` is in the supported language list; `he`, `cy`, `ht` are supported; `kk` is not listed. | https://developers.google.com/ml-kit/language/translation/translation-language-support |
| NLLB-200 distilled 600M license | `cc-by-nc-4.0` (non-commercial). | https://huggingface.co/facebook/nllb-200-distilled-600M |
| NLLB-200 distilled 600M weights | `pytorch_model.bin` = 2,460,457,927 bytes (~2.46 GB, fp32). | https://huggingface.co/facebook/nllb-200-distilled-600M |
| NLLB-200 languages | Supports `eng_Latn` and `pes_Arab` (Persian). | https://huggingface.co/facebook/nllb-200-distilled-600M |
| M2M100 418M license | `mit`. | https://huggingface.co/facebook/m2m100_418M |
| M2M100 418M weights | `pytorch_model.bin` = 1,935,796,948 bytes (~1.94 GB, fp32). | https://huggingface.co/facebook/m2m100_418M |
| M2M100 languages | Supports `en` and `fa`. | https://huggingface.co/facebook/m2m100_418M |
| App runtime | ONNX Runtime Android `1.32.0` is already a dependency; `minSdk 26`; ABIs `arm64-v8a`, `armeabi-v7a`. | `gradle/libs.versions.toml`, `app/build/outputs/apk/debug` badging |
| Current ML Kit version | `mlkit-translate 17.0.3`. | `gradle/libs.versions.toml` |

## Why NLLB-200 is rejected

- **License blocker.** `cc-by-nc-4.0` forbids commercial use. A distributed video player cannot
  ship it or download it as a first-class feature without a separate commercial license.
- Size (~2.46 GB fp32) is far beyond a casual install even before quantization.

This is a hard blocker, not a tuning issue.

## Why M2M100 is not integrated now

M2M100 418M is MIT and supports `en`/`fa`, so the license is acceptable. The remaining blockers
are engineering and evidence:

1. **Weights and download.** ~1.94 GB fp32; int8 quantization is roughly 0.5 GB (estimate, not
   measured here). A 0.5 GB+ opt-in download needs checksum pinning, resumable transfer, storage
   accounting, and a clear consent flow. That is a product decision, not a code tweak.
2. **Tokenizer and decode loop.** M2M100 needs a SentencePiece tokenizer plus an autoregressive
   decoder loop implemented over ONNX Runtime. The repo has ONNX Runtime but no translation
   tokenizer, no model, no install path, and no decode loop.
3. **Memory.** Encoder + decoder + KV cache + activations on a mid-range phone are plausibly
   > 1 GB peak (estimate). That can be killed by the OS on low-RAM devices at `minSdk 26`.
4. **Latency.** CPU decoding of subtitle batches is plausibly seconds per batch on mid-range
   hardware (estimate). Subtitle translation is interactive; slow jobs need checkpointing and
   cancellation, which adds surface area.
5. **No runtime evidence here.** This environment has no emulator or device. Claiming the model
   is faster or better would be fabricated. ML Kit quality is also unmeasured here.

## What "better" would require (gated architecture)

If the product later wants an offline neural pack, the safe shape is:

- **Opt-in pack**, never silent. Download over HTTPS with a pinned SHA-256 and a version, into
  app-private storage. Show size, license and progress. Allow delete.
- **Runtime**: ONNX Runtime Android (already present). Ship an int8 encoder/decoder plus a
  SentencePiece tokenizer asset. Greedy decode with a bounded max length; batch by cue group.
- **Memory guard**: refuse to load on devices below a measured RAM threshold; unload after idle;
  fall back to ML Kit on OOM.
- **Latency guard**: benchmark on a named reference device; publish numbers; keep the existing
  per-media progress, pause and cancel behavior.
- **Correctness guard**: reuse `TranslationQualityGuard` (script/echo/duplicate checks) and the
  glossary enforcement. Do not present the pack as context-aware unless it is.
- **License review**: NLLB is out (NC). M2M100 (MIT) is the only verified-permissive candidate
  here; verify any other model's license before shipping.
- **Evaluation**: expand beyond the 23-sample harness to a reviewed set with human scoring. The
  harness checks structure, not translation quality.

## Blocker summary

| Candidate | License | Size | Tokenizer/loop | Runtime evidence | Verdict |
|-----------|---------|------|----------------|------------------|---------|
| ML Kit (current) | Google SDK terms | per-pack download | provided by SDK | app already uses it; not device-verified here | **keep** |
| NLLB-200 distilled 600M | CC-BY-NC-4.0 | ~2.46 GB fp32 | custom | none | **reject (license)** |
| M2M100 418M | MIT | ~1.94 GB fp32 (~0.5 GB int8, est.) | custom (SentencePiece + decode loop) | none | **defer (size/RAM/latency unverified)** |
| OPUS-MT | not verified | not verified | custom | none | **not evaluated** |

## Honest claims

- OS 5.2 continues to use ML Kit on-device translation. It is real, offline after the consented
  model download, and does not send subtitle text to a remote server.
- OS 5.2 does **not** ship a neural NLLB/M2M100 translator and does **not** claim
  context-aware or neural translation beyond ML Kit.
- The 23-sample evaluation is a harness sanity check, not proof of translation quality.
- No emulator or physical device was available, so no runtime latency/memory claim is made.
