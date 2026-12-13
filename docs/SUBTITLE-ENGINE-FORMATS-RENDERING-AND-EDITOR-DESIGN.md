# OS Subtitle Engine: Formats, Rendering, Synchronization & Editor Design

**Document ID:** OS-P0-008  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed architecture baseline — requires product-owner approval  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Purpose and scope

This document defines the non-AI subtitle system for OS: loading embedded and external subtitles, format detection and parsing, character-encoding handling, track selection, rendering, style controls, synchronization, editing, import/export, persistence, error recovery and test strategy.

It is a design contract, not an implementation. It does not claim that any parser, renderer, editor, format or codec has been integrated or tested on a device.

The system must work independently of AI. A user must be able to watch a local video with embedded or external subtitles, choose tracks, adjust timing and appearance, and continue playback with network disabled and AI unavailable.

Related documents:
- OS-P0-001/002: product requirements and MX feature parity.
- OS-P0-003: modular architecture and dependency contracts.
- OS-P0-004: domain data model and persistence strategy.
- OS-P0-005: playback lifecycle and MediaSession state machine.
- OS-P0-007: AI subtitle pipeline and model runtime architecture.

## 2. Binding product requirements

- Embedded and external subtitle tracks are first-class.
- SRT and WebVTT are required baseline text formats.
- ASS/SSA support is a planned professional capability; compatibility and style fidelity must be measured and disclosed.
- Embedded image-based subtitles are distinct from text subtitles and require a separate rendering/decoder capability assessment.
- Multiple subtitle tracks/files can be selected; switching should not restart playback where the platform permits.
- Subtitle delay adjustment is required, with fine-grained control and per-video persistence.
- User controls include size, font, color, outline, shadow, background and position.
- Encoding, Unicode, Persian/Arabic RTL and mixed-script text must be robust.
- Subtitle editing must not modify the source video or original imported subtitle.
- SRT and VTT export are the minimum export formats.
- Original subtitles, AI transcript, translated subtitle and user-edited version remain distinct assets.
- AI functionality is not required for ordinary subtitle loading, display, timing or editing.
- Network subtitle downloads are not assumed and are outside this design unless separately approved.

## 3. User journeys and interaction model

### 3.1 Basic viewing

1. User opens a local video.
2. OS discovers available embedded tracks and authorized external subtitle candidates.
3. Player starts without blocking on optional subtitle discovery.
4. If one unambiguous default subtitle is available under the user's preferences, OS may select it; otherwise playback starts without subtitle and offers a clear track picker.
5. User opens subtitle controls, selects a track/file and adjusts style or delay.
6. Selection and applicable preferences persist according to explicit settings.
7. Playback continues without losing position, audio track, orientation or player state.

Do not silently choose an arbitrary language when multiple plausible tracks exist. Track labels must distinguish embedded/external, language, forced/default flags where known, and format. Unknown metadata must be displayed as unknown, not fabricated.

### 3.2 External subtitle association

Provide:
- **Choose subtitle file** using Android Storage Access Framework (SAF).
- **Open subtitle for this video** from a user-authorized document provider.
- Optional automatic candidate discovery only within already authorized locations and according to transparent matching rules.
- A visible association state: linked, unavailable, permission revoked, parse failed or mismatched.
- Manual unlink/replace without deleting the user's original file.

Do not recursively scan arbitrary storage paths or bypass scoped storage. Never assume that a same-named subtitle belongs to a video without a confidence/rule check. Automatic matching is a suggestion; the user can override it.

### 3.3 Editing flow

1. User selects **Edit a copy**.
2. OS creates an app-owned editable document derived from the source; original remains unchanged.
3. User edits cue text, timing, ordering, line breaks and supported style properties.
4. Validation identifies invalid timing, overlap or readability warnings without silently rewriting content.
5. User saves the in-app copy or exports a new file.
6. Export destination is selected via SAF; overwrite requires explicit confirmation.

## 4. Architecture and module ownership

