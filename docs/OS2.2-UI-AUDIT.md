# OS 2.2 — App-wide UI Audit (Mission A input)

**Branch:** `openhands/os-2.2-premium-ux-ai-model-center-20261214`
**Base:** `openhands/os-2.1-ui-redesign-20261214` @ `69426ed`
**Scope:** read-only audit of every screen/route in `:app`, the OS design system and the
Vosk/STT path. This document records what exists before the 2.2 changes; the shipped
behaviour and verification are recorded in `OS2.2-PREMIUM-UX-AI-MODEL-CENTER.md`.

## 1. Routes and screens inspected

| Route | File | Structure found | Scroll burden |
|---|---|---|---|
| App shell | `ui/OsAppShell.kt`, `ui/OsNavigation.kt` | 4 primary tabs + More sheet; NavigationRail ≥600 dp | OK, but large screens stretch full width |
| Home | `ui/HomeScreen.kt` | 768 lines: header, 16:9 hero, quick actions, stat tiles, continue watching, smart collections, recently added, folders, footer | Long single column; many stacked cards |
| Library | `ui/LibraryScreen.kt` | Search, filter chips, sort menu, grid/list, multi-select | Reasonable, search/sort above content |
| Folders | `ui/FoldersScreen.kt` | Folder list + detail | Reasonable |
| Playlists | `ui/PlaylistsScreen.kt` | Playlist list + editor | Reasonable |
| History | `ui/HistoryScreen.kt` | List with resume/remove | Reasonable |
| Settings | `ui/SettingsScreen.kt` | Long settings column | Long but settings are expected to scroll |
| Player | `ui/PlayerScreen.kt` | 16:9 video, **tab strip below video**, then a scrolling card stack per tab (playback, tracks, subtitles, audio, details) | Controls require scrolling; not video-first |
| Studio hub | `ui/studio/StudioScreen.kt` | 8 stacked two-card rows + deferred section | Very long; tool discovery requires scrolling |
| AI Studio | `ui/studio/AiStudioScreen.kt` | Video picker, STT card, translation card, model manager, catalog (manual download), privacy | Long; model install is browser + file picker only |
| Subtitle Studio | `ui/studio/SubtitleStudioScreen.kt` | Video picker, timing, editor, list, export | No automatic-subtitle entry point |
| Metadata / Collections / Storage / Analytics / Backup / Health / Search / Chapters | `ui/studio/*.kt` | Focused single-purpose pages | Acceptable |

## 2. User feedback mapped to causes

1. **"OS feels like a long website."** Home and Studio are single-column stacks of large
   cards; the Player puts every control in a scrolling tab body below the video. There is no
   adaptive multi-column use on tablets and no content max-width on large screens.
2. **"Controls/features stacked vertically, too much scrolling."** Player tabs
   (`پخش/ترک‌ها/زیرنویس/صدا/جزئیات`) each render a full card stack; core actions (play, seek,
   speed, tracks) are below the fold. Studio hub spreads 10 tools over ~8 rows.
3. **"Navigation and important controls must not require scrolling."** Bottom navigation is
   already pinned; but primary Studio tools and player controls are not.

Scroll is still needed for genuinely long content (settings, subtitle cue lists, library
grids). 2.2 keeps it there and removes it from navigation and primary controls.

## 3. Design-system gaps

- Tokens exist for color/typography/shape/spacing/motion (`OsTheme.kt`,
  `OsLayoutMetrics.kt`, `OsMotion.kt`) but there is **no shared elevation scale**, no
  component-state tokens, and no content max-width for wide screens.
- `OsDimens` exposes flat constants; density-aware helpers exist but are inconsistently
  used.
- Large screens use a rail but content stretches edge-to-edge (web-page feel).

## 4. RTL / bidi / accessibility

- App is RTL with inline Persian strings; `OsBidiText` isolates LTR technical runs. Good.
- Touch targets use `OsLayoutMetrics.MIN_TOUCH_TARGET_DP` in most interactive rows.
- Player auto-hiding controls do not exist yet, so there is no reduced-motion/lifecycle
  policy for transient chrome.

## 5. Vosk / automatic-subtitle path (Mission B input)

- Bundled runtime: Vosk `0.3.75` (`com.alphacephei:vosk-android`), native libs limited to
  `arm64-v8a` + `armeabi-v7a`. Real `VoskSpeechToTextProvider` exists and is used by a
  foreground `TranscriptionService` with checkpoints and cancel/resume.
- Catalog (`studio/ModelCatalog.kt`) already lists **official** Vosk small EN (`0.15`) and
  FA (`0.42`) ZIP URLs with archive/installed sizes and Apache-2.0 license.
- **Gap:** there is no in-app download. `AiStudioScreen` only opens the browser (`منبع`) and
  asks the user to re-import the ZIP via the document picker. A normal user cannot easily
  reach automatic subtitles.
- **Gap:** Subtitle Studio has no "create automatic subtitles" entry point; only the AI
  screen can start transcription.
- Safe extraction (`VoskModelArchive`) already rejects path traversal, bounds entry count
  and size, and validates `am/final.mdl`, `conf/model.conf` and `graph/*.fst`.
- Translation has **no real engine** (`LocalAiProviders.translation()` returns null) and the
  UI already states this; 2.2 must not present translation as working.

## 6. Constraints preserved in 2.2

- `com.path.player`, `minSdk 26`, backup schema, storage layout, playback engine, Media3
  session, subtitle rendering and existing user data are unchanged.
- No new heavy dependency; model download uses `HttpURLConnection` (platform) and the
  existing Vosk extractor.
- Offline-first, zero-cost, no API keys or cloud uploads.

## 7. 2.2 direction

- Shared token layer (spacing/elevation/state/content width) and a centred, max-width
  content frame on large screens.
- Home becomes a compact dashboard: continue watching + quick actions + active processing +
  recent media, not an endless page.
- Player becomes video-first with transient overlay controls and contextual bottom sheets
  for speed, tracks, subtitles, audio and details.
- Studio becomes a focused tool hub with independent routes for Subtitle Studio, AI Model
  Center, Transcript Editor and Processing Queue.
- AI Model Center gains a real, opt-in, app-managed one-tap Vosk download with progress,
  cancel, retry, safe extraction, structure validation, activation and removal.
- Subtitle Studio gains "create automatic subtitles" that installs a missing model in one
  tap and then resumes transcription for the same selected video.
