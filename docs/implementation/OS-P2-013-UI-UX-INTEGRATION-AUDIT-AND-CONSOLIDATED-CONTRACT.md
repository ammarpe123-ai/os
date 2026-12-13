# OS-P2-013 — UI/UX Integration Audit & Consolidated Interaction Contract

Status: Audit document committed; UI specifications reviewed against the current branch.
Project: OS Android media player
Branch: redesign/phase-0-architecture
Phase: P2 UI/UX design integration
Audit date: 2026-12-02

## 1. Scope and evidence

This audit checks the approved design foundation, library/folder prototype and UX specifications P2-003 through P2-012 for navigation consistency, duplicated behavior, conflicting defaults, safety invariants, and implementation gaps.

Reviewed artifacts:
- docs/UI-DESIGN-SYSTEM-AND-UX-FOUNDATION.md
- docs/implementation/OS-P2-002-LIBRARY-AND-FOLDER-UX-SPEC.md
- docs/implementation/OS-P2-002-LIBRARY-FOLDER-PROTOTYPE-REVIEW.md
- docs/implementation/OS-P2-003-LIBRARY-SCAN-EDGE-STATES-SPEC.md
- docs/implementation/OS-P2-004-PLAYER-EXPERIENCE-AND-CONTROLS-SPEC.md
- docs/implementation/OS-P2-005-SUBTITLE-CENTER-AND-UX-SPEC.md
- docs/implementation/OS-P2-006-SETTINGS-AND-PERSONALIZATION-SPEC.md
- docs/implementation/OS-P2-007-HISTORY-QUEUE-CONTINUE-WATCHING-SPEC.md
- docs/implementation/OS-P2-008-MEDIA-DETAILS-AND-FILE-MANAGEMENT-SPEC.md
- docs/implementation/OS-P2-009-FILE-PICKER-FOLDER-MANAGEMENT-AND-STORAGE-ACCESS-SPEC.md
- docs/implementation/OS-P2-010-LIBRARY-SEARCH-FILTERS-AND-SORTING-SPEC.md
- docs/implementation/OS-P2-011-PLAYER-ORIENTATION-AND-TOUCH-UX-SPEC.md
- docs/implementation/OS-P2-012-PLAYER-PANELS-MENUS-AND-MICROINTERACTIONS-SPEC.md

This is a documentation-level integration audit, not a Compose/UI code audit or device test.

## 2. Consolidated navigation contract

Primary destinations remain:
1. Library
2. Folders
3. History
4. Settings

Player is a full-screen playback destination, not a fifth bottom-navigation item.
Continue Watching is a prominent section within Library with a dedicated all-items view, not a new primary destination.
Media Details is a contextual destination reachable from Library, Folders, History, Continue Watching, and Player; Back must restore the exact prior context.
Subtitle Center is a contextual tool reachable from Player and media details.
Queue is scoped to the current player session and opens without leaving playback.

## 3. Consolidated interaction and state contracts

### Library and storage
- MediaStore discovers accessible media; SAF grants access to user-selected folders.
- Permission denial, partial access, empty library, scan failure, revoked access, and unmounted storage are distinct states.
- Scanning is incremental and non-destructive; partial results remain usable.
- Removing a scan root or removing an item from the OS library never deletes source files.
- Duplicate sources across overlapping roots resolve to one library identity.
- Search operates over the local index; it must not traverse storage on every keystroke or transmit filenames/paths.

### Media identity and file operations
- Stable media identity is separate from display name, path, source URI, and provider.
- File operations are capability-aware and provider-mediated.
- Actual source mutation must succeed before library metadata is reconciled.
- Rename/move/delete are distinct from remove-from-library.
- History, favorites, and resume progress survive temporary source unavailability and safe identity reconciliation.

