# OS 6.0 — AGS: Native Graphics & Spatial Control Center

Branch: `feature/ags-native-graphics-control-center` (from
`development/os-6.0-media-intelligence-20261223` @ `bad62c2`).
Status: **implemented, compiled, unit-tested and linted on this machine; NOT device-verified.**
No merge to the development branch, no release/signing/manifest/gradle change.

## What AGS is

AGS is a first-class, phone-first native area inside AURORA OS. It is **not** a website, a
webview, a desktop dashboard or a fake system-settings clone. It reuses the OS navigation, the
`OsTheme` design system (palette, typography, spacing, glass/spatial surfaces), Persian RTL,
back behaviour, dialogs and accessibility components.

Entry point: **Settings → «گرافیک AGS» → «بازکردن مرکز گرافیک AGS»**. It opens a full-window,
inset-aware area (same presentation contract as the player / media intelligence).

## Screens

- **Overview** — graphics environment (GPU renderer, OpenGL ES version, Vulkan, HDR, ABIs read
  from the device), active profile, the "AGS changes the interface only" notice, the technology
  classification, and shortcuts to diagnostics/compatibility.
- **Profiles** — Classic, Aurora, Spatial, Cinematic, Performance, Custom. Each profile has an
  **independent persisted configuration**, a live preview drawn from the same numbers the theme
  applies, and an inline editor. Activating a *different* profile
  always asks for confirmation before it replaces the current look; it never mutates other
  profiles' stored configuration.
- **Diagnostics** — real device capabilities (EGL `GL_VENDOR`/`GL_RENDERER`/`GL_VERSION`,
  `ActivityManager` GLES version, Vulkan feature, ABIs, HDR/PiP, API level), a **live measured**
  UI frame meter, and an explicit "not collected" list.
- **Compatibility** — every control with a truthful status: what is applied vs what is not, and
  why.

## Controls that are real (applied)

| Control | Effect | Field |
|---|---|---|
| Animation quality | Reduced collapses every motion token (`OsMotion`) | `AgsMotion` |
| Ambient lighting / visual effects | Scales the backdrop glow in `OsAmbientBackground` | `AgsAmbient` |
| Glass translucency / transparency | Scales glass-panel opacity in `OsGlassPanel` | `AgsGlass` |
| Surface depth | Scales shadow, edge highlight and sheen in `OsSpatialSurface` | `AgsDepth` |
| Edge framing | Soft vignette drawn behind the interface in `OsAmbientBackground` | `AgsVignette` |

The mapping from `AgsConfiguration` to the real effects is the pure `AgsTuning` object and is
unit-tested (`AgsTuningTest`).

**Video fit is not an AGS control.** It is a real, supported player setting owned by
`feature/player/PlayerVideoFit` and persisted in `os_player_settings`, and it is shown in the
Compatibility page as `PLAYER_OWNED`. See the isolation section below.

## Rendering technology classification (truthful)

`AgsRendererCatalog` classifies, never conflating roles:

- **Android Native / Skia** — FRAMEWORK — **ACTIVE** (Compose UI is drawn with it).
- **OpenGL ES** — GRAPHICS API — PLATFORM_AVAILABLE (Android's graphics substrate; the app's
  playback path has no custom shader stage, so no direct API selection is offered).
- **Vulkan** — GRAPHICS API — DEVICE_DEPENDENT when the device reports it, UNAVAILABLE otherwise;
  the OS does **not** use it as a playback backend, so it is never selectable.
- **Filament** — RENDER ENGINE — NOT_INTEGRATED (not a dependency).
- **ANGLE** — TRANSLATION layer — NOT_INTEGRATED (not a peer engine).

## Controls that are NOT applied (shown, never faked)

Anti-aliasing, shadows, scene lighting, shaders, blur, video colour processing and video render
quality are listed in `AgsControlCatalog` as `NOT_APPLIED` with the real reason. They are never
rendered as dead toggles.

## Diagnostics honesty

- GPU strings come from a throwaway EGL context (`AgsCapabilityProbe`), read off the main thread.
- The UI frame meter (`rememberUiFrameStats`) measures real interface frame intervals with the
  platform `Choreographer` while the diagnostics page is open; it is labelled as the UI frame
  rate, not the video decoder's.
- Decoder FPS, GPU load, thermals and any network telemetry are explicitly listed as **not
  collected**.

## Files

