# OS Redesign — Phase 0 Repository Audit

**Audit ID:** OS-P0-001  
**Date:** 2026-12-02  
**Audited branch:** `main`  
**Baseline commit:** `7e9c148a5fe9aed058bc117c0289c8775b23b3e3`  
**Working branch:** `redesign/phase-0-architecture`  
**Scope:** Read-only repository and architecture inspection. No application source code was changed.

## 1. Executive summary

The existing repository is not empty and is not a clean architectural starting point. It contains a substantial Android player implementation, a Node.js subtitle gateway, automated tests, and CI workflows.

The current Android application is nevertheless still a **single Gradle application module**. Some package-level separation exists, but it is not the approved target of real Gradle modularization. The current `MainActivity.kt` is approximately 103 KB and remains a major concentration of UI and application wiring.

**Recommendation:** preserve the existing implementation as a legacy reference and regression baseline. Build the redesigned OS on an isolated branch and migrate only audited, reusable behavior into the new architecture. Do not delete or overwrite the existing implementation during Phase 0.

## 2. Repository facts observed

| Item | Observed state |
|---|---|
| Repository | `ammarpe123-ai/lingoplay-android` |
| Default branch | `main` |
| Baseline commit | `7e9c148a5fe9aed058bc117c0289c8775b23b3e3` |
| Visibility | Private |
| Android language | Kotlin |
| UI framework | Jetpack Compose |
| Minimum Android | API 26 (Android 8.0) |
| Compile / target SDK | 36 / 36 |
| Android Gradle Plugin | 8.13.2 |
| Kotlin | 2.2.20 |
| Gradle wrapper | 8.13 |
| Media engine | AndroidX Media3 / ExoPlayer 1.11.1 |
| Gradle project modules | Root + one Android `:app` module |
| Tracked tree entries | 149 |
| Kotlin source files | 79 |
| Test-related files | 45 |
| Backend | Node.js gateway, no runtime npm dependencies listed in README |
| CI | Android and backend GitHub Actions workflows |

Counts are a snapshot of the inspected recursive Git tree, not a guarantee about future commits.

## 3. Existing implementation worth preserving as reference

The README and source tree describe or contain work in these areas:

- Media3 playback, gesture controls, fullscreen and resize modes.
- Audio and embedded/external subtitle track selection.
- Subtitle appearance settings and external SRT/WebVTT/ASS/SSA/TTML handling.
- Local folder selection and SAF-based media scanning.
- Playback history and resume position.
- Filename-based movie/series grouping.
- Thumbnail and media metadata extraction.
- Codec inventory and playback preflight diagnostics.
- Bounded playback recovery and OS Audio Studio.
- Subtitle parsing, timing adjustment, export and translation orchestration.
- Speech-to-subtitle workflow and server-side transcription/translation adapters.
- OpenSubtitles gateway implementation.
- JVM tests and GitHub Actions workflows for tests and debug APK builds.

These are repository-documented capabilities and code areas. They are **not** all independently verified on physical devices in this audit.

## 4. Confirmed architectural gaps against the newly approved target

### 4.1 Gradle modularization

- The project currently includes only `:app` as an Android Gradle module.
- Package folders such as `core`, `data`, `domain`, `engine`, and `feature` exist inside the app source tree.
- Package separation alone does not provide independent Gradle module boundaries, build isolation, or enforceable module dependency rules.

**Required direction:** introduce real Gradle modules gradually, with explicit dependency contracts and convention plugins where justified.

### 4.2 Application composition

- `MainActivity.kt` is approximately 103 KB.
- The source imports and wires many Android, Compose, Media3, storage, playback, subtitle, and UI concerns.
- This is a high coupling and maintenance risk for the redesigned product.

**Required direction:** keep the Activity as a thin host; move navigation, feature state, UI, use cases, repositories, and playback orchestration behind module boundaries.

### 4.3 Persistence

- The version catalog does not currently declare Room.
- The README describes persistent library/history behavior, while the inspected library repository includes a SharedPreferences-backed implementation.

**Required direction:** evaluate and define Room entities, migrations, DAOs, repositories, and DataStore preferences before implementation. Do not assume current persistence is sufficient for a large indexed library.

### 4.4 AI subtitle architecture

- The existing README and backend describe server-backed transcription and translation integrations.
- The backend is not deployed according to the README.
- This audit found no evidence of a complete local-first AI runtime.
- The approved OS requirements additionally include automatic language detection, speaker diarization, faithful non-sanitizing translation, local-first processing, optional cloud processing, and user-visible uncertainty.

**Required direction:** define provider-neutral interfaces for ASR, language identification, diarization, alignment, translation, and subtitle composition. Local and cloud runtimes must be replaceable implementations. Cloud transfer must require explicit user consent. No model selection or language coverage should be promised until evaluated.

