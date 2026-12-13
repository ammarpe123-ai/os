# OS P2-007 — History, Playback Queue and Continue Watching UX Specification

**Status:** Specification committed; read-back verification pending.  
**Date:** 2026-12-02  
**Branch:** redesign/phase-0-architecture  
**Design baseline:** Minimal dark OS design system; Persian RTL; Android 8.0+; offline-first local media.

## 1. Goals

Design three related but distinct user experiences:
- Continue Watching: resume unfinished media quickly and accurately.
- History: inspect recently played media and manage playback records.
- Queue: control the current playback session's upcoming items without changing the user's library or permanent sorting.

The UI must clearly distinguish playback progress, historical records and the transient queue. No feature may modify or delete source media.

## 2. Information architecture

Add Continue Watching as a prominent section on the Library landing page, not as a fifth primary navigation destination unless later usability testing proves it deserves one.

History remains a primary destination as defined in the navigation foundation.

Player queue is opened from the player controls and is scoped to the current playback session.

Continue Watching section:
- Show only items with meaningful saved progress that are not considered completed.
- Display thumbnail, title, progress bar, last played time and remaining duration when known.
- Resume action opens at the saved position.
- Secondary action opens item details or its contextual menu.
- Provide «مشاهدهٔ همه» to a dedicated list.
- Empty state explains that unfinished videos will appear here after playback.

History screen:
- Most recent first by default.
- Group by day/date with localized Persian date presentation.
- Search history by media title and accessible file name.
- Filters: All, Completed, In progress.
- Sort newest/oldest where useful.
- Per-item actions: Play, Resume, Remove from history, Open containing folder where permission remains available.
- Bulk selection and clear-history action.
- Empty state distinct from permission errors and missing media.

Queue panel:
- Open from player without leaving playback.
- Show current item separately from upcoming items.
- Reorder upcoming items by drag handle and accessible move controls.
- Remove an item from the queue without deleting it from the library.
- Add media from accessible library/folder sources.
- Clear upcoming queue with confirmation if the action is destructive to the session state.
- Queue end behavior follows P2-006 preference; default is Stop.
- Provide clear empty-queue and unavailable-item states.

## 3. Continue Watching rules

A media item qualifies when:
- A valid duration is known.
- Saved position is greater than zero.
- Saved position is below the completion threshold.
- The item is still resolvable through an accessible media URI.

Initial completion threshold: 95% of duration, with a minimum remaining-time guard to avoid classifying a long video as complete too early due to inaccurate duration metadata. Threshold must be centralized and validated with variable-duration samples; do not scatter a magic percentage through UI code.

On completion:
- Mark the record completed.
- Remove it from Continue Watching.
- Keep it in History unless history is disabled or cleared.
- Replaying a completed item creates a new in-progress session when meaningful progress is made; do not erase prior history unexpectedly.

Unknown duration:
- Do not calculate percentage or remaining time.
- Preserve resumable position if the underlying player can seek reliably.
- Show neutral progress text such as «ادامه از آخرین نقطه» rather than a misleading percentage.

## 4. Progress persistence and lifecycle

Persist playback progress at safe checkpoints:
- Periodically during active playback with a bounded write interval.
- On pause.
- On seek completion.
- On player stop or media transition.
- On lifecycle/background transition when possible.
- On graceful process shutdown where available, without relying on shutdown as the only persistence mechanism.

Requirements:
- Never write on every rendered frame or every progress poll.
- Use atomic persistence and serialize writes per media/session.
- Prevent stale asynchronous writes from overwriting a newer position.
- Store position in milliseconds and validate against known duration.
- Clamp invalid negative or out-of-range values safely.
- Keep playback position persistence independent from transient UI state.
- Avoid blocking the main thread.
- Define crash/process-death recovery behavior and test it.

## 5. Media identity and file changes

A file path or display name alone is not a robust identity.

Use stable internal media identity with URI/source metadata and reconciliation:
- If a URI remains valid, preserve progress.
- If a file is moved or renamed and the scanner can confidently match it, migrate the record without duplication.
- If identity confidence is low, do not silently merge records.
- If a source is removed, mark the record unavailable or hide it from active Continue Watching according to retention policy; do not delete history automatically without a defined rule.
- When removable storage is unmounted, preserve metadata and restore availability when the source returns.
- Never access locations outside granted permissions.

## 6. History privacy and retention

History is local by default.
- Provide a global history enable/disable preference.
- When disabled, do not create new history entries; separately document whether resume position remains enabled.
- Provide per-item removal.
- Provide clear-history with explicit confirmation and a count/description where available.
- Clearing history must not delete source files, subtitles, favorites or unrelated settings.
- Clearing history should not automatically erase resume data unless the user is told and confirms that combined action.
- Do not transmit history to a cloud service.
- Avoid exposing full private paths in normal UI.
- If diagnostics are exported, history is excluded by default.

