# OS 4.0 AURORA — Per-Screen Audit Matrix

Status meaning:

- **Implemented** — screen reads AURORA tokens and shared components, Persian copy and RTL
  behavior are in place.
- **Partial** — the visual/linguistic work is in place, but a device-only behavior (playback,
  keyguard prompt, codec coverage, PiP) still needs runtime confirmation.
- **Not verified** — cannot be exercised in this environment (no emulator, no `/dev/kvm`).

Every row was checked against the actual Compose source, not a mockup. "Persian/RTL" means
visible strings are Persian and the layout uses start/end plus bidi isolation for technical
tokens.

## 1. Core navigation and home

| Screen | Current state | AURORA treatment | Persian / RTL | Acceptance check | Status |
|---|---|---|---|---|---|
| Home | Dashboard with hero, continue watching, quick actions, playlists | `OsAmbientBackground`, `OsSpatialSurface` hero at FLOATING depth, accent-sweep brand mark, `OsSectionHeader` | Persian headings, `OsNumbers` counts, RTL start/end | Scroll Home in dark/light; counts are Persian; hero not clipped at large font | Implemented |
| Bottom navigation / More sheet | Primary destinations + overflow | Glass bottom bar with hairline top seam, rail on expanded widths | Persian labels, mirrored icons | Rail appears on tablet width; labels ellipsize but stay readable | Implemented |
| Library | Search, filters, sort, duplicate groups, multi-select | Spatial media cards, search field, duplicate group surfaces, result count | Persian filters and counts, bidi-safe filenames | Search a mixed Persian/Latin filename; filter and select | Implemented |
| Folders | Folder tree/list, scan actions | Spatial rows, section headers, empty/loading states | Persian folder labels; technical paths isolated | Open folder, scan, empty state | Implemented |
| Playlists | Playlist list, detail, queue policy | Spatial playlist cards, detail surface, primary/secondary actions | Persian counts and queue copy | Create/rename/reorder/play a playlist | Implemented |
| History | Recent media with resume | Spatial rows and empty state | Persian timestamps and counts | Clear history, resume an item | Implemented |
| Settings / Appearance | Theme, accent, density, motion, player behavior, security, about | Grouped `OsSectionCard` / `OsSettingRow`, expandable headers | Persian labels, Persian numerals in summaries | Toggle dark/light, accent, density; verify focus rings | Implemented |

## 2. Player and playback surfaces

| Screen | Current state | AURORA treatment | Persian / RTL | Acceptance check | Status |
|---|---|---|---|---|---|
| Player — compact | Media3 view + mirrored Compose overlay | Scrim gradients, glass transport, spatial cards, accent actions | Persian controls and accessibility descriptions | Play local file; compact controls; ±10 s; speed sheet | Partial (device playback pending) |
| Player — fullscreen | Fullscreen controls, lock, aspect | Same tokens; controls remain legible over video | Persian labels, RTL icons | Enter/exit fullscreen, lock controls, aspect modes | Partial (device) |
| Player sheets | Tracks, subtitle, audio, technical info, speed | `OsBottomSheet` / spatial panels | Persian titles, technical values isolated | Open every sheet; no clipped Persian text | Implemented |
| Smart Timeline | Chapter bar + transport | Accent chapter shading, silence shading, resume marker | Persian chapter counts, Persian numerals | Only appears with transcript; seek/next/previous | Implemented |
| Media preflight | Static track/decoder analysis | Spatial card with semantic success/warning/error | Persian labels; technical values isolated | Open a media item with unknown codecs | Implemented |
| Media technical info | Codec/resolution/bitrate details | Spatial card, key/value rows | Persian labels, bidi-safe values | Expand details; no invented values | Implemented |
| Device codec inventory | `MediaCodecList` snapshot | Spatial card, summary metrics | Persian metrics and counts, codec ids isolated | Refresh inventory | Implemented |
| Audio Studio | Equalizer, bass boost, loudness | Spatial card, semantic accent/muted text | Persian copy, technical dB values isolated | Toggle and change bands | Partial (device audio effects) |

## 3. Studio suite

