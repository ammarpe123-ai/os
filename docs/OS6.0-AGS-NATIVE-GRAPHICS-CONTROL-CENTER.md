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
  from the device), active profile, the live video-fit quick control, the technology
  classification, and shortcuts to diagnostics/compatibility.
- **Profiles** — Classic, Aurora, Spatial, Cinematic, Performance, Custom. Each profile has an
  **independent persisted configuration** and an inline editor. Activating a *different* profile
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
| Video fit | Sets the Media3 `PlayerView` resize mode on the live player | `AgsVideoFit` |

The mapping from `AgsConfiguration` to the real effects is the pure `AgsTuning` object and is
unit-tested (`AgsTuningTest`).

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

Flat string keys (`ags.active_profile`, `ags.<profile>.motion|ambient|glass|video_fit`). A
missing or unknown value falls back to that **profile's** documented default, so an older build
that never wrote AGS keys loads the shipped look unchanged. The default active profile (Aurora)
maps to identity tuning, so first run is visually identical to before.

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
- Profile "video fit" is a preset: changing fit from the player overlay does not retroactively
  rewrite a stored profile.
