# OS UI Design System and UX Foundation

**Stage:** OS-P2-001  
**Status:** Design foundation — pending visual canvas implementation and user review  
**Product direction:** Complete offline-first Android video player; minimal visual identity with professional capability depth.

## 1. Experience principles

1. **Playback is the product's center.** The library helps users reach a video quickly; controls and secondary tools must not compete with the content.
2. **Progressive disclosure.** Basic actions are immediately visible. Advanced playback, subtitle, audio and diagnostics controls live in contextual panels rather than permanently crowding the screen.
3. **Predictability over novelty.** Standard Android navigation, touch targets, back behavior, system bars and accessibility semantics take precedence over decorative interactions.
4. **One visual language.** Library, folders, player overlays, subtitle tools and settings share tokens, spacing, typography, icon weights, corner radii and motion rules.
5. **Fast perception.** Strong title hierarchy, restrained metadata, clear selected states and meaningful empty/loading/error states.
6. **No fake affordances.** Every visible action in an implementation must work; disabled or unavailable capabilities must explain why.
7. **Offline first.** Local media remains discoverable and playable without a network connection. Optional cloud AI must be visibly consent-gated and must never be implied to be local.

## 2. Visual direction

- **Mood:** quiet, precise, cinematic, confident; not arcade-like, neon-heavy or visually noisy.
- **Base surfaces:** deep neutral charcoal rather than absolute black, with a small elevation ladder.
- **Accent:** restrained cool violet/lavender for primary actions and active states. Avoid using accent for every icon or label.
- **Semantic colors:** success, warning and error are reserved for meaningful state; never used as decoration.
- **Typography:** Android-native sans-serif system family; clear title/body/label hierarchy, tabular numerals for time and playback values. Support large font scaling.
- **Icons:** consistent 2 px visual stroke at baseline, familiar symbols, text labels for ambiguous or high-impact actions.
- **Shape:** moderate 12–18 dp cards/sheets, 10–12 dp controls, fully rounded chips only for compact filters and status.
- **Density:** comfortable 48 dp minimum touch targets, predictable 8 dp spacing grid, no cramped icon clusters.

## 3. Initial token proposal

These are design tokens, not final pixel-locked values. Validate contrast and OLED readability in visual review.

| Token | Proposed value | Usage |
|---|---|---|
| Background | #0B0D12 | App root |
| Surface 1 | #121722 | Main panels |
| Surface 2 | #1A2130 | Elevated cards and sheets |
| Surface 3 | #242D3D | Selected/pressed containers |
| Text primary | #F4F2FA | Titles and essential values |
| Text secondary | #A5ADBD | Metadata and helper text |
| Text muted | #747F93 | Low-priority metadata only |
| Accent | #B9A5FF | Primary action and selection |
| Accent pressed | #9E87F2 | Pressed primary action |
| Success | #63C99A | Confirmed success |
| Warning | #E9B96E | Caution and resource pressure |
| Error | #F17E88 | Errors and destructive confirmation |
| Divider | #293142 | Subtle separation |

Contrast must be measured for every text/surface pair before release. Do not use muted text for essential information.

## 4. Navigation model

Bottom navigation is limited to four stable destinations:
- **Library:** all discovered videos, search, sorting and filters.
- **Folders:** user-visible storage locations and folder hierarchy.
- **History:** recent playback and resume positions.
- **Settings:** playback, appearance, subtitles, audio, storage, privacy and about.

The player is a full-screen destination opened from a media item, not a fifth bottom-navigation tab. Player panels are contextual bottom sheets or compact overlays. System Back closes the topmost panel first, then exits player to the originating library context.

## 5. Screen inventory and information architecture

### 5.1 Library
- App bar: OS mark/name, search entry, overflow/settings access.
- Compact summary only when useful: video count or scan status; no large dashboard hero.
- Sort control: name, date, duration, size; ascending/descending.
- Filters: all, folders, favorites, recently added; avoid duplicating bottom navigation.
- Video row/card: thumbnail, title, duration, parent folder, optional file date; one clear primary tap target.
- Long-press selection enables batch actions; selection mode must be obvious and reversible.
- Empty state distinguishes no videos, no permission, scan not completed and inaccessible storage.
- Loading uses stable skeleton rows; scanning progress is non-blocking and dismissible.

### 5.2 Folders
- Breadcrumbs and clear parent navigation.
- Folder rows show name, video count and optional aggregate size.
- Hidden/system folders are excluded by default with a discoverable advanced toggle.
- Folder access failures are reported per folder and do not erase the rest of the library.
- User-selected SAF roots are distinguishable from automatically indexed MediaStore content.

