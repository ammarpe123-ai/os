# OS P3-010 — UI integration and offline-scope audit

Date: 2026-12-02
Branch: `redesign/phase-0-architecture`

## Scope
Cross-screen integration audit of Library, Folders, History, Settings, player entry points, navigation/back behavior, and the approved offline-first playback scope.

## Findings and changes

### 1. Direct network playback contradicted the approved product scope
- Removed the direct HTTP/HTTPS stream-address card from the Library screen.
- Removed the stream-address state and unused link icon import.
- Restricted incoming ACTION_VIEW/ACTION_SEND media candidates to `content://` and `file://` URIs.
- Removed HTTP/HTTPS video VIEW intent filters from the manifest.
- Kept INTERNET permission because online subtitle search and explicitly consented optional cloud AI are separate product capabilities; this does not restore network video playback.

### 2. Secondary-destination Back behavior
- Added a system Back handler: when not in fullscreen playback and the user is in Folders, History, or Settings, Back returns to Library.
- Fullscreen Back continues to exit fullscreen first.

### 3. Settings screen version information
- Replaced the future-version placeholder with the actual `BuildConfig.VERSION_NAME`.
- Privacy/cloud AI text remains explicit that cloud controls are not yet implemented.

### 4. Existing cross-screen wiring confirmed by source inspection
- Bottom navigation exposes Library, Folders, History, Settings.
- Folders actions connect to SAF folder selection, rescan, and release of the selected folder grant.
- Folder video selection routes to the player.
- History resume routes through the stored URI and last position.
- History removal and clear actions call history coordinator operations.
- Main Library remains the device + selected-folder media surface.
- Storage lifecycle status is surfaced to the library/folder UI.

## Static validation
- Re-read MainActivity, OsMainNavigation, AndroidManifest, app Gradle configuration, and relevant P2/P3 audit documents from the target branch.
- Verified no direct HTTP/HTTPS playback UI remains.
- Verified incoming media URI allowlist is content/file only.
- Verified no HTTP/HTTPS VIEW intent filters remain.
- Verified Back handler for secondary destinations.
- Verified Settings version placeholder is replaced by BuildConfig.VERSION_NAME.
- Verified source braces remain balanced after edits.
- Queried GitHub Actions for the latest P3-010 commit; no push workflow run was returned.

## Remaining gaps — do not mark as complete
- Settings is still informational, not a fully persistent settings editor; AI privacy/cloud controls and many playback preferences remain pending.
- The current navigation is destination-state based, not a full nested navigation/back-stack implementation.
- No Compose UI tests, accessibility/TalkBack tests, RTL visual tests, large-font tests, landscape layout tests, or low-end-device performance measurements were run.
- No Gradle build, Kotlin compilation, unit-test execution, APK, emulator, or physical-device validation was performed for this increment.
- Previous CI history includes a failed unit-test run; absence of a new workflow run means compile/runtime correctness is still unproven.
- The app still has INTERNET permission for distinct online features; the offline-only decision here applies to video playback sources, not all app features.

## Exit decision
P3-010 source integration changes are committed and statically read-back verified. The UI implementation stage's planned source increments are complete, but the app is not yet build-verified or release-ready. The next priority must be executable validation and fixing the first real build/test failures, not adding more UI surface area.
