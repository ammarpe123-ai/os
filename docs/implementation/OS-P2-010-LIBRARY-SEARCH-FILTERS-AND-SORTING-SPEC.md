# OS-P2-010 — Library Search, Filters & Smart Sorting UX

Status: Specification complete; Android implementation and runtime validation pending.
Project: OS Android media player
Branch: redesign/phase-0-architecture
Phase: P2 UI/UX design

## 1. Goal

Specify a fast, offline-first discovery experience for local videos, including search, filters, sorting, and useful empty/error states. It must remain responsive for large libraries and accurately represent missing metadata.

## 2. Search entry and behavior

- Persistent search entry on Library and Folders screens; opening search must preserve the current navigation context.
- Search local indexed metadata only; no network request is required.
- Search fields: display name, file name, folder display name/path where accessible, and indexed media metadata such as container/extension, duration, resolution, and codec when available.
- Search is incremental with a short debounce, cancellable work, and stable result ordering.
- Normalize case and common Unicode forms. Support Persian and Arabic character variants carefully (including ی/ي and ک/ك) without corrupting displayed original names.
- Preserve the original filename and show it unchanged in results; normalized text is only for matching.
- Avoid matching on metadata that has not been successfully extracted.

## 3. Search syntax and scope

For the initial release, use simple text search plus visible filter controls rather than requiring users to learn a query language.
Optional advanced tokens may be considered later only if discoverability and localization are proven.

Search scope:
- All accessible videos
- Current folder
- Selected folders
- Favorites
- Recently added
- History / unfinished videos (when opened from those destinations)

The active scope must be visible and easy to clear.

## 4. Filters

Provide composable filters:
- Duration: short, medium, long, and custom range.
- Resolution: SD, HD, Full HD, 4K, and unknown.
- File type/container: only detected supported types, plus unknown.
- File size: useful ranges and custom range where metadata is available.
- Date added / modified: predefined ranges and custom range.
- Playback state: unwatched, in progress, completed.
- Favorites.
- Folder/location.
- Availability: available, temporarily unavailable, access lost.

Rules:
- Unknown metadata is not silently treated as zero or placed in a misleading range.
- Filter chips show active constraints and provide one-tap removal.
- Clear all filters is always discoverable.
- Combining filters uses AND semantics by default; multiple values within one filter use OR semantics.
- Counts, if displayed, must reflect the current scope and active filters, not stale global totals.

## 5. Sorting

Supported sort keys:
- Name (locale-aware, natural numeric ordering)
- Date added
- Last modified (only when reliable)
- Duration
- File size
- Resolution (when known)
- Last played
- Playback progress
- Folder name

Each sort supports ascending/descending where meaningful. The selected sort and direction are visible and persisted per relevant library scope. Stable tie-breaking prevents items jumping unpredictably between refreshes.

## 6. Result presentation

- List and grid layouts remain available.
- Each result may show thumbnail, title, duration, and only metadata that is known and useful.
- Highlight matching text without changing the underlying filename.
- Distinguish unavailable items from playable items; provide a reason when known.
- Multi-select remains compatible with active filters and sorting.
- Loading, no-match, empty-library, permission-limited, and scan-in-progress states are distinct.
- Preserve scroll position when returning from a video or detail screen where practical.

## 7. Performance and indexing

- Search queries execute against a local index/database; do not scan the filesystem on every keystroke.
- Index updates are incremental and tied to scan/reconciliation events.
- Use bounded background work and cancellation so stale queries do not overwrite newer results.
- Paginate or lazily load large result sets; do not eagerly decode every thumbnail.
- Thumbnail loading must be asynchronous, cached, bounded, and cancellable.
- Keep main-thread work minimal; measure query latency and scrolling jank on low-end devices.
- Index schema changes require migration and recovery behavior.
- Do not claim a performance target until measured on representative hardware. Initial validation target: common indexed searches should feel immediate; record p50/p95 latency and dataset size.

## 8. Accessibility and localization

- Persian RTL layout and mixed-direction text must remain readable.
- Search input, clear action, filter controls, sort menu, and result counts need meaningful accessibility labels.
- Support TalkBack, keyboard navigation, large font sizes, and landscape.
- Do not communicate active filters or unavailable state through color alone.
- Localize duration, file size, dates, and resolution labels consistently.

## 9. Privacy

- Search is local by default.
- Do not transmit file names, paths, or search terms to remote services.
- If future cloud features use media metadata, require separate explicit consent and explain exactly what is transmitted.
- Clearing search history must not delete playback history unless the user explicitly chooses that separate action.

## 10. Acceptance criteria

1. Search works offline over indexed accessible media.
2. Persian/Arabic character normalization improves matching without altering displayed names.
3. Search can be scoped to all library, current folder, or selected destinations.
4. Filters compose predictably and unknown metadata is handled explicitly.
5. Sorting is stable, locale-aware for names, and persistent per scope.
6. New scans update the index incrementally without forcing a full library rebuild.
7. Rapid query changes cannot allow stale results to replace current results.
8. Large result sets do not require eager thumbnail decoding.
9. Empty library, no matches, partial access, and unavailable files are distinct states.
10. RTL, TalkBack, large text, and landscape behavior are covered by implementation tests.

## 11. Validation plan

- Unit tests: normalization, token matching, filter composition, unknown-value behavior, natural sorting, stable tie-breaking.
- Database tests: index updates, migrations, incremental reconciliation, and query pagination.
- UI tests: query cancellation, clear search, scope changes, filter chips, sort persistence, and state distinctions.
- Performance tests: p50/p95 query latency at representative library sizes, thumbnail memory use, and scroll jank on low-end devices.
- Regression: search results remain consistent after folder permission changes, storage removal, rename, and rescan.

## 12. Explicit non-goals

- No remote indexing or upload of filenames.
- No mandatory advanced query language.
- No filesystem traversal on each keystroke.
- No fabricated metadata or unmeasured speed claims.

## 13. Implementation boundary

This document defines UX, behavior, and validation requirements only. It does not claim that search UI, indexing, database queries, Android code, builds, tests, APK generation, or device benchmarks have been implemented.