### Player
- Playback is full-screen and works in portrait and landscape.
- Rotation must preserve playback state, selected tracks, speed, subtitle offset and queue.
- Left double-tap always seeks backward; right double-tap always seeks forward.
- Brightness and volume gestures use their defined zones; seek-bar and panel interactions take precedence over background gestures.
- Touch lock blocks accidental player actions but preserves an accessible unlock route.
- Opening/closing secondary panels must not unexpectedly pause or restart playback.
- UI success feedback follows confirmed engine/provider outcomes.

### History, progress and queue
- Continue Watching, History, and session Queue are separate concepts and separate state.
- Default queue end behavior is Stop.
- History preference is independent of resume-position preference.
- Clearing history does not silently clear resume state, media files, subtitles, or favorites.
- Queue edits do not mutate the library or permanent sorting.
- Progress writes are bounded, atomic, ordered, and protected against stale asynchronous writes.

### Subtitles and AI
- Subtitle source, presentation, timing/content, and generated artifacts remain distinct.
- Local AI is the default processing path.
- Cloud processing requires explicit, informed, per-action consent.
- Local-only mode must never silently fall back to cloud.
- Speaker diarization uses in-video speaker labels, not real-world identity claims.
- Uncertain transcript/diarization segments must remain visibly uncertain; transcript fidelity must not be silently softened.
- Track switching and subtitle editing must preserve playback position where supported.

## 4. Consistency findings and resolutions

### Finding A — Resize-mode vocabulary
P2-006 settings lists Fit, Fill, Zoom and Stretch, while P2-011 player controls lists Fit, Fill/Crop, Stretch and Original. This is a naming and option-set mismatch.

Resolution for implementation:
- Canonical modes: Fit, Fill/Crop, Stretch, Original (when renderer/source semantics support it).
- “Zoom” may be used as a user-facing alias for Fill/Crop only if its exact behavior is documented and consistent.
- Settings and player panels must use the same enum, labels, descriptions and persisted values.
- Fit remains the default. Stretch must warn that it distorts aspect ratio.
- Do not expose Original when the renderer cannot implement it meaningfully.

### Finding B — Gesture precedence
P2-004, P2-006, P2-011 and P2-012 describe gestures, sliders, panels and touch lock across separate documents.

Resolution:
- Single authoritative gesture arbitration layer owns pointer sequences.
- Explicit priority: active modal/panel controls and text input > seek-bar drag/slider > touch-lock state and unlock affordance > player tap/double-tap/swipe zones > system navigation.
- Touch lock blocks all player gestures except the documented unlock path.
- No gesture-only access for essential controls.
- RTL must never reverse temporal seek direction.

### Finding C — Settings availability versus aspirational features
Settings include conditional items such as background playback, audio passthrough, hardware/software decoder selection, HDR controls, notifications, and local AI model management.

Resolution:
- A setting is shown only when the capability exists and is supported by the current device/runtime.
- Otherwise omit it or show a clearly disabled explanation; never present a cosmetic toggle.
- Capability registry and UI state must share one source of truth.

### Finding D — History clearing versus resume progress
P2-006 exposes history and resume settings; P2-007 requires them to be independent.

Resolution:
- Separate persistence records and preferences.
- Clear History affects history records only by default.
- Resume data is retained unless the user explicitly chooses a separately described combined deletion.
- Disabling history must not silently disable resume.

### Finding E — File deletion versus library removal
P2-008 and P2-009 both define these operations.

Resolution:
- Preserve separate labels and separate domain actions.
- Remove from library/scan scope is non-destructive.
- Delete source file is destructive, capability-checked, confirmed and provider-mediated.
- Never reconcile as deleted until provider confirms success.

### Finding F — Prototype fidelity
P2-002 prototype covers core library/folder interactions but uses demo data and does not access Android storage or playback. Later specs expand behavior significantly.

Resolution:
- Treat MagicPath as a UX interaction reference, not as evidence of Android behavior.
- Before implementation, update/complete prototype coverage when quota allows, especially scan states, player, settings, subtitle center, details, and quick panels.
- All demo content must remain visibly identified as demo data.

## 5. Canonical defaults and shared semantics