| Module | Responsibility | Prohibited dependency |
|---|---|---|
| `:core:subtitle-api` | Subtitle domain types, parser/renderer/editor/export contracts, format capabilities and typed errors | Android UI, Media3 concrete classes, parser libraries |
| `:data:subtitle` | Format detection, parsing, encoding detection, cue normalization, style mapping, synchronization transforms, export and repository implementations | Feature UI and AI model SDKs |
| `:platform:subtitle-renderer` | Platform/Media3 text and bitmap subtitle rendering adapters, renderer capability probes | Persistence and editor business rules |
| `:feature:subtitles` | Track picker, styling, timing controls, editor, import/export UI and accessibility | Parser implementation details |
| `:core:playback-api` | Track selection and playback events via stable track identifiers | Subtitle parser internals |
| `:data:database` | Durable mapping of SubtitleDocument, SubtitleCue and preference records | Direct writes from UI |
| `:feature:ai-subtitles` | AI output review and generation | Ownership of ordinary subtitle parsing/rendering |

The playback capability owns active track selection and renderer lifecycle. The subtitle capability owns subtitle documents, cues, format parsing and editing. A feature must not access Media3 concrete internals or parser-library objects directly.

## 5. Domain model and document lifecycle

Use OS-P0-004 as the canonical persistence baseline.

### 5.1 SubtitleDocument

Required logical fields:
- stable SubtitleDocumentId;
- associated VideoId, when association is known;
- origin: EMBEDDED, EXTERNAL_FILE, IMPORTED, AI_GENERATED or USER_CREATED;
- format: SRT, VTT, ASS, SSA, IMAGE_BASED or OTHER_SUPPORTED;
- source reference kind: embedded track reference, external document reference or app-private file;
- source display name and language tag, if known;
- encoding decision and detection confidence where applicable;
- track identifier for embedded tracks;
- default/forced flags and descriptive metadata where available;
- parser/format version and document revision;
- read-only/editable state;
- parent/source document relationship for derived copies;
- availability and permission status.

An external document reference is not ownership of the user's file. The app must not rename, move, overwrite or delete it as a side effect of parsing or editing.

### 5.2 SubtitleCue

Logical fields:
- stable CueId and SubtitleDocumentId;
- source order/index;
- start and end timestamps in a well-defined media timeline unit;
- text payload, preserving line breaks and Unicode;
- optional region/position/alignment data;
- optional style reference/payload with schema version;
- optional speaker label and uncertainty metadata for AI-derived cues;
- source format metadata needed for loss-minimizing round-trip.

Do not collapse ASS/SSA positioning, style or karaoke data into plain text if doing so would make editing or rendering destructive. Keep a format-specific extension payload behind a versioned representation where necessary.

### 5.3 Derived document relationship

- Imported/embedded originals are read-only by default.
- Editing creates a separate USER_CREATED document with parent/source reference.
- AI transcript and translated output remain distinct documents under OS-P0-007.
- Export creates a new file or explicit user-confirmed replacement of an app-owned export; it does not overwrite the source media or original imported subtitle.
- Deleting an app-owned derivative must not delete its source.
- If an external file becomes unavailable, preserve its document metadata and report that the source must be relinked.

## 6. Format support policy

### 6.1 SRT — baseline P0

Required behavior:
- parse numbered and unnumbered cue blocks where practical;
- accept common timestamp forms with comma or dot millisecond separator where valid;
- preserve multi-line cue text;
- tolerate blank-line variations;
- handle UTF-8 and supported legacy encodings through explicit detection/fallback;
- report malformed blocks and continue when recovery is safe;
- export valid UTF-8 SRT with deterministic cue order and normalized timestamps.

SRT has limited standardized styling. Do not invent support for arbitrary inline tags. Recognize only explicitly supported markup and preserve unknown text safely rather than stripping it silently.

### 6.2 WebVTT — baseline P0

