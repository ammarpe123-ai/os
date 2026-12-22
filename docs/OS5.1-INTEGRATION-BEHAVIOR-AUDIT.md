# OS 5.1 — Full integration, whole-application behavior audit and remediation

Date: 2026-12-23
Repository: `ammarpe123-ai/os`
Package: `com.path.player`

This record separates **code review**, **JVM tests**, **build/lint**, and **device QA**. No emulator
or physical device was available in this environment (`/dev/kvm` absent), so no runtime playback,
ASR, ML Kit download, vault, sync or TV behavior is claimed as device-verified.

## 1. Provenance and integration

- Expected and verified base branch: `openhands/os-4.0-advanced-engines-ecosystem-20261216`
- Base HEAD: `2a944861ca6dd6c93564a876df40b81e35f8896b` (verified ancestor of the integration branch)
- Integration branch: `integration/os-5.1-full-behavior-audit-20261223`
- Integration strategy: six unit branches were **cherry-picked** in dependency-free order onto the
  exact base. No merge commits, no force-push, no changes to `main`, the shared source branch, tags,
  signing or release settings. PR #11 was not touched.

Each source branch was fetched again and checked:

| Unit | Source branch tip | Code commit | Integration commit | Patch ID |
| --- | --- | --- | --- | --- |
| Playback | `a31ccf3ab5e8a9d88fa0195d3ee61bce16254f21` | `68e65772a976608d5cd314fced9f5f363c0b9cbe` | `45ee010` | matched |
| Library | `a3ffaa09d2d53b5b35e63f4139104500160d6b53` | `40509296ec5ba89973192e63bdd118c21d970872` | `473bff2` | matched |
| Subtitles | `460acf77d844ac309f1d6e229279183993e072da` | `65a5127857c6d7dcbcd3e088154e433b212e520f` | `f1650db` | matched |
| Vault | `e122d94a9671f828da0e986f336939632eefd277` | `188453a6924ac6813d334a0fdeb8ba65e539f084` | `cc42bda` | matched |
| Engines | `36f9dc9f35a7582655ff166c6a3340fb31c3690b` | `fa2a927fb44578b24a4c4ee5fb969284fa75e3be` | `7a5a391` | matched |
| Network | `015c73cdae0a10dd06cb7a30288d5e483da6aca4` | `015c73cdae0a10dd06cb7a30288d5e483da6aca4` | `c49f8f0` | matched |

All six branches were verified to have the expected base as an ancestor. `git patch-id --stable`
matched for every source/integration pair, so each unit's code and test changes are present
byte-for-byte; later integration fixes do not revert them.

Integration tip before the audit fixes: `c49f8f0b01d4926b56f1b6f36d7b0b39acaab234`.
Code/test integration commit: `06cc02f26ac18fa9f53c119bb34f712e20b8474d`. Final tip is this report's documentation commit; the exact pushed SHA is in the delivery message.

## 2. Behavior map and critical journeys

Code paths reviewed across every app feature, not only changed files:

| Area | Main code | Journey reviewed |
| --- | --- | --- |
| App entry/lifecycle | `MainActivity`, `OsPlayerApp`, `OsAppContainer` | launch, VIEW/SEND intent, recreate, process death, PiP, lock gate, backup restore journal |
| Playback | `engine/playback/*`, `ui/PlayerScreen`, `feature/player/*` | open/resume, queue advance, end-of-video, speed, tracks, gestures, sleep timer, error retry, history |
| Audio | `AudioStudio`, `AudioStudioSettingsStore`, `PlayerBehaviorPreferences` | equalizer/bass/loudness per media, presets, audio session changes, focus/output |
| Library | `ui/LibraryHubScreen`, `ui/LibraryScreen`, `LibraryBrowseModel`, `FolderBrowseModel` | scan, folders, filters, sort, search, duplicates, selection, permissions |
| Playlists/history | `feature/library/*`, `data/library/*` | add/reorder/play, queue identity, stale entries, resume, favourites |
| Subtitles | `subtitles/*`, `ui/studio/SubtitleQualityScreen`, `ui/PlayerScreen` | import, render, appearance, offset, merge, quality, export, attachment history |
| ASR/translation | `studio/asr/*`, `services/*Translation*`, `services/TranslationLanguages` | model install, detection, routing, ASR, translation, consent, alignment, glossary |
| Vault/app lock | `security/vault/*`, `security/lock/*`, `ui/AppLockScreen`, `ui/studio/VaultScreen` | enable lock, unlock, import/export, restore, rotation, background, media playback gate |
| Studio/engines | `studio/*`, `plugin/*`, `sync/*`, `ui/studio/*` | model downloads, diarization, vision, transcode, plugins, LAN sync, backup/storage |
| UI/UX | `designsystem/*`, `ui/aurora2/*`, `OsAppShell` | navigation, RTL, theme/contrast, settings search, phone/TV affordances, empty/loading/error |