### 4.5 Product scope mismatch

The README includes direct HTTP(S) media playback. The newly approved product scope is local, offline video playback.

**Required direction:** treat network media playback as legacy scope, not a requirement for the redesigned OS, unless the product owner explicitly changes the offline-only decision. Optional cloud AI is separate from online video playback.

### 4.6 Scanner and library completeness

The README describes SAF-selected folder scanning with a bounded depth of 8 and a cap of 1,000 indexed videos. This does not establish complete discovery of every accessible video on a device.

**Required direction:** design a permission-aware discovery strategy using MediaStore plus user-selected SAF locations, with clear coverage and limitations, incremental indexing, duplicate handling, scan diagnostics, and large-library performance tests. Never promise access to protected or inaccessible Android locations.

## 5. Previously reported user-test findings to carry forward

The following were reported by the product owner after testing the previous APK:

1. The scanner did not find and display all videos expected on the phone.
2. The interface was neither sufficiently professional nor sufficiently simple.
3. The feature set was substantially behind the user's MX Player benchmark.
4. The experience was limited to portrait presentation where landscape and other display modes were expected.

Previously reported strengths to preserve as regression targets:

- Smooth basic video playback.
- Double-tap seeking.
- Brightness and volume gestures.
- Fullscreen playback and touch lock.

These are user-reported observations, not independently reproduced in this repository audit.

## 6. Approved product and platform constraints

The redesign must use these decisions as requirements:

- Complete, competitive local video player and local video-library experience.
- Offline-first playback; local playback must not depend on a network connection.
- Minimum Android API 26.
- Device target from low-end through high-end Android phones.
- Real Gradle modularization.
- Local-first AI with optional cloud processing.
- AI-generated subtitles from speech, automatic language identification, translation into the user's chosen language, timing alignment, and speaker diarization.
- Translation must not automatically censor, sanitize, or soften the source speech. Uncertain recognition must be represented honestly rather than invented.
- Minimal visual identity with simple everyday operation and access to advanced controls.
- No coding of the redesigned product until Phase 0 architecture and product contracts are approved.

## 7. Risks requiring explicit treatment in Phase 0

1. **API 26 compatibility:** every selected AndroidX/Media3/AI dependency must be checked for minSdk compatibility; feature behavior must be capability-gated.
2. **Low-end devices:** playback must outrank background AI jobs; models need size/resource tiers and cancellation/resume behavior.
3. **Decoder variance:** platform codec inventory is only a hint; real sample playback is required across device classes.
4. **Storage access:** MediaStore and SAF expose different scopes; inaccessible folders must not be reported as successfully scanned.
5. **Large libraries:** indexing, thumbnails, search, and database migrations need scale tests.
6. **Privacy:** local/cloud processing must be visible; cloud transfer requires affirmative consent and clear data handling.
7. **AI fidelity:** ASR, diarization, translation, and timing each need separate quality metrics and representative test corpora.
8. **Model licensing and distribution:** licenses, model sizes, supported languages, offline redistribution rights, and update strategy must be audited before choosing models.
9. **Build complexity:** real Gradle modules must be introduced incrementally to avoid an unbuildable intermediate state.
10. **Scope creep:** MX Player feature parity must be tracked in a capability matrix; network playback and unrelated media-server features remain out of scope unless approved.

## 8. CI and verification status

The Android workflow is configured to:

- Validate the Gradle wrapper.
- Set up JDK 17 and Android SDK 36.
- Run `./gradlew --no-daemon :app:testDebugUnitTest`.
- Build `./gradlew --no-daemon :app:assembleDebug`.
- Upload a debug APK artifact.

The backend has a separate CI workflow.

**Important:** this audit inspected workflow configuration only. It did not execute Gradle, run GitHub Actions, build an APK, or test on a physical device. Therefore no current build/test pass is claimed.

## 9. Phase 0 exit criteria

Phase 0 is not complete until the following are approved and documented:

- Product requirements and scope boundary.
- MX Player capability/parity matrix with decisions per capability.
- Module map and allowed dependency directions.
- Domain model and database schema.
- Playback engine and lifecycle contract.
- Media discovery, scanner, and storage-access contract.
- Subtitle and AI pipeline contract, including local/cloud consent and speaker diarization.
- Security/privacy threat model.
- Performance budgets and low/mid/high device test matrix.
- Test strategy, release strategy, and migration strategy from the legacy implementation.

## 10. Immediate next task

**OS-P0-002:** create the product requirements and scope baseline, distinguishing:
- approved requirements,
- required but not yet technically validated capabilities,
- excluded scope,
- open decisions,
- measurable acceptance criteria.

No application source files were changed by OS-P0-001.
