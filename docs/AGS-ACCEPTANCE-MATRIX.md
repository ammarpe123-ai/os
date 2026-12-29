# AGS Acceptance Matrix

Maps every AGS invariant to how it is enforced (automated test / source guard / reflection) and
to the manual device check that is still required. An invariant with no automated guard is a
finding, not an acceptance.

Status legend: **AUTO** = enforced by a JVM unit test in this repo; **MANUAL** = requires a
device/emulator (not available in the validation environment; see
`docs/OS6.0-AGS-NATIVE-GRAPHICS-CONTROL-CENTER.md`). No MANUAL row is claimed as passed here.

## Interface-only contract (the core of AGS)

| ID | Invariant | Guard (AUTO) | Device check (MANUAL) |
|---|---|---|---|
| INV-1 | `AgsConfiguration` has exactly `motion, ambient, glass, depth, vignette` — no video field | `AgsIsolationTest.an AGS configuration has interface fields only` | — |
| INV-2 | `AgsTuning` exposes no resize/video operation and returns `OsGraphicsTuning`/`Boolean` only | `AgsIsolationTest.the AGS effect mapping exposes no video operation` | — |
| INV-3 | `AgsUiState`/`AgsActions` carry no player surface | `AgsIsolationTest.the AGS UI state and actions carry no player surface` | — |
| INV-4 | Activating a profile changes only the active profile; no other stored config is rewritten | `AgsIsolationTest.activating a profile only changes which configuration is active`; `AgsActionsFactoryTest.activating a profile changes only which profile is active`; `AgsStoreTest.editing one profile never mutates another` | Activate each profile; confirm other profiles' summaries unchanged |
| INV-5 | AGS sources (`graphics/`, `ui/ags/`) reference no `PlayerView`, `AspectRatioFrameLayout`, `resizeMode`, `MediaItem`, `media3` | `AgsIsolationTest.no AGS source references a player or video-fit API` | — |
| INV-6 | The Activity builds AGS actions through the scanned `agsActions(...)` factory, never inline | `AgsIsolationTest.the AGS action wiring goes through the scanned factory, not inline in the activity` | — |
| INV-7 | Editing one profile config touches only that profile | `AgsActionsFactoryTest.editing a config changes only that profile` | Edit Classic; confirm Aurora/Spatial unchanged |
| INV-8 | AGS actions read live state, not a construction-time snapshot | `AgsActionsFactoryTest.actions read the current state instead of a construction-time snapshot` | — |

## Video fit stays player-owned