Required behavior:
- parse WEBVTT header and cue timing;
- support cue identifiers, cue settings and multi-line payloads;
- recognize NOTE, STYLE and REGION blocks according to the supported subset;
- handle timestamps with optional hours as permitted by the format;
- support documented inline cue markup and voice/class annotations to the extent renderer supports them;
- export valid UTF-8 VTT and preserve supported cue settings.

Unsupported or malformed constructs must be surfaced as warnings where they affect fidelity. Do not silently misinterpret VTT as SRT.

### 6.3 ASS/SSA — planned professional capability P1

ASS/SSA can contain script metadata, styles, margins, alignment, positioning, layers, effects, override tags, karaoke timing and vector drawing commands. A plain-text-only parser is not sufficient to claim meaningful ASS/SSA support.

Architecture must:
- parse Script Info, V4/V4+ Styles and Events sections with bounded input;
- preserve style names, font, size, colors, outline, shadow, margins, alignment and relevant metadata;
- support a documented safe subset of override tags;
- preserve unsupported tags in source representation and report rendering degradation;
- support layer/order and overlapping dialogue events where feasible;
- treat karaoke and advanced drawing/effect features as separate capability flags;
- avoid evaluating script-like or executable content; ASS is parsed as data only;
- provide a renderer capability matrix and fixture-based fidelity report.

If the renderer cannot faithfully display a feature, OS must not claim full compatibility. The original source remains intact even when the displayed representation is simplified.

### 6.4 Embedded image-based subtitles

Image-based tracks (for example bitmap subtitle streams in supported containers) are not text files. They require decoder/renderer support from the media pipeline.

Rules:
- detect and label bitmap/image subtitle tracks separately from text tracks;
- render only when the underlying Media3/platform decoder supports the track on the target device;
- do not promise universal bitmap subtitle support across containers, codecs or Android devices;
- do not pass bitmap tracks through a text parser;
- OCR is a separate optional feature and remains outside baseline P0 unless separately approved;
- if unsupported, explain the limitation and keep video playback functional.

### 6.5 Format capability matrix

| Format | Load/display | Edit in OS | Export | Release priority |
|---|---|---|---|---|
| SRT | Required | Create/edit copy | Required | P0 |
| WebVTT | Required | Create/edit copy | Required | P0 |
| ASS | Planned, subset disclosed | Safe subset only initially | Later after fidelity validation | P1 |
| SSA | Planned, subset disclosed | Safe subset only initially | Later after fidelity validation | P1 |
| Embedded text tracks | Required where decoder exposes them | Copy to editable document where supported | SRT/VTT if conversion is loss-acceptable | P0 |
| Embedded bitmap tracks | Device/decoder dependent | Not directly | Not in baseline | Capability-gated |
| Other formats | Explicit capability registry | Only if supported | Only if supported | Research/decision |

## 7. Format detection and parser pipeline

### 7.1 Detection order

1. For embedded tracks, trust the media container/decoder's declared track type and MIME/format metadata where reliable.
2. For external files, use a bounded content sniff (BOM, signatures, header/section markers and structural patterns).
3. Use file extension as a hint only, never sole proof.
4. If detection remains ambiguous, ask the user or show a safe unsupported/unknown state.
5. Do not attempt every parser repeatedly against arbitrary large or malformed input.

### 7.2 Parser stages

- validate source access and maximum input size;
- inspect BOM and byte patterns;
- choose encoding candidate;
- decode with explicit error policy;
- identify format and version;
- parse into normalized cues plus preserved format metadata;
- validate timestamps, cue order and supported feature subset;
- produce structured warnings and recoverable errors;
- persist metadata/cues transactionally.

Parser output should contain document metadata, normalized cues, source-format extensions, warnings, detected encoding, detection evidence and parser version.

### 7.3 Malformed input and resource limits

