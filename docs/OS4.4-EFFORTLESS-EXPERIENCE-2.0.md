# OS — Effortless Experience 2.0

Status: implemented increment on `openhands/os-4.0-advanced-engines-ecosystem-20261216`
(PR #11 stays open and draft). Presentation and information architecture only: no package,
version, schema, engine or capability changes.

Principle: **Simple by default, powerful on demand.** AURORA Refined Spatial Design and
Persian-first RTL are preserved. Nothing professional is removed; it is progressively
disclosed.

## Method

The audit below was produced by reading the shipped source, not from assumptions:
`MainActivity.kt` (navigation and playback wiring), `ui/OsAppShell.kt`, `ui/OsNavigation.kt`,
`ui/HomeScreen.kt`, `ui/LibraryHubScreen.kt`, `ui/LibraryScreen.kt`, `ui/FoldersScreen.kt`,
`ui/PlayerScreen.kt`, `ui/SettingsScreen.kt`, `ui/studio/AutoSubtitlePanel.kt`,
`feature/onboarding/OnboardingModel.kt`, `os4/OsExperienceMode.kt`, plus the existing JVM
tests under `app/src/test/java/com/path/player/ui/**`.

## Journey audit (before this change)

Tap counts are counted from the shipped composables; "tab" means a bottom-bar destination.

| # | Journey | Before | Friction |
|---|---------|--------|----------|
| J1 | Open one video file from the phone | Home → hero button, **only while the library is empty**. With any library content the SAF picker is unreachable. | The most basic consumer action disappears once the user has content. |
| J2 | Resume the last video | Home → hero "ادامه" (1 tap), but the same history is repeated immediately below as a "ادامهٔ تماشا" shelf. | Duplicate entry points; two visually competing heroes. |
| J3 | Understand Home | 9 stacked blocks: header + stat pills, onboarding card, hero, 4 quick-action tiles, active-transcription card, continue shelf, recent shelf, folders, favourites, playlists, footer. | Dashboard, not a player home. Statistics are decoration, not decisions. |
| J4 | Reach the library | tab Library → segmented "پوشه‌ها"/"همهٔ ویدیوها". | Reasonable, but the segment resets to folders and the header repeats the counts. |
| J5 | Find the offline Persian subtitle flow | Player → chevron → "زیرنویس" tile → one-tap button. | Discoverability is weak: the tile text never says the flow can build a Persian subtitle. |
| J6 | Change an advanced setting | Settings → scroll past appearance/playback/library → expand "ابزارهای آنلاین" / "تشخیص". | Advanced groups are hidden by experience mode only; in Advanced mode there is no explicit "advanced" boundary, so technical rows sit in the same scroll as everyday rows. |
| J7 | First run | Home → onboarding card (3 of 5 bullets) → "شروع" → Library tab → choose folder/scan. | The card's primary action does not open a video; it navigates into a screen that then asks again. |
| J8 | Simple mode | Studio disappears from "more"; online/diagnostics disappear from Settings. | Correct, but Settings gives no explanation of how to get an advanced control back. |

## Target journeys (after this change)

| # | Journey | After |
|---|---------|-------|
| J1 | Open one video file | Home → **باز کردن ویدیو** (1 tap, always present). |
| J2 | Resume | Home → hero primary action (1 tap). The shelf below excludes the hero item, so nothing is duplicated. |
| J3 | Home at a glance | Header (search/settings) → optional onboarding card → hero (one primary action) → one row of at most three real actions → continue shelf → recent shelf. No statistics, folders, favourites or playlists shelves. |
| J5 | Persian auto-subtitle | Player → chevron → "زیرنویس" tile (subtitle now names the one-tap Persian flow and its prerequisite) → one-tap button. Unchanged depth, better signposting. |
| J6 | Advanced setting | Settings → "پیشرفته" group (one tap to expand), containing online tools and diagnostics. Simple mode shows a truthful notice with a one-tap jump to the experience selector. |
| J7 | First run | Onboarding card → **باز کردن ویدیو** / **انتخاب پوشه** / **اسکن دستگاه** (1 tap), or "بعداً". Replayable from Settings. |

## Acceptance criteria

- AC-1 Home exposes exactly one primary action, and it is always a real action:
  open player (active media), resume (history), or open video (empty).
- AC-2 Home always offers the SAF "open video" action, regardless of library size.
- AC-3 Home renders no statistic pills, folder previews, favourites shelf or playlists shelf.
- AC-4 Continue Watching appears only when history exists, and the hero item is not repeated
  in the shelf.
- AC-5 The tools/Studio entry point is present in Advanced/Professional and absent in Simple,
  matching `OsNavigationModel.overflowFor`.
- AC-6 Empty library shows three real next steps (open video, choose folder, scan) and never
  an inert control.
- AC-7 Settings shows an explicit collapsed "پیشرفته" group in Advanced/Professional; Simple
  shows a notice that names the exact remedy.
- AC-8 Settings search auto-expands the advanced group when the query matches advanced content.
- AC-9 Onboarding's primary action opens the file picker; folder selection stays SAF-only;
  "بعداً" persists completion; replay from Settings still works.
- AC-10 All touched interactive elements have a content description or a text label and a
  minimum 48 dp target.
- AC-11 No new permission, no new dependency, no analytics, no upload, no schema change.

## Decisions

- The persisted experience-mode default is unchanged (`DEFAULT = ADVANCED`). Switching the
  default to Simple would hide Studio — and with it the model/backup/vault management that
  makes the offline Persian subtitle flow installable — for every existing user. Simplicity
  is delivered through Home structure, collapsed advanced settings and the one-tap subtitle
  entry instead of silently removing visible features.
- Home reuses `AuroraHomeModel.hero` for hero rules and `OsNavigationModel.overflowFor` for
  tool visibility, so Home cannot disagree with navigation about what exists.
- The subtitle tool tile now names the offline Persian flow and its model prerequisite, but
  the panel itself (consent, sizes, progress, cancellation, provenance) is untouched.

## Implementation map

- `ui/aurora2/EffortlessHomeModel.kt` — pure Home plan (hero mode, primary/secondary actions,
  sections, empty-state actions). Reuses `AuroraHomeModel.hero` so hero rules stay single-sourced.
- `ui/HomeScreen.kt` — renders the plan with existing AURORA components
  (`AuroraHeroCard`, `AuroraActionTile`, `AuroraSectionHeading`, `AuroraEmptyState`, `AuroraNotice`).
- `ui/aurora2/AuroraSettingsModel.kt` — adds `SettingsDisclosure` (advanced group visibility and
  auto-expand on search).
- `ui/SettingsScreen.kt` — one collapsed "پیشرفته" group, simple-mode notice with remedy.
- `feature/onboarding/OnboardingModel.kt` — adds a compact `HomeOnboarding` action plan; the
  step list and persistence are unchanged.
- Tests: `EffortlessHomeModelTest`, extended `AuroraSettingsModelTest`, extended
  `OnboardingModelTest`.

## Non-goals

- No player gesture, lock, fullscreen, PiP, track-selection or playback-lifecycle change.
- No subtitle engine, model catalogue, translation or provenance change.
- No dependency upgrade, version bump, permission or storage-schema change.

## Verification (2026-12-21)

```bash
export JAVA_HOME=/workspace/tools/jdk17
export ANDROID_HOME=/workspace/tools/android-sdk
export GRADLE_USER_HOME=/workspace/tools/gradle-home
./gradlew --no-daemon test testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

- BUILD SUCCESSFUL. Unit tests: 2,280 executed, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug`: 0 errors, 93 warnings (all pre-existing categories: UseKtx,
  GradleDependency, InlinedApi, SdCardPath, …). No lint issue in any file touched here.
- `:app:assembleDebug`: `app/build/outputs/apk/debug/app-debug.apk`, 179,155,986 bytes,
  SHA-256 `ed8ee374c6bd8f41e7217202ed88862c2e34a6b4d54dc7e31e0ecab7c7ebaaa1`,
  debug-signed (`CN=Android Debug`), `com.path.player` versionCode 9 / 4.1.0, minSdk 26,
  targetSdk 36 — identity unchanged.
- `:app:assembleDebugAndroidTest`: `app-debug-androidTest.apk` compiles (not executed; no
  device or emulator in this environment).
- `git diff --check`: clean.

## Known limitations

- No emulator or device is available in this environment. Verification is compilation, JVM
  unit tests, lint, `assembleDebug` and androidTest compilation. Visual/RTL, TalkBack and
  one-hand ergonomics still need device QA.
