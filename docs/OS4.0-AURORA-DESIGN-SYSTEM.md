# OS 4.0 — AURORA Refined Spatial Design System

AURORA is the OS 4.0 visual language. It keeps the product premium and cinematic without
turning the interface into decoration: matte layered surfaces, restrained ambient light,
soft multi-layer shadows, hairline edge highlights and one accent sweep. It never uses
continuous decorative animation, realtime 3D, or expensive background blur.

## 1. Composition

The working blend is 30% minimalism, 25% spatial depth, 15% Fluent structure, 15% cinematic
lighting, 10% restrained glass and 5% neumorphic softness. In practice:

- One clear focal surface per screen; secondary content sits on quieter layers.
- Depth is expressed through surface value, a hairline border, a top edge highlight and a
  soft shadow — not through thick outlines or permanent glow.
- Glass is reserved for toolbars, sheets and floating transport, where translucency helps
  content stay visible underneath.
- Ambient light is two static radial washes (Aurora Blue and Soft Violet) behind the content.
- Motion is short and purposeful: press scale, state cross-fades, sheet enter/exit. Reduced
  motion collapses these to identity.

## 2. Palette and semantic roles

Anchor colors:

| Anchor | Hex |
|---|---|
| Obsidian | `#0B1018` |
| Graphite | `#182332` |
| Silver | `#8295AD` |
| Aurora Blue | `#789BFF` |
| Soft Violet | `#A18CEB` |
| Pearl | `#E5EAF2` |

Dark and light themes are separately tuned. Light mode is a pearl surface family, not an
inversion of the dark palette. Every screen reads semantic roles through `OsPalette`:

| Role | Dark | Light |
|---|---|---|
| background | `#0B1018` | `#F3F6FB` |
| backgroundGlow | `#141D2C` | `#E6EDF9` |
| surface | `#101724` | `#FFFFFF` |
| surfaceRaised | `#182332` | `#EDF1F8` |
| surfaceElevated | `#1F2C3F` | `#E3E9F3` |
| surfaceSunken | `#080C13` | `#E8EDF5` |
| card | `#141C2A` | `#FFFFFF` |
| glassSurface | `#B3182332` | `#E6FFFFFF` |
| glassBorder | `#40A9B7CB` | `#1F182332` |
| edgeHighlight | `#2EFFFFFF` | `#CCFFFFFF` |
| textPrimary | `#E5EAF2` | `#0E1622` |
| textSecondary | `#B3C0D2` | `#3B4757` |
| textMuted | `#8295AD` | `#5D6B7E` |
| accent (Violet) | `#A18CEB` | `#5B45C9` |
| accentContainer | `#2A2547` | `#E9E4FF` |
| onAccent | `#0B1018` | `#FFFFFF` |
| success | `#6FD6A8` | `#137A50` |
| warning | `#E9C07A` | `#8A5A12` |
| error | `#F08A93` | `#B3261E` |
| border | `#28374D` | `#D5DEEA` |
| divider | `#243044` | `#E1E7F0` |
| focus | `#9DB8FF` | `#2F62E0` |
| disabledSurface | `#1A2230` | `#E9EDF4` |
| disabledContent | `#5B6A80` | `#9AA6B6` |
| scrim | `#D9080C13` | `#990A0F18` |

All text, success, warning, error and `onAccent` pairs are tested at a WCAG contrast ratio of
at least 4.5:1 for every accent family and both themes (`OsPaletteTest`).

`onAccent` is near-black in dark mode and white in light mode. Never use `background` as a
content color on an accent surface.

## 3. Depth and material

`OsDepth` defines elevation intent; `OsSpatialSurface` renders it:

| Depth | Use | Shadow |
|---|---|---|
| `SUNKEN` | wells, inline groups | none |
| `BASE` | standard cards and settings groups | none (border only) |
| `RAISED` | primary cards, media rows, Studio cards | 1 dp |
| `ELEVATED` | hero panels and prominent groups | 3 dp |
| `FLOATING` | sheets, transport, dialogs | 8 dp |

Each spatial surface combines a vertical matte gradient, a hairline semantic border, a
single top edge highlight and a soft ambient/spot shadow. The top highlight is subtle in dark
mode and near-invisible in light mode.

`OsAmbientBackground` paints the static wash and two radial glows. `OsGlassPanel` is the
translucent toolbar/sheet material. `OsHairlineDivider` is a material seam, not a drawn line.

## 4. Typography