- Bound maximum file bytes, cue count, line length, nesting/override complexity and parsing time.
- Reject integer overflow, invalid timestamp arithmetic and pathological input.
- Avoid unbounded regex/backtracking on untrusted subtitle files.
- Parse off the main thread.
- A recoverable malformed cue must not corrupt other valid cues.
- If safe recovery is impossible, fail with a typed error and preserve source file.
- Never allocate memory proportional to an untrusted declared size without checking available resources.
- Do not render untrusted subtitle markup as arbitrary HTML or executable content.

## 8. Character encoding, Unicode and RTL

### 8.1 Encoding detection policy

Support UTF-8 as the preferred internal and export encoding. Detect BOMs where present. Legacy encodings may be supported only through a documented, tested candidate list.

Potential candidates depend on locale and content and may include UTF-16 LE/BE and selected Windows code pages. Detection must not blindly assume the device language equals subtitle encoding.

If confidence is low:
- show a preview with a small set of plausible encodings;
- allow the user to choose encoding;
- permit reopening/re-decoding without modifying the source;
- remember the choice for that document/provider only when appropriate.

Never silently replace undecodable bytes with invisible loss and then overwrite the original. Preserve original bytes/reference for external files. For imported app-owned content, preserve the original source representation or a reversible copy until conversion is accepted.

### 8.2 Unicode correctness

- Normalize only for comparison/search where safe; preserve display text and original code-point sequence unless a specific format requires transformation.
- Handle combining marks, emoji, supplementary characters, variation selectors and zero-width joiners.
- Avoid truncating by UTF-16 code unit; UI truncation must respect grapheme clusters.
- Preserve newline semantics.
- Do not strip directional marks indiscriminately.
- Use locale-aware font fallback; missing glyphs must not crash rendering.

### 8.3 Persian/Arabic RTL

Required tests and rendering behavior:
- correct paragraph direction for RTL text;
- mixed RTL/LTR text with Latin names, numbers, URLs and punctuation;
- correct shaping and joining of Persian/Arabic letters;
- stable placement of parentheses, brackets, colon, comma, question marks and quotation marks;
- mixed speaker labels and timestamps;
- multi-line subtitle blocks with independently detected paragraph direction;
- user-selectable text alignment where appropriate;
- no reversed glyph order caused by manual string reversal.

Use Android text layout/Bidi facilities or a proven renderer that correctly handles Unicode Bidirectional Algorithm and shaping. Never reverse strings manually. Validate on Android API 26 and newer supported versions with real fonts and devices.

## 9. Subtitle renderer architecture

### 9.1 Renderer adapter

Define a renderer-neutral cue/style model and a platform adapter. Media3/platform text output may be used where it meets required behavior, but the app must not leak concrete renderer classes into feature/domain contracts.

The renderer must:
- render timed text on the video surface with correct media timeline;
- support multiple lines, alignment and safe placement;
- honor selected style preferences for formats that allow user overrides;
- preserve ASS/SSA authored styles by default unless the user chooses override mode;
- render bitmap tracks only through supported decoder capability;
- update style/position without unnecessary player recreation;
- remain synchronized through seek, pause, speed changes, track switches and orientation changes;
- respect window insets and system bars without clipping controls or captions;
- support accessibility font scaling where feasible without obscuring essential controls.

### 9.2 Style precedence

Define deterministic precedence:
1. user accessibility overrides (if enabled);
2. explicit user custom style override;
3. format-authored style (ASS/SSA/VTT where supported);
4. OS default style;
5. platform fallback.

User must be able to choose **Use subtitle's original style** or **Use OS custom style** when format styles exist. Accessibility settings may override authored style when the user explicitly enables them.

### 9.3 User style controls

Required baseline controls:
- text size with preview;
- font family from safe installed/system font choices;
- text color;
- outline/stroke color and width;
- shadow color/strength/offset;
- background color and opacity;
- horizontal alignment and vertical position within safe bounds;
- line spacing where supported;
- reset to defaults;
- accessibility-friendly high-contrast preset.

Avoid offering controls that the active renderer cannot honor. Show unavailable controls as disabled with an explanation, rather than pretending changes apply.

