# OS 6.0 — Baseline Audit

Date: 2026-12-23
Branch under audit: `feature/os-5.2-translation-and-experience-20261223`
Verified start SHA: `cf39bc2a20fd7e0528d0c0c1ff64b34c6250321c`
Working branch: `development/os-6.0-media-intelligence-20261223`

Method: read the repository, ran the baseline unit suite, compiled and linted before changing code,
then re-ran everything after the increment. Claims below cite files. Anything that needs a physical
device is marked **device-unverified**; nothing in this document was tested on an emulator, because
`/dev/kvm` does not exist in this environment and no emulator/adb is installed.

---

## 1. Repository inventory

### 1.1 Build and modules

| Item | Finding | Evidence |
| --- | --- | --- |
| Gradle wrapper | 8.13 | `gradle/wrapper/gradle-wrapper.properties` |
| Kotlin | 2.2.20 | `gradle/libs.versions.toml` |
| Compose BOM | 2025.10.01 | `gradle/libs.versions.toml` |
| Media3 | 1.11.1 | `gradle/libs.versions.toml` |
| Version identity | `app-version-code = 9`, `app-version-name = 4.1.0` | `gradle/libs.versions.toml` |
| minSdk / target | 26 / current SDK | `app/build.gradle.kts` |
| Modules | `:app`, `:core:common`, `:core:media-model`, `:core:playback-api`, `:core:library-api`, `:platform:execution` | `settings.gradle.kts` |

The OS generation (6.0) is a product/design label. The installed version intentionally stays `4.1.0`
until a release step; this branch changes no version, signing or release configuration.

### 1.2 Design system

Files: `designsystem/OsTheme.kt`, `OsTokens.kt`, `OsAppearance.kt`, `OsMotion.kt`,
`OsLayoutMetrics.kt`, `OsBidiText.kt`, `AuroraSurfaces.kt`, `OsIdentity.kt` (new),
`SharedPreferencesOsPreferenceStore.kt`.

Finding: the palette, density and bidi helpers were solid, but the top-level headers used English
eyebrows ("AURORA HOME", "AURORA LIBRARY", "AURORA SETTINGS") inside an RTL Persian app, and there was
no single brand mark. There was no shared Persian eyebrow constant, so copy drifted per screen.

### 1.3 Navigation and shell

Files: `ui/OsAppShell.kt`, `ui/OsNavigation.kt`, `ui/aurora2/AuroraNavigationModel.kt`.

Finding: `OsMainDestination` has HOME / LIBRARY / FOLDERS / PLAYLISTS / STUDIO. Chrome hides for
player, history and PiP. The "more" sheet exists. There was no global intelligence destination and the
Home search icon simply jumped to the library.

### 1.4 Home and library

Files: `ui/HomeScreen.kt`, `ui/aurora2/EffortlessHomeModel.kt`, `ui/LibraryHubScreen.kt`,
`ui/LibraryScreen.kt`, `ui/FoldersScreen.kt`, `ui/PlaylistsScreen.kt`, `ui/HistoryScreen.kt`,
`library/DuplicateDetector.kt`, `ui/LibraryBrowseModel.kt`, `ui/FolderBrowseModel.kt`.

Finding: Home is already a player home with one hero and two real shelves. Library is folder-first.
Identity is volume + relative path. Duplicate detection and reclaimable-size summaries exist. Library
search covers titles only; there was no cross-library dialogue search surface.

### 1.5 Playback

Files: `MainActivity.kt`, `ui/PlayerScreen.kt`, `engine/playback/*`, `feature/player/*`,
`security/vault/*`.

Finding: one authoritative overlay state, shared quick controls, subtitle sheet, smart timeline,
sleep timer, queue/repeat/shuffle policy, vault playback gate and process-safe app lock. The player is
the most mature area. Device QA has never been performed in this environment.

### 1.6 Subtitles, translation, media AI

Files: `studio/asr/*`, `services/*Translation*`, `subtitles/*`, `studio/*`,
`ui/studio/*`.

Finding: the one-tap pipeline is real (detection → routing → Vosk → consented ML Kit → alignment →
formatter → guard → SRT). Glossary, bilingual export, quality checks and benchmark harness exist.
ML Kit is cue-by-cue (`contextWindowCues = 1`); the vector-search engine exists but has no bundled
model, no install path and is not connected to live search. Whisper.cpp is unavailable. No generative
VLM ships. These constraints are already recorded in the capability catalog.

### 1.7 Search

Files: `feature/player/DialogueSearch.kt`, `studio/SemanticTranscriptSearch.kt`,
`ui/PlayerScreen.kt`.