The type scale is Persian-first: generous line heights for ascenders, descenders and
diacritics. `FontFamily.SansSerif` resolves to the platform Persian face (Noto Naskh, or
Vazirmatn when the OEM provides it). Scale highlights:

| Style | Size / line height | Weight |
|---|---|---|
| displayLarge | 38 / 52 sp | Black |
| headlineMedium | 22 / 31 sp | Bold |
| titleLarge | 17 / 25 sp | Bold |
| titleSmall | 13.5 / 21 sp | SemiBold |
| bodyMedium | 13.5 / 22 sp | Normal |
| bodySmall | 12 / 19 sp | Normal |
| labelLarge | 13 / 19 sp | SemiBold |
| labelSmall | 10.5 / 16 sp | Bold |

Letter spacing is zero or near-zero; Latin tracking values distort Persian joining.

## 5. Shape, spacing and touch

- Radii: 10 dp (small), 14 dp (control), 20 dp (card), 26 dp (large), 32 dp (hero).
- Screen padding is density-aware (`OsDimens.screenPadding(density)`), default 20 dp.
- Section gap 22 dp, card gap 12 dp.
- Every interactive control has a minimum 48 dp touch target.
- Content is centred and capped at 1240 dp on expanded windows (`OsContentFrame`); phones
  are unaffected. Navigation uses a bottom bar below the expanded breakpoint and a rail above.

## 6. Component system

Shared AURORA primitives live in `designsystem/AuroraSurfaces.kt` and
`ui/components/AuroraComponents.kt`:

- `OsPrimaryButton`, `OsSecondaryButton`, `OsIconAction`
- `OsAuroraToolbar`, `OsAuroraSectionHeader`
- `OsInputField`, `OsSwitchRow`, `OsSelectableRow`, `OsSegmentedControl`
- `OsSpatialSurface`, `OsGlassPanel`, `OsGlassPill`, `OsHairlineDivider`
- `OsDialogSurface`, `OsBottomSheet`, `OsBadge`, `OsKeyValueRow`, `OsInfoTile`
- `OsSectionCard`, `OsSettingRow`, `OsEmptyState`, `OsLoadingCard`, `OsInfoBanner`,
  `OsStatTile`, media and playlist cards, confirm dialog

Interaction rules:

- Press: 0.975 scale plus a value change, never a layout shift.
- Disabled: `disabledSurface` + `disabledContent` and a `disabled()` semantic.
- Focus: a 2 dp `focus` ring on buttons, icon actions and inputs.
- Selection: `selected`/`stateDescription` semantics on segmented controls and rows.
- Loading: skeleton blocks and progress indicators, never fake content.
- Empty/error/success: explicit Persian copy, icon and a real next action.

## 7. Persian-first language and RTL

The application's internal language is Persian.

- `MainActivity.attachBaseContext` pins `fa-IR` and RTL; `AndroidManifest` declares
  `android:localeConfig` with `fa-IR` first.
- `OsTheme(forceRtl = true)` sets `LocalLayoutDirection` to RTL at the Compose root.
- `OsBidiText` isolates clocks, filenames, URLs, codecs and mixed Persian/Latin tokens.
- `OsNumbers` is the numeral policy:
  - human counts, percentages, steps and file sizes: Persian digits (`۰–۹`, `٫`, `٪`);
  - clocks, durations, codecs, bitrates and URLs: Latin digits inside an LTR isolation run.
- Back affordances use `Icons.AutoMirrored`; layouts use `start`/`end`, never hard-coded
  left/right.
- Technical tokens (MP4, MKV, HEVC, AES-256-GCM, Keystore, Vosk, SRT) stay as tokens and are
  surrounded by Persian labels and explanations.

## 8. Accessibility

- Content descriptions are Persian for every icon-only action.
- Icon-only buttons carry a `contentDescription`; decorative icons pass `null`.
- Touch targets are at least 48 dp.
- Text scales with system font size; cards use `defaultMinSize` and wrapping labels.
- Focus rings and disabled semantics are part of the shared controls.
- Motion respects `OsMotion` and the system animator scale.
- Empty, loading, error and success states are announced as text, not color alone.

## 9. Anti-patterns

Not allowed: neon, noisy backgrounds, permanent glow, heavy blur, gratuitous 3D, decorative
animation loops, fake capability claims, inert controls, English placeholder copy, mechanical
dark-to-light inversion, Latin digits for human counts, or hard-coded left/right layout.