## 7. Queue behavior and invariants

Queue is a session-level ordered collection unless persistent queue behavior is explicitly added later.

Rules:
- Current item is not accidentally duplicated in upcoming items.
- Reordering affects upcoming playback order only.
- Queue edits do not change library sorting, favorites or file names.
- Removing an item from queue does not remove it from history or library.
- If the current item is removed from the library or becomes inaccessible, show an unavailable state and offer the next valid queue item only after a clear user-visible transition.
- Duplicate queue entries may be allowed only if deliberate add-again behavior is clear; otherwise prevent duplicates and explain why.
- Queue must survive configuration changes such as rotation.
- Process-death restoration is a separate capability; do not claim it unless session state is persisted and tested.
- Queue next/previous operations must be deterministic and tested at boundaries.

## 8. Player integration

Player UI exposes:
- Queue button with upcoming count.
- Current item and next item context.
- Previous/next controls only when meaningful.
- Resume prompt only when the saved position is meaningful and not already applied.
- A clear distinction between restart and resume.
- Completion transition that updates History and Continue Watching consistently.

Avoid interruptive resume dialogs for every short clip. Define a minimum saved-position threshold and a maximum age policy only after product testing; make the behavior configurable if users need control.

## 9. Error and edge states

Design explicit states for:
- No history.
- No unfinished videos.
- Empty queue.
- Media unavailable or permission revoked.
- Storage unmounted.
- Invalid saved position.
- Unknown duration.
- Corrupt or migrated progress record.
- Queue item failed to open.
- History disabled.
- Partial library scan / incomplete media metadata.

Recovery actions should be contextual: rescan, grant access, remove unavailable entry, retry or continue with next item. Never mislabel missing permission as an empty library.

## 10. Accessibility and localization

- RTL and mixed Persian/Latin filenames must render correctly.
- Progress bars expose semantic percentage or position to TalkBack.
- Drag reorder has accessible alternatives (Move up / Move down).
- Swipe actions have equivalent menu actions.
- Bulk selection and destructive confirmation announce selection counts.
- Date grouping uses localized display but stable machine timestamps internally.
- Large text and landscape layouts must not clip action controls.
- Avoid relying on color alone for completed/in-progress states.

## 11. Data and architecture contract

Persist distinct domain records for:
- Playback progress / resume state.
- History events or latest-history summary (implementation decision must preserve required product behavior).
- Session queue state.
- Media identity and availability status.

Keep global history preference independent from resume preference. Define retention and deduplication semantics before selecting the storage schema.

All state transitions should flow through domain APIs, not be implemented as UI-only local state. UI observes a single authoritative state source. Use typed results for missing media, permission denial, invalid state and storage failures.

## 12. Acceptance criteria

- [ ] Continue Watching shows only valid unfinished media.
- [ ] Resume opens at the saved position within an agreed seek tolerance.
- [ ] Completed media leaves Continue Watching but remains in History when history is enabled.
- [ ] Unknown duration never produces a misleading percentage.
- [ ] Progress persists on pause, seek, transition and lifecycle checkpoints.
- [ ] Writes are bounded and do not occur every frame.
- [ ] Stale writes cannot overwrite newer playback progress.
- [ ] History supports search, filters, date grouping and per-item removal.
- [ ] Clearing history does not delete media, subtitles, favorites or resume data without explicit consent.
- [ ] Disabling history does not silently disable resume progress.
- [ ] Queue reorder and removal do not mutate the library.
- [ ] Queue boundary behavior is deterministic.
- [ ] Rotation preserves the active queue.
- [ ] Revoked permissions and unmounted storage have distinct recovery states.
- [ ] RTL, TalkBack, large text and landscape are reviewed.

## 13. Validation plan

- Resume after pause, force-stop/process death, rotation and device restart.
- Progress checkpoint write frequency and main-thread performance.
- Rapid seek/pause/next sequences to expose stale-write races.
- Completion threshold across short clips, long films and inaccurate duration metadata.
- Unknown-duration and non-seekable sources.
- Rename/move/removable-storage reconciliation.
- History enabled/disabled versus resume enabled/disabled matrix.
- Clear history and verify media, subtitles, favorites and progress invariants.
- Queue reorder, duplicate add, removal, next/previous boundaries and inaccessible item recovery.
- TalkBack, RTL, mixed filenames, large text and landscape.

## 14. Delivery boundary

This document is a UX and domain contract. It does not claim that the Android screens, persistence layer, queue engine, APK, automated tests or device validation have been implemented. MagicPath interactive prototype updates remain blocked while the connected external-agent API quota is exhausted.