- Primary navigation: Library / Folders / History / Settings.
- Playback default speed: 1×.
- Seek interval default: 10 seconds.
- Resize default: Fit.
- Orientation default: Follow system.
- Queue end default: Stop.
- Subtitle timing offset default: 0.
- Resume position: enabled by default.
- History: local-only; history and resume preferences are independent.
- AI: local-first; cloud disabled until explicit consent.
- Gesture direction: left = backward; right = forward.
- Search: local indexed metadata; no network requirement.
- Storage: least privilege; MediaStore + SAF as appropriate; no default broad storage access.
- Destructive operations: explicit target, exact consequence, safe cancel default.

These defaults must be centralized in typed configuration/domain contracts, not duplicated as UI constants.

## 6. Cross-screen invariants

1. No operation on media source files without explicit user intent and required permission.
2. No false success state before engine/provider confirmation.
3. No fabricated metadata, scan percentage, playback capability, or device feature.
4. No silent network upload of media, filenames, paths, subtitles, or history.
5. No silent cloud fallback for local AI.
6. No loss of playback position on rotation or ordinary track/panel changes.
7. No confusion between empty, inaccessible, partially scanned, missing, and unavailable.
8. No hidden or inaccessible route to essential actions.
9. Persian RTL and mixed-script content must remain correct without reversing time semantics.
10. All capability-dependent controls derive from one authoritative capability state.

## 7. Implementation dependency order

Recommended implementation sequence after design:
1. Finalize canonical design tokens, navigation routes, typed settings and capability contracts.
2. Implement library/folder shell and permission/scan states.
3. Implement local media identity, indexing, search, filters and sorting.
4. Implement details, file operation capability checks and reconciliation.
5. Implement player shell, Media3 state bridge, orientation and lifecycle continuity.
6. Implement gesture arbitration, touch lock and controls.
7. Implement audio/subtitle panels and Subtitle Center integration.
8. Implement history, progress persistence, Continue Watching and session queue.
9. Implement settings persistence, privacy controls, diagnostics and conditional capabilities.
10. Complete accessibility, localization, performance, regression and device validation.

The exact dependency graph may be adjusted after code-level module contracts are checked; UI sequencing must not bypass domain APIs.

## 8. Validation gates before declaring UI phase complete

- [ ] All reviewed documents use canonical resize-mode vocabulary.
- [ ] Gesture precedence and touch-lock rules are implemented once and tested.
- [ ] All conditional settings are capability-gated.
- [ ] History and resume persistence are independent.
- [ ] Source deletion and library removal are separate domain operations.
- [ ] Navigation/back-stack behavior is consistent across all destinations.
- [ ] Every visible control has a real action or a clear unavailable state.
- [ ] Persian RTL, mixed filenames, TalkBack, large text, landscape and cutouts are tested.
- [ ] Low-end device performance is measured during playback and library scrolling.
- [ ] MagicPath prototype gaps are either completed or explicitly accepted as implementation-only specifications.

## 9. Current delivery status

Completed:
- Design system and navigation foundation documented.
- Library/folder interactive prototype built and visually inspected using demo data.
- UX specifications P2-003 through P2-012 committed.
- Cross-document consistency audit and canonical contracts recorded.

Blocked or pending:
- MagicPath updates after P2-002 remain blocked by external-agent API quota.
- Native Android Compose UI has not been implemented in this phase.
- MediaStore/SAF integration, Media3 player wiring, persistence integration and capability registry are not proven by this design audit.
- No P2 Android build, automated UI test, APK, physical-device test or performance benchmark is claimed.

## 10. Phase exit decision

The planned P2 design documentation and integration-audit deliverables are complete. This means the design baseline is ready to guide implementation; it does not mean the user-facing Android UI is implemented or the app is release-ready.

Before implementation starts, the canonical resolutions in section 4 must be reflected in shared contracts and any affected specs. The remaining MagicPath quota limitation must be treated as a prototype gap, not silently counted as completed visual validation.
