# OS P2-006 — Settings Center and Personalization UX Specification

**Status:** Specification committed; read-back verification pending. Interactive MagicPath implementation remains blocked by external-agent API quota.  
**Date:** 2026-12-02  
**Branch:** redesign/phase-0-architecture  
**Design baseline:** OS minimal dark design system; Persian RTL; Android 8.0+; local-first and offline playback.

## 1. Product goals

The Settings Center must expose the full useful configuration surface without overwhelming everyday users. Organize settings by user intent, not by internal Android or Media3 implementation details.

Principles:
- Common settings are immediately discoverable; advanced settings are progressively disclosed.
- Every setting has a clear label, concise explanation, current value and predictable effect.
- Defaults are safe and optimized for compatibility and battery/performance.
- Never display a setting as available if the current device or implementation cannot honor it.
- Changing a setting must not unexpectedly stop playback, reset progress or alter unrelated preferences.
- Settings must work offline. No account or network is required for core player configuration.

## 2. Settings landing page

Top area:
- Page title «تنظیمات»
- Search field «جست‌وجو در تنظیمات»
- Optional recently changed settings shortcut only if real change history is maintained.

Category cards/rows:
1. پخش و کنترل‌ها
2. تصویر و نمایش
3. صدا
4. زیرنویس
5. کتابخانه و اسکن
6. هوش مصنوعی
7. حریم خصوصی و داده‌ها
8. اعلان‌ها و رفتار برنامه
9. دربارهٔ OS

Each category displays a short explanatory subtitle and optional summary of the active non-default configuration. Do not expose a dense grid of tiny toggles.

## 3. Search and navigation behavior

- Search by Persian and common English synonyms where practical (e.g. «سرعت / speed», «زیرنویس / subtitle»).
- Results deep-link to the exact setting.
- Highlight the matched setting label and category.
- Back returns to the previous settings location, not always the landing page.
- Search with no results offers spelling/keyword suggestions without inventing options.
- Preserve scroll position when returning from a detail screen.

## 4. Playback and controls settings

Group:
- Default playback speed (1× by default).
- Double-tap seek interval (10 seconds by default; offer common presets).
- Gesture controls master switch.
- Brightness gesture enable/disable.
- Volume gesture enable/disable.
- Horizontal seek gesture enable/disable, only if implemented.
- Long-press speed boost, disabled by default until proven reliable.
- Touch lock behavior.
- Auto-hide control overlay timing.
- Resume playback position (enabled by default).
- Ask before resuming very old sessions (optional, if supported).
- Queue end behavior (stop by default; no surprise loop).
- Background playback behavior, only if supported and clearly explained.

Every gesture setting includes a short interactive or static explanation. Gesture zones and system edge navigation must not conflict.

## 5. Video and display settings

Group:
- Default resize mode: Fit by default.
- Available modes: Fit, Fill, Zoom, Stretch (Stretch must be clearly identified as distortion).
- Orientation behavior: follow system by default; optional portrait/landscape/sensor lock only where supported.
- Screen rotation handling.
- Keep screen on during active playback (enabled by default while video is actively playing; paused behavior separately defined).
- Brightness behavior: system brightness versus temporary in-player adjustment.
- Control overlay animation and reduced-motion option.
- Full-screen behavior and system-bar interaction.
- Hardware/software decoder preferences only if both paths are actually implemented and validated; default automatic.
- HDR/color options only when device and renderer capability is known.

Do not expose unsupported resolution, frame interpolation, HDR or decoder switches as cosmetic toggles.

## 6. Audio settings

Group:
- Preferred audio track language (optional).
- Audio output / channel behavior only where supported.
- Audio passthrough only when verified on the device and output route.
- Audio boost / volume amplification only if implemented, with clipping/distortion warning and safe default off.
- Audio focus behavior for interruptions.
- Playback speed pitch handling, if supported.
- Background audio behavior, only if supported.

Default behavior follows Android audio focus and device capabilities. Never promise a specific codec or output mode solely because the setting appears in UI.

## 7. Subtitle settings

Group:
- Default subtitle language preference.
- Default subtitle enabled/disabled.
- Text size, font, color, outline, background and position.
- Default synchronization offset (zero).
- Per-media override behavior.
- Subtitle encoding fallback preference where meaningful.
- High-contrast preset.
- Reset subtitle appearance.
- AI subtitle entry point, shown only when supported.

Link to the full Subtitle Center rather than duplicating every advanced editor control.

## 8. Library and scanning settings

Group:
- Included folders / SAF folder access management.
- Excluded folders.
- Rescan library.
- Automatic scan behavior and its battery implications.
- Include hidden files only if a well-defined, privacy-conscious implementation exists.
- Sort default and list/grid default.
- Thumbnail generation and cache management.
- Duplicate detection behavior.
- Storage usage summary.

Rules:
- Never promise complete device coverage; explain that the library reflects accessible sources.
- Do not delete media or user subtitle files when clearing OS cache.
- A cache clear must state exactly what is removed and what is retained.
- Folder access must be user-granted and revocable.

## 9. AI settings

Clearly separate local processing and optional cloud services.