### 9.4 Safe placement and layout

- Keep subtitles inside a safe display region and avoid cutouts/system UI.
- Support bottom, top and user-adjusted vertical placement within safe bounds.
- Prevent text from covering player controls when controls are visible, where practical.
- Account for landscape, portrait, split-screen and changing aspect ratios.
- Use measured text layout rather than fixed pixel widths.
- Handle long lines with natural wrapping; do not clip the final line.
- Keep speaker labels visually distinct but not dependent on color alone.
- Support RTL and LTR per cue/document.
- For overlapping speakers, preserve distinct cue timing/placement where renderer supports it; otherwise expose a clear limitation.

## 10. Synchronization and timing

### 10.1 Time model

- Store cue times in a single documented monotonic media-time unit (recommended microseconds or milliseconds with explicit conversion boundaries).
- Convert format-specific timestamps at parser/export boundaries.
- Keep source media timeline, audio track offset and subtitle delay as separate values.
- Never mutate stored source cue timestamps merely because a user adjusts global delay.
- Avoid floating-point accumulation for repeated timing edits; use integer time units.
- Clamp only when a known duration makes clamping safe; do not invent duration.

### 10.2 Delay controls

Provide:
- fine-grained decrease/increase controls;
- quick coarse adjustment;
- current delay display with sign and units;
- reset to zero;
- persistence scoped by VideoId + SubtitleDocumentId, with optional user preference for a default;
- preview/undo of adjustment.

Delay applies as a rendering transform:
`renderTime = mediaTime + documentOffset + userDelay`

Document offset represents known source/track timeline offset; userDelay is the user's correction. Keep them separate so the user can reset their correction without destroying metadata.

The exact step sizes and gesture mapping require UX validation; do not hard-code an arbitrary single step for every device. Avoid delay overflow and negative-time bugs.

### 10.3 Playback state transitions

- Pause/resume must freeze/restart subtitle presentation in lockstep with playback.
- Seek must immediately resolve active cues at the new media time.
- Playback speed changes must follow media time, not wall-clock timers.
- Track switching must cancel stale render callbacks and activate the new document/track generation.
- Orientation/window-size changes re-layout without shifting cue timestamps.
- Player generation/session tokens from OS-P0-005 prevent callbacks from a previous media item from updating the current subtitle.
- Subtitle parsing/loading must not block seek or decoder startup.

## 11. Track discovery, selection and matching

### 11.1 Embedded tracks

Use playback track metadata and stable session-scoped identifiers. Track identifiers may change across player preparation, so persist user preference using stable descriptive metadata where possible (language, role, label, codec/format and stream characteristics), then resolve to the current session's track.

Show:
- language tag/name where known;
- display label/title;
- embedded/external origin;
- text/bitmap type;
- default/forced flags if exposed;
- selected/disabled state;
- capability warnings.

Do not claim a track is selectable when the decoder reports it unsupported.

### 11.2 External track association

Automatic candidate matching may use:
- same parent folder where already authorized;
- normalized basename match;
- recognized language suffix;
- explicit user association;
- optional conservative duration/content metadata where available.

Do not use a loose substring match as an automatic final selection. If multiple candidates match, ask the user. If only a weak candidate exists, suggest it but do not silently activate it.

For removable storage or revoked SAF grants, mark the source unavailable and preserve document/history metadata. Ask the user to relink through SAF; do not silently substitute a different file with the same name.

### 11.3 Selection policy

- User's explicit selection outranks default/forced flags.
- If no explicit preference exists, respect a valid forced/default track according to user settings.
- Default subtitle language preference is a hint, not proof of correct language metadata.
- Allow subtitles Off.
- Keep audio and subtitle selection independent.
- Track switch should not restart playback where supported; if a platform limitation requires a reprepare, preserve playback position and state.

## 12. Editing model

### 12.1 Supported editor scope