## 3. Confirmed integration-phase defects and fixes

These are defects found **during this whole-application pass**, beyond the six unit fixes. Each
has a root-cause change and a regression test.

### I-1 (High, playback lifecycle) — launch intent restarted playback after Activity recreation

- **Journey:** open a video from another app (`ACTION_VIEW`/`ACTION_SEND`), rotate with
  “Don’t keep activities”, change font scale, or return after process recreation.
- **Reproduction:** external intent opens the player; recreate the Activity with a non-null
  `savedInstanceState`; the same intent is read again, `incomingMedia` gets a new token, the player
  reopens in fullscreen and re-prepares the item, overriding the user's pause and position.
- **Root cause:** `onCreate` always called `extractMediaUris(intent)`; the only de-duplication was a
  composition-local `remember` token that is lost when the player is torn down. Both the launch
  guard and the consumption marker were missing at the Activity level.
- **Fix:** `feature/player/IncomingMediaPolicy.kt`; `onCreate` reads the launch intent only when
  `savedInstanceState == null`; a consumed intent clears the Activity-owned `incomingMedia` slot.
  A vault-only lock still allows an ordinary incoming video; a whole-app lock keeps it pending.
- **Tests:** `IncomingMediaPolicyTest` (4 tests).

### I-2 (High, subtitle workflow) — saving a subtitle for the previous video restarted that video

- **Journey:** start a download/translation save; switch to another video while the IO is running.
- **Reproduction:** begin “save downloaded subtitle” or “save translated subtitle”, switch media
  before the SAF write completes; the completion path calls `startPlayback(oldMediaUri, subtitle)`,
  collapsing the newly opened video and replacing its queue.
- **Root cause:** both save callbacks read `currentMediaUri` before IO and then unconditionally
  called `startPlayback` for that stale URI.
- **Fix:** `feature/player/SubtitleSaveTargetPolicy.kt` compares the saved URI with the **live**
  player media item after IO. Only the still-open item reloads with the track; a switched item keeps
  the attachment for later and tells the user.
- **Tests:** `SubtitleSaveTargetPolicyTest` (5 tests).

### I-3 (Medium, network/privacy) — remote vision blocked the caller thread and followed redirects

- **Journey:** remote vision Q&A with an opt-in endpoint.
- **Root cause:** blocking `HttpURLConnection` IO inside `suspend fun` without
  `withContext(Dispatchers.IO)`, and `instanceFollowRedirects` defaulted to `true`, so a `3xx` could
  re-POST consented frames to a non-consented (possibly plaintext) host.
- **Fix:** `RemoteVisionQa` runs on `Dispatchers.IO`, disables redirects, rejects any `3xx`, and keeps
  the existing bounded body/answer limits.
- **Tests:** not JVM-unit-testable (Android `Bitmap`/`Base64`); covered by code review and
  compilation. This is explicitly **not** device-tested.

### I-4 (Medium, vault/security) — app-lock setting could be lost on process death

- **Journey:** enable or disable the OS app lock, then the process dies immediately.
- **Root cause:** `AppLockStore` wrote through `SharedPreferences.apply()` (asynchronous).
- **Fix:** `SharedPreferencesOsPreferenceStore` gains an explicit `synchronousWrites` mode used only
  by `AppLockStore`; the two short security keys are committed before returning. Cosmetic settings
  keep asynchronous writes.
- **Tests:** existing `AppLockPolicy`/store tests plus compilation; durability itself needs device QA.

### I-5 (Medium, network hardening) — sync sealed-frame ceiling and host shutdown

- **Journey:** LAN sync with a near-maximum frame; peer revokes the session.
- **Root cause:** reads were capped at the plaintext limit while a sealed frame adds 37 bytes;
  `REVOKE` stopped the worker but left the listening socket bound.
- **Fix:** `SyncProtocol.MAX_SEALED_FRAME_BYTES` is the read cap; `LocalSyncHost` closes and clears
  the server socket on `REVOKE`. A handshake `soTimeout` was added separately so a silent peer
  cannot hold the accept worker forever.
- **Tests:** `SyncCryptoTest` (max sealed frame fits, oversize rejected), plus existing protocol
  round-trips.

### I-7 (Medium, audio) — per-media equalizer settings could be erased before the audio session existed