| Screen | Current state | AURORA treatment | Persian / RTL | Acceptance check | Status |
|---|---|---|---|---|---|
| Studio hub | Feature cards and status | Shared `StudioCard` / `StudioFeatureCard` with accent icon wells | Persian headings and counts | Open each sub-screen | Implemented |
| Subtitle Studio | Import, edit, validate, export, chapters, versions | Spatial cards, status pills, segmented controls | Persian editor labels, Persian counts, bidi-safe cues | Import SRT/VTT, edit, validate, export | Implemented |
| Auto subtitle panel | Language/model readiness and transcription | Spatial panel, truthful status | Persian copy; Vosk/Whisper tokens retained | Open panel; blocked states are explicit | Implemented |
| AI Model Center | Model catalog, install state, transcript insights | Spatial cards, status pills, progress | Persian labels; model ids and sizes localized | Install/uninstall a model; no fake AI claims | Partial (download needs network/device) |
| Transcript search / chapters | Lexical search, chapter list | Spatial cards and rows | Persian results, counts and empty state | Search a transcript; open a chapter | Implemented |
| Learning Mode | Flashcards and multiple-choice | Spatial cards, selectable rows | Persian questions/answers | Answer a question; feedback state | Implemented |
| Processing Queue | Transcription jobs and progress | Spatial cards, progress bars | Persian percentages and counts | Cancel a running job | Partial (requires ASR runtime) |
| Capability matrix | Truthful feature status list | Spatial cards, semantic status colors | Persian status labels and explanations | Open every status; no overclaim | Implemented |
| Analytics | Watch time, trends | Spatial stat tiles, chart card | Persian durations and dates | Open with and without history | Implemented |
| Backup | Export/import, restore summary | Spatial cards, dialogs, primary actions | Persian counts and errors | Export, import, restore | Partial (SAF/device) |
| Collections | Collections and selection | Spatial cards, selectable rows | Persian counts and empty state | Create collection, add videos | Implemented |
| Storage | Folder sizes, duplicates, integrity | Spatial cards, status pills | Persian sizes (Persian units), counts | Analyze storage, verify duplicates | Implemented |
| Health | Memory, cache, index summary | Spatial cards and status pills | Persian sizes and counts | Refresh health data | Implemented |
| Metadata | Local metadata editing | Spatial cards and inputs | Persian labels; filenames isolated | Save metadata | Implemented |
| Private Vault | Encrypted import/play/verify/export/delete | Spatial cards, accent primary action, semantic status | Persian copy, Persian sizes/dates, icon descriptions | Unlock gate, import, verify, delete | Partial (device vault playback) |
| App lock gate | Keyguard prompt and fallback | Ambient background, accent lock mark, spatial warning | Persian copy and accessibility labels | Secure/insecure device paths | Partial (device keyguard) |

## 4. Cross-cutting states

| Surface | Treatment | Persian / RTL | Status |
|---|---|---|---|
| Empty states | `OsEmptyState` with icon, title, message and real action | Persian, RTL | Implemented |
| Loading states | Skeleton blocks and progress indicators, no fake content | Persian progress copy | Implemented |
| Error states | Semantic `error` color, explicit message and retry | Persian | Implemented |
| Success states | Semantic `success` color and confirmation copy | Persian | Implemented |
| Dialogs | `OsDialogSurface` / `OsConfirmDialog` | Persian buttons and body | Implemented |
| Bottom sheets | `OsBottomSheet` with glass/scrim | Persian titles | Implemented |
| Notifications / feedback | In-app banners and status pills | Persian | Implemented |
| Accessibility | Persian content descriptions, 48 dp targets, focus rings | Persian | Implemented (TalkBack runtime check pending) |

## 5. Known gaps and unverified items

- No emulator and no `/dev/kvm` in this environment, so dark/light screenshots, TalkBack,
  font scaling and tablet layouts were not visually captured. Compilation, unit tests, lint
  and instrumentation compilation are the evidence here.
- Playback, vault decryption/playback, keyguard prompts, PiP and OEM audio effects remain
  device-dependent.
- The app pins Persian and RTL. Other locales are declared in `locales_config` but the
  current build has no translated resource set beyond Persian inline copy.
- The AURORA visual score is a design intention, not a measured number.