Group:
- Local AI availability/model status.
- Download/manage local models only when supported.
- Model storage usage.
- Automatic language detection.
- Preferred transcription language.
- Translation target language.
- Speaker labels / diarization toggle.
- Preserve uncertainty markers.
- Local-first processing preference.
- Cloud processing opt-in with explicit disclosure and confirmation.
- Delete generated AI artifacts and processing history.
- Processing quality/performance preset only when multiple validated profiles exist.

Privacy rules:
- Never upload media silently.
- Before cloud processing, identify what data leaves the device and why.
- Show a clear confirmation and a cancel route.
- Do not send private media to a service merely because the user enabled AI subtitles globally.
- Local-only mode must never silently fall back to cloud.

## 10. Privacy and data settings

Group:
- Local playback history enabled/disabled.
- Clear playback history.
- Clear search history, if search history is actually stored.
- Clear thumbnail/cache data.
- Manage generated subtitle files and AI artifacts.
- Export user settings where supported.
- Reset settings to defaults.

Every destructive action requires a confirmation describing exact consequences. Reset settings must not delete media, source subtitles, or generated files unless the user separately selects those files for deletion.

## 11. Notifications and app behavior

- Scan completion notification, if background scanning is implemented.
- AI processing notification, if background processing is implemented.
- Notification visibility controls.
- Startup behavior and default landing destination, if supported.
- Language selection: system default initially; manual selection only if the app ships supported translations.
- Theme: system default, dark and light only if both themes are fully implemented and reviewed.
- Reduce motion and accessibility shortcuts.

Do not add notification permission prompts until the user invokes a feature that needs notifications, where Android version policy permits contextual prompting.

## 12. About and diagnostics

Show:
- App name and installed version.
- Build/version code.
- Open-source licenses and third-party notices.
- Privacy policy / support route only when real destinations exist.
- Diagnostics export with user review and explicit share action.
- No account/login requirement for offline playback.

Diagnostics must exclude media contents, subtitle text and personal file paths by default unless the user explicitly includes them after a clear warning.

## 13. Reset and destructive-action design

Reset categories separately:
- Reset current category.
- Reset all app settings.
- Clear history.
- Clear cache.
- Delete generated AI files (only files owned/managed by OS and clearly listed).

Before confirmation:
- Explain what will be deleted or reset.
- Explain what remains untouched.
- Require explicit confirmation.
- Provide cancel as the safe default.
- Never use ambiguous labels such as «پاک‌سازی همه‌چیز».

## 14. Persistence and architecture contract

- Settings are typed, validated and versioned.
- Distinguish global preferences from per-media overrides and transient player state.
- Persist changes atomically.
- Handle app upgrades with explicit migration/defaulting behavior.
- Invalid or obsolete values fall back safely and produce diagnostics.
- Avoid blocking the main thread for persistence.
- Avoid writing settings repeatedly for every playback progress tick.
- UI observes settings state reactively and does not maintain conflicting duplicate copies.
- Defaults are centralized; do not scatter magic values through UI and player code.

## 15. Accessibility and localization

- RTL layout and mixed Persian/English labels must remain readable.
- Every switch exposes checked state and purpose to TalkBack.
- Sliders expose current value and unit.
- Touch targets meet Android accessibility guidance.
- Keyboard/remote focus order is logical.
- Large text must not clip controls or confirmation dialogs.
- Search accepts Persian characters and common alternate spellings.
- Avoid color-only status indication.

## 16. Acceptance criteria

- [ ] Settings landing page contains the nine defined categories.
- [ ] Search finds settings by Persian label and common English synonym.
- [ ] Search result navigates to the exact setting and back preserves context.
- [ ] Unsupported settings are not shown as active controls.
- [ ] Default playback settings are safe and documented.
- [ ] Fit is the default resize mode; Stretch is clearly marked as distortion.
- [ ] Gesture controls can be configured independently.
- [ ] Subtitle defaults and per-media overrides remain distinct.
- [ ] Library settings never imply access to inaccessible locations.
- [ ] Cache clearing does not delete media or user subtitle files.
- [ ] Local AI mode never silently falls back to cloud.
- [ ] Cloud processing requires explicit informed consent.
- [ ] Destructive actions explain exact effects and require confirmation.
- [ ] Diagnostics exclude private content and paths by default.
- [ ] Settings migrations preserve valid preferences across upgrades.
- [ ] RTL, TalkBack, large text, keyboard focus and landscape are reviewed.

## 17. Validation plan

- Search with Persian labels, English synonyms, partial words and no-result queries.
- Toggle and slider persistence across app restart.
- Upgrade migration from a previous settings schema.
- Invalid/corrupted stored preference fallback.
- Per-media override versus global default precedence.
- Reset category versus reset all behavior.
- Cache clearing with existing media and external subtitles.
- Cloud AI consent and local-only fallback prohibition.
- TalkBack, large font, RTL and landscape.
- Low-end device settings screen responsiveness.

## 18. P2-006 delivery note

This specification defines the settings experience and implementation contracts. The interactive MagicPath update is blocked by the connected account's external-agent API quota. This milestone does not claim that Android settings screens, persistence, APK build, automated tests or device validation are complete.