- **Journey:** enable an EQ preset for a video, close and reopen the app, start the same video.
- **Reproduction:** the first composition can run before the player has an audio session id, so
  `AudioStudioController` exposes no bands. `AudioStudioSettings.normalized(emptyList())` collapsed
  the saved band levels to an empty list; the `LaunchedEffect` then wrote that empty list back to
  `os_audio_studio`, destroying the saved preset. When the real session arrived, there was nothing
  left to restore.
- **Root cause:** normalization treated "no bands available yet" the same as "all bands at zero".
- **Fix:** `AudioStudioSettings.normalized` preserves saved levels when the band list is empty; it
  still clamps them once real bands arrive. The existing per-media persistence and controller wiring
  are unchanged.
- **Tests:** `AudioStudioSettingsTest.savedBandLevelsSurviveNormalizationBeforeEffectsAreAvailable`.

### I-6 (Low, network) — pairing code accepted a padded five-digit prefix

- **Journey:** entering the six-digit pairing code by hand.
- **Root cause:** `verifyCode` left-padded any filtered input shorter than six digits.
- **Fix:** exactly six digits are required after filtering; separators such as `123-456` still work.
- **Tests:** `SyncCryptoTest` deterministic leading-zero secret (pre-fix this test fails).

## 4. Re-evaluation of the six units' residual risks

| Residual | Re-evaluation | Action |
| --- | --- | --- |
| Playback: launch intent re-read on recreate | Confirmed reachable and material; fixed as I-1 | fixed |
| Playback: <15 s video always restarts | Product rule, no data loss; left | documented |
| Playback: gesture brightness lost on surface switch | Needs Activity-level hoist; device-dependent | documented |
| Playback: swipe-seek may be read as tap | Device-only, needs real `View`; not reproduced | documented |
| Library: dead favourites/playlist URIs persisted | Storage pruning is a product decision (detached SD card) | documented |
| Library: no queue wrap; `S01E01` alone is a movie | Intentional | documented |
| Subtitles: recovered attachment shows offset 0 | Self-heals on next apply; clearing would reintroduce drift | documented |
| Subtitles: legacy untracked shift; DUPLICATE_TEXT count; >4000-char chunk | Inherent/UX/cosmetic; unchanged | documented |
| Vault R1: `SET_MEDIA_ITEM` checked against current media | Gate still pauses/blocks prepare; no decryption start reproduced | documented |
| Vault R2: two repository instances | Service only reads; no write/read race reproduced | documented |
| Vault R3: plaintext index metadata | Schema change; out of a bug-fix pass | documented |
| Vault R4: no directory fsync | Narrow crash window; V1 prunes phantom entries | documented |
| Vault R5: app lock uses `apply()` | Confirmed; fixed as I-4 | fixed |
| Vault R6: export staging survives a crash | Bounded cleanup on next open; streaming would change failure semantics | documented |
| Engines R1: forced diarization merges over-confident | Behavioural threshold decision; not a clear bug | documented |
| Engines R2: evaluator `-1` self-score | Latent, test-only | documented |
| Engines R3: `isSemantic` capability-based | Engine not wired to live search | documented |
| Engines R4: HDR probe conservative / tone-map path unused | Device HDR QA pending | documented |
| Engines R5: transcode dimensions ignore rotation | UI-level; needs product decision | documented |
| Engines R6: trim end sample overshoot | ≤1 sample, lossless remux | documented |
| Engines R7: download resume policy unused | Efficiency only; archive revalidated | documented |
| Network RISK-1: vision blocking IO + redirects | Confirmed reachable for a future caller; fixed as I-3 | fixed |
| Network RISK-2: sealed-frame cap | Confirmed; fixed as I-5 | fixed |
| Network RISK-3: REVOKE leaves port bound | Confirmed; fixed as I-5 | fixed |
| Network RISK-4: padded pairing code | Confirmed; fixed as I-6 | fixed |
| Network RISK-5: invalid plugin record cannot be removed | Real but needs a new quarantine UI/API; no public caller | follow-up |

## 5. OS 5.1 translation and UX work (summary)

The extended request is covered in `docs/OS5.1-TRANSLATION-AND-UX-ROADMAP.md`: translation
architecture, model evidence, what was actually implemented (local terminology memory + deterministic
enforcement + editor), all 40 product ideas classified and prioritized, and honest next steps.

Implemented in this increment:

- `subtitles/TranslationGlossary.kt` — local terminology model; accepts a translation that keeps the
  agreed term, deterministically restores a name the model left untranslated, and rejects a cue that
  dropped a required term instead of showing a wrong name.
