# OS-P2-002 — Library and Folder UX Specification

**Status:** Specification authored; visual prototype refinement is blocked pending MagicPath baseline download/network access.  
**Parent:** OS-P2-001  
**Scope:** Library and folder browsing only. This document does not claim Android UI implementation.

## Product rules
1. The library is a fast media launcher, not a dashboard. Remove oversized decorative hero sections from the production mobile UI.
2. A video should open in one deliberate tap from a normal list/grid item.
3. All counts, sizes, dates, thumbnails and progress values must come from indexed local media records. Never ship illustrative sample values.
4. Scanning is incremental and non-blocking. Existing results remain usable while scanning continues.
5. The library must distinguish an empty device from missing permission, an unfinished scan, excluded folders and scan failure.
6. Search and sorting must operate on the full indexed library, not only the currently loaded viewport.
7. Folder navigation must preserve scroll position and restore the previous location when navigating back.
8. No network connection is required for discovery, browsing or playback.

## Library information architecture
- Top app bar: title, search action, scan status/action and overflow.
- Optional compact scan/status line; no large statistics dashboard.
- Filter chips: All, Recently added, Favorites; folder-specific filtering is available through Folders.
- Sort menu: Name, Date added/modified, Duration, File size; each supports ascending/descending order.
- View toggle: List/Grid, persisted as a user preference.
- Media item: thumbnail, filename/title, duration, containing folder, optional resolution/size/date; primary tap opens playback.
- Context menu: Play, Details, Add/remove favorite, Select; destructive file operations are not offered unless ownership/permission is explicit.
- Long-press enters multi-select mode with selected count, select-all where sensible, cancel, and supported batch actions.
- Search supports filename and folder name at minimum; empty result offers clear-search and filter reset.

## Folder information architecture
- Root view shows accessible media folders with name, item count and optional aggregate size.
- Nested browsing uses a breadcrumb or clear parent affordance and system Back.
- Source markers distinguish MediaStore-indexed folders from user-granted SAF roots.
- Hidden/system folders are excluded by default; advanced settings can reveal them.
- Unreadable folders show a local warning and do not block sibling folders.
- Folder counts are derived from indexed video membership, not hardcoded values.
- Empty folders and folders with no supported videos are handled distinctly where the platform can determine the difference.

## Required states
For both Library and Folders, define:
- Initial loading/skeleton state.
- First-run permission explanation.
- Permission denied and permanently denied states, with a route to system settings when appropriate.
- Scan in progress with progress if measurable, cancel/pause only when supported, and navigation remains available.
- Empty state after a successful complete scan.
- Partial results while scan is incomplete.
- Recoverable per-folder and global scan errors.
- Storage removed/unmounted and SAF access revoked.
- Search no-results state.
- Offline state is not an error: local browsing remains fully functional.

## Interaction and accessibility
- Minimum touch target 48 dp.
- Entire media row is one predictable primary target; context actions remain separate.
- Keyboard and TalkBack semantics for search, filters, sort, view toggle, selection and breadcrumbs.
- Dynamic font scaling and RTL/bidi filenames must not overlap controls.
- Preserve scroll position across detail/player return and configuration changes.
- Avoid relying on color alone for selected, favorite, scan and error states.
- Loading indicators must not cause list jumps; use stable skeleton dimensions.

## Acceptance criteria
- [ ] A user can open a listed video with one tap.
- [ ] Search filters indexed media and handles no-results and clear actions.
- [ ] Sort modes and direction are explicit and deterministic.
- [ ] List/Grid selection persists across app restart.
- [ ] Multi-select can be entered, cancelled and exited without accidental destructive action.
- [ ] Library differentiates no media, no permission, scanning, partial results and scan failure.
- [ ] Folder hierarchy, breadcrumb/back behavior and scroll restoration are defined.
- [ ] SAF and MediaStore sources are distinguishable.
- [ ] One inaccessible folder does not hide accessible sibling results.
- [ ] RTL, long filenames, narrow screens and large font sizes have reviewed layouts.
- [ ] All displayed counts and metadata are sourced from real repository data in Android implementation.
- [ ] No internet dependency is introduced.

## Prototype refinement checklist
- Replace the large resume hero with a compact continue-watching row/card.
- Use mobile-first library density; show more than one media item without excessive vertical whitespace.
- Make the Library/Folders navigation match the approved four-destination model (Library, Folders, History, Settings); Subtitle Center belongs inside player/contextual tools or a secondary destination only if the final navigation review justifies it.
- Remove fabricated scan success and sample media claims from any production-facing prototype; label demo data clearly in the design preview.
- Add explicit first-run, permission-denied, scanning, partial-scan, empty, inaccessible-folder and no-search-results variants.
- Review portrait and landscape layouts, RTL, font scaling and touch targets.