Finding: in-player dialogue search exists for the **currently open** media only. There was no
library-wide search across titles and stored transcripts, and no way to jump from a remembered line to
its video position outside the player.

### 1.8 Privacy and storage

Files: `security/vault/*`, `security/lock/*`, `engine/playback/PlaybackAccessGate.kt`,
`studio/StudioStore.kt`, `subtitles/SubtitleAttachmentStore.kt`.

Finding: vault encryption and lock gating are implemented, with storage boundaries rejecting
`osvault://`. Device verification of vault playback remains pending.

### 1.9 Tests

`app/src/test/java/com/path/player/**` contained 1,323 passing tests before this increment. The
capability snapshot lives at `app/src/test/resources/os4-capability-matrix.json` and is kept in lock-step
by `CapabilityMatrixSnapshotTest`.

---

## 2. Baseline verification

Environment: JDK 21 runtime with Gradle toolchain pinned to JDK 17, Android SDK at
`/workspace/tools/android-sdk`, `GRADLE_USER_HOME=/workspace/tools/gradle-home`.

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=/workspace/tools/jdk17 :app:testDebugUnitTest
→ 185 test classes, 1323 tests, 0 failures, 0 errors, 0 skipped
```

The baseline was green. No pre-existing failure was inherited.

---

## 3. Gaps against the OS 6.0 target

| # | Gap | Severity | Status after this increment |
| --- | --- | --- | --- |
| G1 | No global search across titles and stored dialogue | High | **Closed for lexical search**; full-text index is Phase 2 |
| G2 | English eyebrows in RTL Persian UI, no brand mark | Medium | **Closed** |
| G3 | Home search icon led to library, not search | Medium | **Closed** |
| G4 | No honest transcript-coverage indicator | Medium | **Closed** (count pill in search) |
| G5 | No library-wide "jump to line" journey | High | **Closed** (dialogue row → real cue time) |
| G6 | Linear search scan per keystroke | Medium | Open; bounded by library size, index planned |
| G7 | No dedicated audio surface with route/focus controls | Medium | Open (Phase 1) |
| G8 | Series/episode grouping absent | Low | Open (Phase 2) |
| G9 | Semantic search not live | Low (correctly labelled) | Open (Phase 4, gated on a licensed model) |
| G10 | Device QA for vault, lock, PiP, HDR, sync, diarization | High | **Still open; cannot be closed here** |

---

## 4. What changed in this increment

New files:
- `app/src/main/java/com/path/player/designsystem/OsIdentity.kt`
- `app/src/main/java/com/path/player/ui/os6/MediaIntelligence.kt`
- `app/src/main/java/com/path/player/ui/MediaIntelligenceScreen.kt`
- `app/src/main/java/com/path/player/ui/components/Os6Components.kt`
- `app/src/test/java/com/path/player/ui/os6/MediaIntelligenceTest.kt`
- `app/src/test/java/com/path/player/designsystem/OsIdentityTest.kt`

Modified files:
- `ui/HomeScreen.kt` — PRISM header, intelligence command bar, search action.
- `ui/LibraryHubScreen.kt` — PRISM header, Persian eyebrow, search action.
- `ui/SettingsScreen.kt` — PRISM header, Persian eyebrow, generation identity in About.
- `ui/HistoryScreen.kt`, `ui/PlaylistsScreen.kt`, `ui/studio/StudioScreen.kt` — Persian eyebrows.
- `ui/OsAppShell.kt` — intelligence state, content branch, callbacks on Home/Library.
- `MainActivity.kt` — intelligence state, transcript load on open, back handling, jump-to-cue playback.
- `os4/OsFeatureCatalog.kt` — truthful `assistant.library.intelligence` entry.
- `app/src/test/resources/os4-capability-matrix.json` — regenerated snapshot.

Behaviour: search covers normalized titles and stored transcript cues; vault media and vault
transcripts are excluded; a transcript whose media is missing is shown but not playable; tapping a
dialogue hit starts the video at that cue time. Transcripts are read from disk only when the search
screen opens.

---

## 5. Residual risks and unverified items

1. **No device or emulator run.** Layout, RTL wrapping, IME behaviour, back handling and jump-to-cue
   playback are compile- and logic-verified only.
2. **Search cost.** Each keystroke re-normalizes cue text. Acceptable for current library sizes, not
   proven at tens of thousands of cues.
3. **Transcript staleness.** The transcript map is loaded when search opens; a transcript created in
   the player after that is visible on the next open, not live.
4. **Vault/security** remains device-unverified, exactly as before this increment.
5. **Version identity.** The APK still reports 4.1.0; OS 6.0 is a design/program label until a release
   step changes `app-version-name`.