- `subtitles/TranslationGlossaryStore.kt` — local-only JSON store (200-entry bound, malformed data
  loads as empty).
- `SubtitleTranslationEngine`/`SubtitleTranslationPipeline` accept a glossary; the one-tap ASR flow
  and the manual file translation load the same store.
- `ui/studio/TranslationGlossaryEditor.kt` — add/delete terms, embedded in the auto-subtitle panel
  (when a target language is selected) and in the manual subtitle translation panel.

No generative model, no fabricated translation provider, and no bundled model were added.

## 6. Tests and verification

Environment: JDK 17 (`/workspace/tools/jdk17`), Android SDK (`/workspace/tools/android-sdk`),
Gradle 8.13, isolated `GRADLE_USER_HOME=/workspace/tools/gradle-home`.

Baseline before integration fixes: `:app:testDebugUnitTest` passed with 172 suites / 1234 tests /
0 failures / 0 errors / 0 skipped (recorded in `/tmp/test_base.log`).

Commands run after the fixes (exact):

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:compileDebugAndroidTestKotlin
./gradlew --no-daemon :app:assembleDebug
```

Results: see section 8 (filled from `app/build/test-results/testDebugUnitTest/*.xml`, lint report and
APK output). No test result is claimed beyond what the logs show.

## 7. APK and device coverage

- APK path, size, SHA-256, package/version, signing type: see section 8.
- **No emulator and no physical device.** `/dev/kvm` is absent. Instrumentation was compile-only.
- Therefore the following remain **not runtime-verified**: external-intent playback after recreation,
  subtitle save during media switch, vault playback/lock/export, app-lock durability, LAN sync,
  ML Kit model download and translation, Vosk ASR, HDR/transcoding, diarization, vision Q&A, PiP,
  gestures, TV D-pad, RTL/TalkBack.

## 8. Final verification record

Command (single Gradle invocation after all fixes):

```bash
./gradlew --no-daemon --no-build-cache \
  :app:testDebugUnitTest :app:lintDebug \
  :app:compileDebugAndroidTestKotlin :app:assembleDebug
```

Result: **BUILD SUCCESSFUL in 2m 32s**, 75 actionable tasks (final run after the word-boundary glossary fix; an earlier identical chain also passed).

- `:app:testDebugUnitTest` — **176 suites, 1259 tests, 0 failures, 0 errors, 0 skipped**
  (parsed from `app/build/test-results/testDebugUnitTest/*.xml`). Baseline before this pass was
  172 suites / 1234 tests / 0 failures; the 25 added tests are the integration regressions and
  translation-glossary tests.
- `:app:testReleaseUnitTest` — **176 suites, 1259 tests, 0 failures, 0 errors, 0 skipped**.
- `:app:assembleRelease` — success; unsigned APK `app/build/outputs/apk/release/app-release-unsigned.apk`
  (170,443,427 bytes, SHA-256 `b4c73f23f4579bec518d74a2c5ecc3963a3ffd8132a177059ccef2b5f29aeaec`).
  No production signing key exists and none was added.
- `:app:lintDebug` — **0 errors** (`app/build/reports/lint-results-debug.xml` has no
  `severity="Error"`); warnings/hints are in the HTML report.
- `:app:compileDebugAndroidTestKotlin` — success (compile-only; no device run).
- `:app:assembleDebug` — success.

APK inspected:

- Path: `app/build/outputs/apk/debug/app-debug.apk`
- Size: 180,023,079 bytes (≈ 171.7 MiB)
- SHA-256: `3155503b2f83acb6077a38c8e2dba6a5b0e06e2ea09206f83be639aa91e2ec36`
- Package/version: `com.path.player`, versionCode `9`, versionName `4.1.0`
- minSdk `26`, targetSdk `36`, compileSdk `36`
- Signing: debug certificate `C=US, O=Android, CN=Android Debug`, APK Signature Scheme v2; no
  production signing key exists in the repository and none was changed.

No emulator (`/dev/kvm` absent) and no physical device were available: **runtime behavior is not
verified**, and instrumentation was **not executed**.

## 9. Limitations

- The translation glossary is **not** a model-level glossary. ML Kit has no per-app glossary API; a
  required term that the model paraphrases causes that cue to keep its source text plus a warning.
  It never invents a translation and never silently accepts a renamed character.
- No portable Persian↔English neural model is bundled. Sizes and licences of candidate models were
  checked (see roadmap); none is shipped because model size, licence and device latency were not
  validated. The existing on-device ML Kit provider remains the only offline engine.
- Plugin quarantine removal (NET RISK-5) is not implemented.
- Device-only behaviour cannot be certified from JVM tests or compilation.
