# OS P3-004 — Device Media Discovery Implementation Audit

Date: 2026-12-02
Branch: `redesign/phase-0-architecture`

## Objective

Add a system-indexed device video discovery path while retaining Storage Access Framework (SAF) folder scanning as a supplementary path.

## Implemented

- Added `MediaStoreVideoScanner` using the aggregate external MediaStore video collection on Android 10+ and the legacy external video collection on older supported versions.
- Reads real MediaStore rows: content URI, display name, file size, and modification time.
- Excludes pending media on Android 10+ and trashed media on Android 11+.
- Uses the system media index rather than recursively walking the device filesystem.
- Declared runtime media permissions:
  - Android 13+: `READ_MEDIA_VIDEO`
  - Android 14+: also requests `READ_MEDIA_VISUAL_USER_SELECTED` to support selected-video access
  - Android 12 and lower: `READ_EXTERNAL_STORAGE` capped at API 32
- Added an explicit user-initiated permission-and-scan action. No media permission is requested silently on app startup.
- Runs MediaStore queries on `Dispatchers.IO`.
- Handles denied/revoked access and avoids retaining device results after a permission failure.
- Merges MediaStore results with the existing selected-folder results and de-duplicates by content URI.
- Keeps the Folders destination scoped to the SAF-selected folder.
- Retains the old folder scanner as a fallback and supplementary source.

## Changed files

- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/path/player/MainActivity.kt`
- `app/src/main/java/com/path/player/library/MediaStoreVideoScanner.kt`

## Static validation performed

- Read back all changed source files from the target branch.
- Verified MediaStore aggregate collection and content URI construction.
- Verified the queried columns include ID, display name, size, and modification time.
- Verified pending/trash filtering is API-gated.
- Verified API-specific permission declarations and runtime request branches.
- Verified the request launcher calls the scanner only after permission is available.
- Verified device and SAF folder results are merged and de-duplicated.
- Verified the Folders destination still receives only SAF folder results.
- Verified permission failure clears device results.
- Verified braces are balanced in the edited Activity source.
- Verified the new scanner and manifest permissions exist on the branch.

## Important limitations

- MediaStore can only return media indexed and exposed to the app under the granted permission. It does not guarantee discovery of every video-like file on every device.
- App-private directories, files excluded from MediaStore indexing, unsupported document providers, and inaccessible locations are not covered by the device-wide query.
- Android 14 selected-video permission may expose only the user's selected items; the app must not describe that result as a complete device library.
- The scan is user-triggered and currently performs a fresh query. Persistent incremental indexing, filesystem change observation, removable-volume lifecycle reconciliation, and scan progress/partial-result reporting remain future work.
- SAF folder scanning retains its existing depth/item limits and remains separate.
- No Gradle unit tests, Kotlin compilation, APK build, emulator run, or physical-device test was executed for this increment.
- The most recent observed successful CI run predates this increment; no CI run for the P3-004 commits was available during this audit. Therefore compile/runtime correctness is not yet established.

## Exit status

The source implementation and static read-back audit are committed. Device permission behavior, MediaStore results on API 26–36, external/removable volumes, and playback of returned content URIs still require real-device validation. This is not a claim of full-device scan completeness or release readiness.