| ID | Invariant | Guard (AUTO) | Device check (MANUAL) |
|---|---|---|---|
| INV-9 | Video fit is the player's own setting (`os_player_settings` / `resize_mode`) | `PlayerVideoFitTest.the preference file is the player's own, not AGS`; `AgsIsolationTest.the player still owns the video-fit setting` | Change fit from the player overlay and Settings; confirm it applies and persists across restart |
| INV-10 | Every supported fit is a real Media3 resize mode; junk falls back to FIT | `PlayerVideoFitTest` (supported set, round trip, unknown → FIT) | — |
| INV-11 | Overlay cycle is fit→fill→zoom→fit and recovers from unknown | `PlayerVideoFitTest` (cycle, recovery, fixed modes outside cycle) | Tap the overlay fit button three times |
| INV-12 | Legacy `ags.<profile>.video_fit` keys are ignored on read and never rewritten/deleted | `AgsStoreTest.legacy video-fit keys from the previous AGS build are ignored and left intact` | — |
| INV-13 | A save writes interface keys only, never a video-fit/resize key | `AgsStoreTest.a save writes interface keys only` | — |

## Persistence & first-run safety

| ID | Invariant | Guard (AUTO) | Device check (MANUAL) |
|---|---|---|---|
| INV-14 | Missing/unknown keys fall back to each profile's documented default | `AgsStoreTest.unknown and malformed storage values fall back to documented defaults`; `AgsStoreTest.an empty store loads without any prior schema` | Fresh install: open AGS, expect Aurora active, no visual change |
| INV-15 | Save/load round-trips every profile independently | `AgsStoreTest.save and load round-trips every profile independently` | Edit profiles, restart app, confirm persistence |
| INV-16 | Aurora and neutral Custom default are identity (first run unchanged) | `AgsProfilesTest.Aurora and the neutral Custom default are identity…`; `OsGraphicsTuningTest.the default is the shipped interface` | Compare pre/post AGS build appearance on first run |
| INV-17 | The five presets have pairwise distinct effect signatures | `AgsProfilesTest.the five presets are visually distinct from each other` | Switch Classic/Spatial/Cinematic/Performance; confirm visible difference |
| INV-18 | Profile defaults match their documented intent | `AgsProfilesTest.profile defaults match their documented intent` | — |

## Control honesty

| ID | Invariant | Guard (AUTO) | Device check (MANUAL) |
|---|---|---|---|
| INV-19 | Only applied controls are interactive and map to a real field | `AgsControlCatalogTest.applied controls are interactive and map to a real profile field` | Edit each of the five controls; confirm a visible change |
| INV-20 | Not-applied effects are listed with a reason, never as toggles | `AgsControlCatalogTest.informational controls are never interactive…` | Compatibility page: AA/shaders/blur/colour shown as "not applied" |
| INV-21 | Video fit is `PLAYER_OWNED`, never an AGS field | `AgsControlCatalogTest.video fit is listed as player-owned and never as an AGS control` | Compatibility page: video fit under "player controls" |
| INV-22 | Rendering technologies are classified by role, never conflated; Vulkan never active | `AgsRendererCatalogTest` (roles, Filament/ANGLE not integrated, Vulkan follows device, Skia only active) | Overview: Skia active, Vulkan shown as device-dependent/not used |
| INV-23 | The Settings entry copy never advertises a video control and says AGS is interface-only | `AgsSettingsCopyTest.the settings entry never advertises a video control`; `…states that AGS changes the interface only` | Read the Settings → «گرافیک AGS» card copy |

## Theme, RTL, accessibility, motion

| ID | Invariant | Guard (AUTO) | Device check (MANUAL) |
|---|---|---|---|
| INV-24 | AGS UI uses start/end padding only and never forces layout direction | `AgsRtlAndThemeTest.AGS layout uses direction-aware padding only` | RTL layout on device: no mirrored padding artefacts |
| INV-25 | AGS colours come from the theme, no raw `Color(0x…)` literals | `AgsRtlAndThemeTest.AGS colours come from the theme, not raw literals` | Light and dark theme: contrast readable |
| INV-26 | Technical values are bidi-isolated | `AgsRtlAndThemeTest.technical values are bidi-isolated for the RTL layout`; `OsStatTile` isolates internally | GPU/GL/ABI strings render LTR inside RTL |
| INV-27 | AGS reduced motion only ever reduces; it ORs with the appearance preference | `OsGraphicsTuningTest.a profile can only ever reduce motion` | Enable app reduced-motion; activate a FULL-motion profile; animations stay off |
| INV-28 | Tuning values are clamped; invalid values are rejected at construction | `OsGraphicsTuningTest.hand-edited values are clamped…`; `…negative and non-finite values are rejected` | — |
| INV-29 | The active profile actually reaches `OsTheme` | `AgsRtlAndThemeTest.the active profile reaches the theme` | Activate Spatial; confirm glass/glow change across screens |
| INV-30 | The graphics section is discoverable and visible with an empty query | `AgsSettingsModelTest` | Settings search "گرافیک" / "ags" surfaces the entry |

## Diagnostics honesty (unverifiable without a device)

| ID | Invariant | Guard (AUTO) | Device check (MANUAL) |
|---|---|---|---|
| INV-31 | Capabilities come from real platform reads; unknown stays conservative | `AgsRendererCatalogTest.unknown capabilities stay conservative` | Compare GPU renderer string to device specs |
| INV-32 | Frame meter reports interface frames only, labelled as such, measured live | source review (no unit test possible) | Open Diagnostics: FPS/95% values move; label says "interface, not decoder" |
| INV-33 | Decoder FPS / GPU load / thermals / telemetry are declared not collected | `AgsScreen` "not collected" card (source) | Diagnostics page lists them as not collected |

## Known residual risks (recorded, not fixed)

- **Rotation dismisses the profile-activation confirmation** (`pendingProfile` is `remember`,
  not `rememberSaveable`). Low severity; no behaviour change. MANUAL.
- **EGL probe behaviour** on devices where a GL context is already active is device-dependent.
  MANUAL.
- **Frame meter** samples only while the Diagnostics page is composed. MANUAL.
- **Performance profile** is interface-only and cannot lower video quality; confirm on a
  low-end device that playback is unaffected. MANUAL.