- `graphics/AgsConfig.kt` — enums, `AgsConfiguration`, `AgsProfiles` defaults.
- `feature/player/PlayerVideoFit.kt` — the player's own resize-mode setting (not AGS).
- `graphics/AgsStore.kt` — `AgsState` + persistence over `OsPreferenceStore` (file `os_ags`).
- `graphics/AgsTuning.kt` — pure config → effect mapping.
- `graphics/AgsCapabilities.kt` — capability snapshot + renderer classification.
- `graphics/AgsControlCatalog.kt` — truthful control catalogue.
- `graphics/AgsCapabilityProbe.kt` — real EGL/GLES/Vulkan/ABI probe.
- `designsystem/OsGraphicsTuning.kt` — `OsGraphicsTuning` + `LocalOsGraphics`.
- `designsystem/OsTheme.kt`, `AuroraSurfaces.kt` — consume the tuning (ambient glow, glass).
- `ui/ags/AgsScreen.kt`, `AgsFrameMeter.kt`, `AgsUiState.kt` — the UI.
- `ui/SettingsScreen.kt`, `ui/aurora2/AuroraSettingsModel.kt`, `ui/OsAppShell.kt`,
  `MainActivity.kt` — entry point, navigation, state and live application.

## Persistence & compatibility

Flat string keys (`ags.active_profile`, `ags.<profile>.motion|ambient|glass|depth|vignette`). A
missing or unknown value falls back to that **profile's** documented default, so an older build
that never wrote AGS keys loads the shipped look unchanged. The default active profile (Aurora)
maps to identity tuning, so first run is visually identical to before.

The previous AGS build also wrote `ags.<profile>.video_fit`. Those keys are now **ignored on
read and never rewritten or deleted** — no destructive migration, and a downgrade still finds
them intact.

## Verification (this machine)

- `:app:compileDebugKotlin` — success.
- `:app:testDebugUnitTest` — 1,706 tests, 0 failures (includes new AGS suites).
- `:app:lintDebug` — 0 errors (see gate log).
- `:app:assembleDebug` — success (debug-signed APK).

## Remaining risk / device QA

- No emulator or physical device in this environment: EGL probe output, frame meter values,
  glass/ambient visual tuning, RTL layout on real hardware and back navigation are **not**
  device-verified.
- Frame meter reports interface frames only; it does not and cannot report decoder frame rate.

## 2026-12-29 — UI renderer & video isolation

Branch: `feature/ags-ui-renderer-video-isolation` (from this AGS branch @ `7129748`).
No merge to `development/**` or `main`, no manifest/permission/dependency/CI/signing/version
change, no schema migration.

### The defect

AGS owned the player's Media3 resize mode: `AgsConfiguration.videoFit`, the
`ags.<profile>.video_fit` key, `AgsTuning.resizeMode`, and `MainActivity.applyAgsVideoFit`
which wrote the player's `resize_mode`. Activating a profile therefore resized the live video.

### The contract now

AGS is **only** the interface graphics/appearance/profile system. It cannot reach the video
pipeline:

- `AgsConfiguration` has exactly `motion`, `ambient`, `glass`, `depth`, `vignette` — no video
  field exists, so no profile can express a video change.
- `AgsTuning.toGraphicsTuning` returns `OsGraphicsTuning`, which has exactly `ambientScale`,
  `glassScale`, `depthScale`, `vignetteScale`, `reduceMotion`.
- `AgsUiState`/`AgsActions` carry no player surface; `MainActivity` writes no player preference
  from any AGS callback.
- The AGS sources reference no `PlayerView`, `AspectRatioFrameLayout`, `resizeMode`, `MediaItem`
  or `media3` symbol (enforced by `AgsIsolationTest`).
- Video fit remains the player's own setting in `feature/player/PlayerVideoFit`
  (`os_player_settings` / `resize_mode`), edited from Settings and the player overlay only.
  Legacy `ags.<profile>.video_fit` values stay on disk untouched and are ignored.

### Profiles (all interface-only)

| Profile | Motion | Ambient | Glass | Depth | Vignette |
|---|---|---|---|---|---|
| Classic | full | subtle | matte | raised | none |
| Aurora | full | balanced | balanced | raised | none |
| Spatial | full | vivid | glass | deep | soft |
| Cinematic | reduced | subtle | matte | raised | strong |
| Performance | reduced | off | matte | flat | none |
| Custom | user | user | user | user | user (starts neutral) |

Aurora and the neutral Custom default are identity, so a first run is unchanged. Performance
flattens and de-animates the *interface* only; it does not lower video quality or edit any user
setting. Each profile card renders a preview from the same numbers the theme applies.

### Capability honesty

AGS still ships no custom GPU engine, no Vulkan playback backend and no shader pipeline; the
Compatibility page says so explicitly, lists the five real interface effects as applied, video
fit as `PLAYER_OWNED`, and the unsupported effects with their reasons.

### Tests added

`AgsIsolationTest` (model/effect/UI reflection + source-symbol guard + activation purity),
`PlayerVideoFitTest` (standalone fit still works), `OsGraphicsTuningTest` (clamps, invalid input,
reduced motion), plus extended `AgsProfilesTest` (distinctness, ordering, defaults),
`AgsStoreTest` (legacy keys ignored and preserved, save writes interface keys only) and
`AgsControlCatalogTest` (video fit is player-owned, never an AGS field).
