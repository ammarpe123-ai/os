# OS P2-005 — Subtitle Center and Subtitle UX Specification

**Status:** UX specification committed and read-back verified. Interactive MagicPath implementation remains blocked by account external-agent API quota.  
**Date:** 2026-12-02  
**Branch:** redesign/phase-0-architecture  
**Design baseline:** OS minimal dark design system; Persian RTL; Android 8.0+; local-first/offline playback.

## 1. Product goals

The subtitle center must make ordinary subtitle tasks understandable to non-expert users while still exposing precise controls for advanced users. Subtitle operations must not interrupt or restart video playback unless a media-engine limitation makes that unavoidable; any such limitation must be explicit.

Separate three concepts throughout the product:
1. **Subtitle source:** embedded track, external file, or OS-generated AI subtitle.
2. **Subtitle presentation:** font, size, color, position, background and outline.
3. **Subtitle timing/content:** synchronization offset, cue text and cue timing.

Do not mix these concepts into one confusing settings screen.

## 2. Entry points

From the player:
- «زیرنویس» opens a compact track/source selector.
- «تنظیمات زیرنویس» opens presentation and timing controls.
- «افزودن زیرنویس» opens Android's system file picker for supported local subtitle files.
- «ویرایش زیرنویس» is available only when an editable subtitle document exists or the user explicitly creates one.
- «زیرنویس هوشمند» appears only when the AI feature is actually available for the current device/session.

From Settings:
- Global default subtitle appearance.
- Default language preference.
- Default synchronization behavior.
- Accessibility and readability preferences.

## 3. Subtitle source selector

The selector must distinguish:
- Embedded subtitles in the current media.
- External subtitle files associated with the media.
- AI-generated subtitle tracks, if generated.
- Disabled / no subtitle.

For every available track show only metadata that is actually known:
- Language or track label.
- Source type (embedded/external/AI).
- Forced/SDH/CC flags when supplied by media metadata.
- Selected state.

Rules:
- Preserve current playback position and play/pause state when changing tracks.
- A failed subtitle load must not stop video playback.
- If no track exists, provide «افزودن زیرنویس» and explain that no subtitle track is currently available.
- Do not invent language labels for tracks with missing metadata; use a neutral label such as «ترک زیرنویس ۱».
- Keep the selected track stable across orientation changes and player overlay dismissal.

## 4. Add external subtitle flow

- Use Android Storage Access Framework / system document picker.
- Request access only to the file the user chooses; do not request broad storage access solely to add a subtitle.
- Supported formats must be derived from actual parser support. Initial intended formats: SRT, WebVTT, ASS/SSA and supported text-based formats documented by the subtitle engine.
- Do not claim support for image-based formats unless implemented and tested.
- Validate file readability and parseability before applying.
- On parse failure, show a concise error and retain the current subtitle selection.
- Preserve the original file; never silently overwrite user files.
- Allow the user to associate the selected external subtitle with the current media when supported by the data model.
- Handle Unicode, Persian/Arabic shaping, bidirectional text and common legacy encodings carefully.

## 5. Presentation controls

Offer a live preview using representative Persian, Latin, numeric and mixed-direction sample text. The preview must not pretend to be the actual video if no video frame is present.

Controls:
- Text size with sensible presets and fine adjustment.
- Font family from a curated set of available/licensed fonts.
- Text color.
- Outline/stroke color and thickness.
- Background color and opacity.
- Optional subtitle panel/background.
- Horizontal alignment where format permits.
- Vertical position / safe-area offset.
- Line spacing and maximum line width where renderer permits.
- Reset to defaults.

Design:
- Basic controls first; advanced controls in a collapsible section.
- Every control updates preview immediately.
- Provide «بازنشانی» and a clear indication of whether settings are global defaults or current-media overrides.
- Persist settings only after the user changes them; do not unexpectedly alter embedded subtitle styling when the format mandates its own styles unless the user chooses override behavior.

## 6. Synchronization controls

Support precise timing offset for formats and playback paths where synchronization can be applied.