P0 editor foundation:
- create an editable copy of an SRT/VTT or supported embedded text subtitle;
- edit cue text and line breaks;
- adjust start/end time;
- insert/delete/reorder cues;
- split/merge cues with explicit user action;
- undo/redo for editing operations;
- validate and preview changes against playback;
- save as app-owned document and export SRT/VTT.

P1:
- ASS/SSA style-aware editing for supported subset;
- per-cue positioning/style editing;
- advanced karaoke/effect editing only if a robust representation and renderer are validated.

### 12.2 Edit safety

- Original external file remains read-only unless user explicitly exports a replacement and confirms overwrite.
- Embedded subtitle track is never rewritten into the video.
- Each save is transactional; interrupted save leaves last valid revision intact.
- Undo/redo must not mutate source document.
- Autosave only to app-owned draft storage; expose draft state.
- Conflict handling: if external source changes after import, preserve user's edited copy and show source-changed status rather than overwriting either.
- Validate cue timing and document structure before export.

### 12.3 Validation warnings

Examples:
- end before/equal to start;
- negative timestamp;
- cues out of order;
- suspicious overlap;
- excessive reading speed;
- too many lines or long line;
- unsupported style tag;
- missing font/glyph;
- cue outside known media duration.

Warnings should distinguish hard errors (cannot export valid format) from soft readability suggestions. Do not silently “fix” user text or timing.

## 13. Import, export and file handling

### 13.1 Import

- Use SAF document picker for user-selected external files.
- Request only required read access; persist URI permission when the provider supports it and user has selected the document.
- Copy to app-private storage only when needed for editing/robust access and with clear ownership; otherwise retain a document reference.
- Validate file size and content before parsing.
- Show detected format/encoding and preview before association when ambiguous.
- Do not fetch subtitle files from network automatically.

### 13.2 Export

P0 export:
- SRT and WebVTT;
- UTF-8 encoding;
- deterministic cue ordering;
- correct timestamp formatting and escaping;
- stable newline handling;
- atomic app-private temporary write followed by SAF output stream;
- verify write completion and report errors;
- reopen/parse exported output in round-trip tests.

Export options:
- document title/file name;
- target format;
- include/exclude speaker labels where applicable;
- preserve or flatten style according to format capability, with explicit warning for lossy conversion;
- output encoding (UTF-8 baseline; legacy encoding only if explicitly supported and user-selected).

Do not claim that SRT can preserve all ASS/SSA styling. When converting rich formats to SRT/VTT, explain that advanced styling/positioning/effects may be lost.

### 13.3 File names and safety

- Sanitize generated file names against path traversal and invalid platform characters.
- Never trust subtitle-provided file names as paths.
- Do not overwrite any existing external file without explicit confirmation.
- Do not delete temporary or original files outside app-owned storage.
- Bound exported size and handle storage-full/provider failures gracefully.

## 14. Persistence and preferences

Persist through capability-owned repositories:
- selected subtitle document/track preference;
- per-document user delay;
- style profile and style override mode;
- default subtitle language;
- subtitle enabled/disabled preference;
- editor drafts and revisions;
- imported/generated document metadata;
- source availability and permission status.

Do not persist transient player renderer objects or session track indices as stable identifiers. Store a stable preference key and resolve it against current track metadata.

Style schema must be versioned. Migration must preserve user profiles; unknown future style properties should not cause destructive reset.

## 15. Accessibility and localization

- All subtitle controls have meaningful TalkBack labels and state descriptions.
- Controls are operable without gesture-only interaction.
- Respect system font scaling where possible.
- Provide high-contrast presets and avoid color-only speaker differentiation.
- Maintain readable control contrast over video.
- Support Persian and English UI labels and extensible localization.
- Test RTL navigation order and alignment separately from subtitle text direction.
- Subtitle text direction is determined per cue/document; UI layout direction follows app locale/user setting.
- Do not confuse RTL UI with forcing every subtitle cue to RTL.

## 16. Performance and reliability

