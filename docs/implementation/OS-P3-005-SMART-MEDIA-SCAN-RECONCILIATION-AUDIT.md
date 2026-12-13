# OS P3-005 — Smart Media Scan Reconciliation Audit

## Scope
Implement safe reconciliation for MediaStore discovery, with special handling for Android 14 selected-video access and transient permission/provider failures.

## Repository findings
- Device discovery is an explicit MediaStore query in `MediaStoreVideoScanner`.
- Android 14 permission handling previously treated full and selected-video permission as a single boolean.
- A successful query replaced the entire in-memory device list regardless of access scope.
- Permission denial and SecurityException cleared the device list.
- A null MediaStore cursor was previously converted into an empty list, which could be mistaken for an authoritative empty library.
- The app currently has no durable device-media index or Room database. Playback history persistence is a separate SharedPreferences repository and is capped independently. This increment does not pretend that history storage is a media index.

## Changes
1. Added `MediaAccessScope` with FULL, PARTIAL, and UNAVAILABLE states.
2. Added pure `MediaLibraryReconciler`:
   - FULL: a successful complete observation is authoritative; unseen items are removed.
   - PARTIAL: merge visible discoveries with the prior snapshot; unseen entries are retained.
   - UNAVAILABLE: retain the previous snapshot unchanged.
3. MainActivity now distinguishes Android 14 full access from selected-only access.
4. Permission denial, access revocation during scan, SecurityException, and other scan failures no longer clear the prior device snapshot.
5. A null MediaStore cursor is treated as a failed observation, not an empty library.
6. Added four unit tests for full, partial, unavailable, and duplicate-URI reconciliation.

## Safety and correctness notes
- Partial access cannot prove that absent media was deleted.
- A successful full-access query can reconcile removals only within MediaStore's exposed/indexed scope; it does not prove coverage of every file on every storage provider.
- The current implementation still performs a full MediaStore query on explicit scan. Persistent incremental indexing, MediaStore generation tracking, volume-specific reconciliation, removable-volume events, background scheduling, and progress reporting are not implemented in this increment.
- The device snapshot remains in Compose in-memory state; it is not durable across process death. This is intentionally disclosed rather than misrepresented as a persistent index.
- SAF folder results remain a separate source and are not deleted by device-scan reconciliation.
- No build, unit-test execution, APK, emulator, or physical-device validation is claimed.

## Static validation checklist
- [x] Android 14 full vs selected-only access is distinguished.
- [x] Partial scans retain previously known but currently unselected items.
- [x] Unavailable access retains the previous snapshot.
- [x] Full successful scans reconcile removals.
- [x] Null MediaStore cursor is an error, not an empty result.
- [x] SAF list remains separate from device list.
- [x] Four focused unit tests are added (not executed).