### 5.3 Player — idle and active
- Video surface occupies available space; controls auto-hide after inactivity.
- Top overlay: Back, concise video title, overflow.
- Center: play/pause and seek feedback; double-tap seek zones retained as regression requirements.
- Bottom: seek bar, elapsed/remaining/duration display, previous/next where applicable, track/subtitle access and fit/scale control.
- Gesture zones: brightness left, volume right, horizontal seek; visual feedback must identify the adjusted property and value.
- Lock controls, rotation/orientation, aspect/fit modes, PiP and supported system display modes are contextual actions.
- Landscape and portrait layouts must be independently designed and tested; controls must not collide with cutouts or system insets.
- Error states distinguish unsupported codec, corrupt source, permission loss and resource constraints.

### 5.4 Playback tools
- Speed and pitch controls are separate from audio delay.
- Subtitle delay is separate from audio delay.
- Track selection exposes language, codec/channel metadata when available and selected state.
- Decoder fallback is not exposed as a confusing routine toggle; diagnostics may offer advanced control when supported.
- A compact tools sheet groups video, audio, subtitles, playback speed, screen fit and lock options.

### 5.5 Subtitle center
- Source subtitle track selection and external subtitle import.
- Separate views for original text, translated text and AI transcript.
- AI-generated subtitles show processing stage, language, speaker labels and uncertainty markers.
- Speaker labels are per-video speaker clusters, not claims about real-world identity.
- Translation language selection, local/cloud execution choice, explicit cloud consent and estimated resource cost.
- Cue editor with timing, text, style, delay, preview and non-destructive export.
- Preserve original imported/generated source; edits create an app-owned copy.
- RTL and mixed RTL/LTR preview is mandatory.

### 5.6 Settings
- Playback: resume, controls, seek interval, speed, orientation, fit, background/PiP.
- Library: scan roots, hidden files, sort defaults, refresh and storage permissions.
- Subtitles: default language, appearance, encoding fallback, timing and AI preferences.
- Audio: track preference, delay, effects where supported.
- Appearance: theme, density, thumbnails, animations and system bar behavior.
- Privacy & AI: local model management, cloud consent, clear AI artifacts and diagnostics policy.
- About: version, licenses, support and export diagnostics with explicit user review.

## 6. Interaction and motion rules

- Touch target minimum 48 dp; primary controls remain reachable one-handed where practical.
- No action should rely only on color or gesture; provide an accessible alternative.
- Long-running scan/AI tasks expose progress, pause/cancel where supported and survive navigation.
- Destructive actions require clear confirmation and describe what data is affected.
- Motion is functional: short fades/slides for sheets and control visibility; no decorative looping animation.
- Respect system animation scale and reduced-motion preferences.
- Haptics are optional, subtle and limited to meaningful state changes.
- Every screen must define loading, empty, permission-denied, recoverable-error and success states where applicable.

## 7. Accessibility, localization and display

- Full Persian/Arabic RTL, mixed bidi text, Latin filenames and timestamps.
- Dynamic font scaling without clipped player controls or truncated critical labels.
- Content descriptions for icon-only controls; TalkBack order follows visual and task hierarchy.
- Minimum contrast targets: WCAG AA for text; verify Android-specific rendering and disabled states.
- Edge-to-edge layouts with correct status/navigation/cutout insets.
- Support narrow phones, tablets/foldables where sensible, portrait and landscape.
- Time values use stable tabular numerals and localized formatting without corrupting media metadata.

## 8. Visual validation checklist

- [ ] Library first impression communicates videos, search and navigation within 2 seconds.
- [ ] A user can open a video in at most two deliberate taps from the library.
- [ ] Player controls are discoverable without obscuring the video.
- [ ] Portrait and landscape player compositions both have balanced hierarchy.
- [ ] RTL and mixed-direction filenames render correctly.
- [ ] Large text does not overlap controls.
- [ ] Empty, loading, scanning, permission and failure states are designed.
- [ ] All actions shown in the prototype have a defined behavior.
- [ ] Color contrast, touch target and focus order are checked.
- [ ] UI remains visually coherent across library, player, subtitle and settings.

## 9. Scope and implementation guardrails

- This document establishes the visual/interaction baseline only; it does not claim the UI has been implemented.
- No network media browsing/playback is introduced. The product remains local/offline-first.
- No AI capability is presented as available until a real provider/runtime is integrated and tested.
- Existing player behaviors to preserve during redesign: smooth playback, double-tap seek, brightness/volume gestures, fullscreen and touch lock.
- Known legacy defects to explicitly retest: incomplete media discovery, awkward UI, insufficient player capabilities and limited orientation/display modes.
- Final design approval should occur before the Compose UI implementation is treated as complete.
