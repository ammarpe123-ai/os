# OS 6.0 — Performance measurement protocol (Phase 7)

**status: protocol only — nothing has been measured.** No emulator and no physical device exist in
the implementation environment (`/dev/kvm` absent, no Android SDK under `/workspace/tools`), and the
Phase 7 policy forbids running Gradle in this pass. This document defines exactly how the numbers
must be produced later so nobody has to invent them.

Do not copy frame times into a release note, report or capability matrix unless they come from a run
that followed this protocol on the stated hardware.

---

## 1. Reference hardware and build

| Item | Requirement |
| --- | --- |
| Device class | mid-range phone, 2021–2023, 4–6 GB RAM, 60 Hz panel (e.g. Pixel 6a / Redmi Note class) |
| Second device | one low-end 2–3 GB device, to show the floor, not the ceiling |
| Build | `:app:assembleRelease` **or** `assembleDebug` with the same variant for every run |
| Build type recorded | the APK SHA-256 must be written next to the numbers |
| Thermal state | device cooled to ambient, battery > 50 %, battery saver off |
| Screen | fixed brightness, auto-brightness off, animations at system scale 1.0 |

## 2. Scenarios (all five, in this order)

1. **Cold start to Home** — force-stop, launch, first frame with a 200-item library.
2. **Library scroll** — open Library, fling the grid top→bottom→top three times.
3. **Search typing** — one character per 150 ms into Library search, 8 characters.
4. **Player open** — open a 1080p H.264 file, reveal/hide the overlay five times.
5. **Studio page open** — open Studio → Subtitle quality with a stored transcript.

Record each scenario separately. Never average across scenarios.

## 3. Instruments (use at least two, they disagree in useful ways)

```bash
# A. Frame timing from the platform (per-scenario, after resetting the stats)
adb shell dumpsys gfxinfo com.path.player reset
# ... run the scenario ...
adb shell dumpsys gfxinfo com.path.player
# read: Janky frames (%), 50th/90th/95th/99th percentile, number of frames

# B. Frame stats for the surface (headless-friendly)
adb shell dumpsys SurfaceFlinger --latency <layer-name>

# C. Compose recomposition counts
#    Android Studio > Layout Inspector > enable "Show recomposition counts"
#    then capture during scenario 1 and 3 and record which composables recompose per second.
```

Optional, only if the tooling is available: JankStats (already an AndroidX library family) and a
macrobenchmark module. **Adding a macrobenchmark module is a Gradle/build change and needs separate
authorisation** — it is not part of Phase 7 as delivered.

## 4. What must be recorded per scenario

| Field | Why |
| --- | --- |
| Device model, SoC, RAM, refresh rate, Android version | numbers are meaningless without the device |
| APK variant + SHA-256 | proves which build produced the numbers |
| Janky frame % | the headline number |
| p50 / p90 / p95 / p99 frame time (ms) | the distribution, not just the average |
| Total frames in the window | small samples hide jank |
| Top 3 recomposing composables (scenario 1 and 3 only) | actionable, unlike a raw count |
| Start type (cold/warm) for scenario 1 | cold is the number users feel |

## 5. Acceptance intent (targets, not results)

| Scenario | Target |
| --- | --- |
| Cold start to first Home frame | < 1200 ms mid-range |
| Scroll / fling | janky frames < 5 % |
| Search typing | no frame > 32 ms |
| Player overlay toggle | no frame > 32 ms |
| Studio page open | < 400 ms to first content frame |

These are intent for the first measurement run; they are not measurements and not promises.

## 6. Source-level findings already recorded (static, no device needed)

| # | Finding | Location | Status |
| --- | --- | --- | --- |
| 1 | Library derivations are all `remember`-keyed, so typing does not re-derive the whole library | `ui/LibraryScreen.kt` (`classified`, `browseIndex`, `filtered`, `seriesGroups`) | good, keep |
| 2 | Search index is built once per (videos, transcripts) pair, not per keystroke | `ui/os6/MediaIntelligenceIndex.kt`, `CueFullTextIndex` | good, keep |
| 3 | Two lazy lists had no stable key, forcing full item re-creation on data change | `studio/AiStudioScreen.kt`, `studio/AdvancedEnginesScreen.kt` | **fixed in Phase 7** (`itemsIndexed` + composite key) |
| 4 | `SubtitleAttachmentStore.load(uri)` runs inside `remember { }`, i.e. on the main thread at first composition | `ui/studio/SubtitleWorkspaceScreen.kt` | **open** — needs async attachment state + device check |
| 5 | `derivedStateOf` is unused in the app (0 occurrences) | whole app | open, refinement only |
| 6 | Directory size walks run on `Dispatchers.IO` | `ui/studio/HealthScreen.kt` | good, keep |
| 7 | Subtitle parsing runs in `LaunchedEffect` + `Dispatchers.IO` | `ui/studio/SubtitleWorkspaceScreen.kt` | good, keep |

## 7. How to report

Publish a table with one row per scenario and the fields from section 4, plus the APK hash and the
date. If a scenario could not be run, write "not run" — never a placeholder number.