- Parse external files off the main thread.
- Stream or incrementally parse large documents where feasible.
- Avoid storing duplicate full text representations in memory.
- Use bounded caches for parsed cues and style objects.
- Seek-to-cue lookup must be efficient for long subtitles (indexed by start time; validate overlapping cue behavior).
- Avoid per-frame database reads; renderer receives an immutable in-memory snapshot or bounded update stream.
- Track switching and style changes should not recreate the video decoder unnecessarily.
- Subtitle renderer failure must not stop audio/video playback.
- Parsing failure for one subtitle candidate must not block discovery of other candidates.
- On memory pressure, release non-active parsed documents and reload on demand.
- Instrument subtitle loading latency, cue lookup latency, dropped/late cues and parser failures without logging subtitle text or file paths.

No numeric performance claim is approved until measured on representative API 26+ devices and large subtitle fixtures.

## 17. Failure states and user feedback

| Failure | Required behavior |
|---|---|
| Unsupported format | Explain detected/unknown format; keep playback running |
| Malformed file | Report recoverable cue count/warnings or fail safely |
| Encoding ambiguous | Show preview and encoding choices; never overwrite source |
| SAF permission revoked | Mark unavailable and offer relink |
| External file moved/deleted | Preserve metadata; offer reselect |
| Embedded track unsupported | Explain decoder limitation; offer other tracks |
| Bitmap track unavailable | Do not pass to text parser; keep playback |
| Font/glyph missing | Use safe fallback and indicate style limitation if needed |
| ASS tag unsupported | Preserve original, render safe subset and disclose fidelity loss |
| Subtitle delay overflow | Reject invalid value and retain prior setting |
| Seek/track race | Ignore stale generation callbacks |
| Export permission/storage error | Keep in-app document and report destination failure |
| App process death during edit | Recover last saved app-owned draft/revision |
| Renderer exception | Disable subtitle rendering safely; playback continues |

## 18. Security and privacy

- Treat external subtitle content as untrusted input.
- No arbitrary HTML/script execution or external resource loading from subtitle markup.
- Parse ASS/SSA tags as data; never execute embedded scripts or commands.
- Enforce size, cue-count, line-length and complexity limits.
- Avoid path traversal and unsafe file-name handling.
- Do not log subtitle contents, file paths or private document URIs by default.
- SAF access remains scoped to user-authorized documents.
- Do not transmit subtitle text or media metadata to any server as part of ordinary loading/rendering.
- AI cloud transfer follows the separate OS-P0-007 consent gate.
- Keep source media and original subtitle immutable.

## 19. Acceptance criteria and test plan

### 19.1 Parser and format tests

1. Valid SRT with numbered and unnumbered cue blocks parses correctly.
2. SRT comma/dot millisecond variants are handled according to the documented grammar.
3. Multi-line SRT text and blank-line variations are preserved.
4. Valid WebVTT header, cue IDs, settings and multiline payloads parse correctly.
5. VTT NOTE/STYLE/REGION blocks are recognized or safely preserved according to supported scope.
6. ASS/SSA fixtures preserve style/event metadata and clearly report unsupported tags.
7. Image-based subtitle tracks are classified separately from text files.
8. Unknown extension with valid content is detected by bounded content sniffing.
9. Malformed input cannot crash the parser or cause unbounded CPU/memory use.
10. Oversized files/cue counts/line lengths are rejected with typed errors.

### 19.2 Encoding, Unicode and RTL tests

11. UTF-8 with and without BOM renders correctly.
12. Supported UTF-16 LE/BE files decode correctly.
13. Ambiguous legacy encoding presents user-selectable preview rather than silently corrupting text.
14. Persian/Arabic shaping, combining marks and joining forms render correctly.
15. Mixed RTL/LTR text, digits, punctuation, parentheses and Latin names retain correct visual order.
16. Emoji, supplementary Unicode and zero-width joiners are not split during editing/truncation.
17. Text is never manually reversed to simulate RTL.
18. Missing glyphs use safe fallback without crashing.