Requirements:
- Show signed offset clearly (e.g. +250 ms / −250 ms).
- Provide coarse and fine adjustment actions.
- Offer reset-to-zero.
- Clearly define sign semantics in Persian: positive means subtitle appears later; negative means subtitle appears earlier (or use the engine's opposite convention but translate it consistently and test it).
- Update preview/current cue timing where possible.
- Keep offset scoped to the current media by default; offer a deliberate global default only in settings.
- Avoid cumulative rounding drift.
- Preserve offset across rotation, track selection where applicable, and playback resume.
- For unsupported subtitle types or render paths, disable the control with an explanation rather than showing a fake functional slider.

Acceptance test: a known cue must move in the intended direction for both positive and negative offsets.

## 7. Subtitle editor

Editor availability depends on actual supported format and editing architecture. Do not present an editor for a read-only or unsupported source.

For editable text subtitle documents:
- Edit cue text.
- Adjust cue start/end times.
- Split or merge cues only when timing remains valid.
- Warn about overlapping, negative, zero-length or out-of-order cue intervals.
- Provide undo/redo.
- Preserve original until explicit save/export.
- Export to a new file by default; never overwrite silently.
- Validate exported document by parsing it again.
- Preserve encoding where possible and offer UTF-8 as the safe default.

Editor must distinguish source timestamps from display offset. Synchronization changes should not rewrite cue timestamps unless the user explicitly chooses an edit/export operation.

## 8. AI subtitle integration boundary

The AI subtitle workflow is a separate guided flow, not an ordinary subtitle setting:
1. Select source audio / media track.
2. Choose transcription language or automatic detection.
3. Choose output language / translation target.
4. Choose whether speaker labels are enabled.
5. Explain local processing availability and optional cloud processing before any cloud upload.
6. Show processing status and allow cancellation where safe.
7. Review transcript, translation, timing and uncertain segments.
8. Save generated subtitle as a separate track/file.

AI requirements already approved for OS remain:
- Local-first processing; cloud optional and clearly disclosed.
- Speech-to-text, language detection and translation.
- Speaker diarization within the current media only; never claim real-world identity recognition.
- Per-speaker labels and optional colors, with uncertainty preserved.
- Faithful transcription without automatic censorship or softening.
- Uncertain words/segments visibly marked.
- Original speech text and translated text selectable separately.
- No silent upload of private media.
- AI-generated output must not overwrite source media or existing subtitle files.

The normal subtitle center must remain useful when AI models are absent or unsupported.

## 9. Localization, accessibility and readability

- Correct Persian/Arabic glyph shaping and joining.
- Correct mixed RTL/LTR runs, punctuation, timestamps and speaker labels.
- Support Unicode normalization without altering intended text.
- Avoid clipping diacritics and tall glyphs.
- TalkBack labels must include current values and units where useful.
- Controls must work with large font settings and landscape layout.
- Do not rely on color alone to distinguish speakers or track states.
- Include a high-contrast presentation preset.
- Respect user font/display scaling where compatible with subtitle readability.

## 10. Persistence and data ownership

- Separate global defaults, per-media overrides, track selection and temporary preview state.
- Persist a setting only at its defined scope.
- Do not persist a transient preview as the user's final style.
- Keep external subtitle URI permissions only for user-selected documents and handle revoked grants.
- Retain source file integrity; all edits/export operations must be explicit.
- Avoid duplicate subtitle associations when the same file is selected again.

## 11. Error and recovery states

Required cases:
- No subtitle tracks.
- Unsupported file extension.
- File readable but malformed.
- Unsupported encoding / decode failure.
- Permission grant revoked.
- External file moved/deleted.
- Selected track unavailable after media change.
- Renderer cannot apply a chosen style.
- Synchronization unsupported for selected track.
- Export destination unavailable or write denied.

Each error must:
- Explain what failed in user language.
- Preserve current playback and prior valid subtitle selection.
- Offer a relevant next action.
- Avoid raw stack traces in the primary UI.

## 12. Acceptance criteria

- [ ] Embedded, external and AI-generated sources are visually distinguished.
- [ ] Track selection preserves playback position and state.
- [ ] External subtitle picker grants access only to the chosen document.
- [ ] Malformed subtitle files do not replace the currently working track.
- [ ] Persian/Arabic and mixed RTL/LTR text render correctly.
- [ ] Style preview updates immediately and is clearly a preview.
- [ ] Global defaults and per-media overrides remain distinct.
- [ ] Positive and negative synchronization offsets behave exactly as labelled.
- [ ] Offset does not accumulate rounding drift after repeated changes.
- [ ] Unsupported style/timing controls are disabled with explanation.
- [ ] Editor validates cue order, duration and overlaps.
- [ ] Export never silently overwrites the source.
- [ ] AI processing clearly discloses local versus cloud handling.
- [ ] Speaker labels do not imply real-world identity.
- [ ] No-AI devices retain full ordinary subtitle functionality.
- [ ] TalkBack, large text, landscape and high-contrast paths are reviewed.

## 13. Validation plan

- SRT, WebVTT, ASS/SSA and each additional format actually implemented.
- UTF-8, BOM, Persian legacy encodings and malformed byte sequences.
- Persian-only, Arabic-only, Latin-only and mixed-direction cues.
- Positive/negative offset known-cue tests.
- Multi-line, long cue, overlapping cue and zero-duration malformed cue cases.
- Embedded/external track switching while playing and paused.
- Rotation, app background/foreground and playback resume.
- File picker cancellation, revoked permission and unavailable destination.
- Low-end device rendering and large-font accessibility checks.

## 14. P2-005 delivery note

This specification is committed to the OS redesign branch and read back from GitHub for verification. The interactive MagicPath update remains blocked by the account's external-agent API quota. This is a UX/specification milestone only; it does not claim Android implementation, APK build, automated test execution or device validation.
