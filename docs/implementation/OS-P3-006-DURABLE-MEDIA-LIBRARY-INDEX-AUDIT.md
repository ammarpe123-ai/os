# OS P3-006 — Durable Media Library Index Audit

## Scope
Persist the MediaStore device-video catalog independently from playback history and restore it after process recreation.

## Repository findings
- The existing `MediaLibraryRepository` and SharedPreferences implementation store playback history (position, duration, last-played timestamp), not the full device catalog.
- `LibraryVideo` contains URI, display name, size, and modified time.
- The device-video list previously lived only in Compose state and was lost after process death.
- SAF folder results have a separate permission and discovery lifecycle and must not be mixed into the MediaStore catalog.

## Changes
1. Added `MediaLibraryIndex`, backed by Android SQLiteOpenHelper, with a dedicated database and media-entry table.
2. Added scan metadata for last successful scan time and access scope.
3. Full-access snapshots replace the catalog in one transaction.
4. Partial-access snapshots upsert visible rows without deleting unseen rows.
5. Unavailable-access snapshots do not mutate the database.
6. MainActivity restores the saved catalog on IO before allowing a new device scan.
7. Successful reconciliations are persisted on IO before being published to the Compose state.
8. Playback history repository and SAF folder state remain independent.
9. Added Android instrumentation tests for durability, full replacement, partial merge, and unavailable access behavior.

## Explicit limitations
- This is durable snapshot persistence, not yet true incremental MediaStore change tracking. The current scanner still performs a full query when the user requests a scan.
- MediaStore generation/version optimization, per-volume identity, removable-storage lifecycle observation, background refresh, and scan progress remain future increments.
- The catalog stores MediaStore-visible metadata only; it does not guarantee access to every file or provider.
- No migration is needed for existing playback history because its SharedPreferences schema is untouched.
- No Gradle build, instrumentation-test execution, APK, emulator, or physical-device validation is claimed.

## Static validation checklist
- [x] Dedicated SQLite database and schema.
- [x] Transactional full snapshot replacement.
- [x] Partial snapshot upsert without destructive deletion.
- [x] Unavailable snapshot is a no-op.
- [x] Database reads/writes are invoked from Dispatchers.IO in MainActivity.
- [x] Device catalog restore occurs on startup.
- [x] Playback history repository remains unchanged.
- [x] SAF folder results remain outside the device catalog.
- [x] Android instrumentation tests added (not executed).