### 19.3 Rendering, timing and track tests

19. Multiple embedded text tracks can be listed and selected.
20. External SRT/VTT can be opened through SAF with user-granted access.
21. Explicit user track selection outranks default/forced preference.
22. Subtitle delay changes presentation without mutating source cue timestamps.
23. Delay persists for the intended video/document pair and can be reset.
24. Pause, resume, seek and playback speed preserve subtitle synchronization.
25. Switching tracks ignores stale callbacks from previous playback generation.
26. Orientation/window-size change relayouts captions without changing timing.
27. User style controls apply only when supported and preview accurately.
28. Renderer failure does not interrupt video/audio playback.
29. Long subtitle files support efficient cue lookup and seek.
30. Bitmap tracks are never passed into a text parser.

### 19.4 Editing, export and safety tests

31. Editing an imported/external subtitle creates a separate app-owned copy.
32. Original external and embedded subtitle sources remain unchanged.
33. Undo/redo and autosave recover the last valid draft after process death.
34. Invalid cue timestamps are blocked from export; soft overlap/readability warnings are non-destructive.
35. SRT and VTT export reparse with equivalent text/timing within format precision.
36. Rich ASS/SSA to SRT/VTT conversion warns about style loss.
37. SAF export failure preserves the in-app document.
38. Existing external files are never overwritten without explicit confirmation.
39. Malicious/path-traversal filenames and script-like subtitle payloads are safely handled.
40. Ordinary subtitle loading/rendering makes no network request and logs no subtitle text/private path.

### 19.5 Device and UX tests

Run the suite on representative Android API 26+ constrained, balanced and capable devices. Include portrait/landscape, split-screen where supported, large subtitle documents, multiple audio/subtitle tracks, storage permission revocation, removable storage and Persian/English UI locales.

Measure:
- subtitle file open-to-first-cue latency;
- embedded track switch latency;
- seek-to-cue update latency;
- renderer frame stability and late cue rate;
- peak memory for large documents;
- editor input responsiveness;
- export duration and failure recovery.

Numeric release thresholds are an implementation-stage decision based on measured baselines, not guessed in this document.

## 20. Open decisions

- Exact parser libraries versus maintained in-house parsers for SRT/VTT/ASS/SSA.
- Whether ASS/SSA subset ships in first public release or a later release.
- Exact supported ASS/SSA tag/style fidelity matrix.
- Whether embedded image subtitle support is available through Media3 on all target container/device combinations.
- OCR for image-based subtitles: not in baseline; requires separate scope and quality validation.
- Legacy encoding candidates and whether optional encoding packs are warranted.
- Default track-selection policy when language metadata is absent or contradictory.
- Exact subtitle delay step sizes and gesture mapping.
- Whether external auto-match is enabled by default or opt-in.
- Exact user style controls supported by each renderer/backend.
- Numeric performance thresholds and large-file limits.
- Whether advanced editor features (ASS positioning/karaoke) are included in v1.
- Backup/restore behavior for imported metadata and app-owned subtitle documents.

These choices must be recorded as ADRs or product decisions before implementation. Do not silently imply full format fidelity.

## 21. Exit criteria

OS-P0-008 is ready for approval when:
- P0 formats and planned P1 formats are explicitly distinguished;
- parser, encoding and rendering contracts are provider/platform-neutral;
- embedded and external track flows are defined;
- Unicode/RTL requirements are testable;
- timing and track-selection behavior is deterministic;
- editing/export is non-destructive;
- failure, security and performance behavior is specified;
- acceptance tests cover format, device, lifecycle and accessibility cases;
- unresolved format/runtime decisions remain visible.

---

**Implementation status:** Design only. No subtitle parser, renderer, editor, export pipeline or format support was implemented by this documentation change.  
**Build/test status:** No Gradle build, unit test, instrumentation test, subtitle fixture run or physical-device subtitle test was executed for this documentation change.
