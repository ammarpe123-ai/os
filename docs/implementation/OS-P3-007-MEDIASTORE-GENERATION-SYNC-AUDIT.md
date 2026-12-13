# OS P3-007 — MediaStore generation-aware synchronization audit

## Scope
Avoid redundant full MediaStore queries when a prior successful full catalog snapshot is provably unchanged. Protect cached rows when attached storage-volume topology changes.

## Changes
- Added MediaStoreSyncPolicy. It enumerates specific attached external volumes on API 29+, reads each volume's opaque MediaStore version, and reads generation on API 30+.
- Cache skipping requires FULL access, an existing successful full-sync marker, identical attached volume names, and identical non-null version/generation tokens for every volume.
- API 26–28 and API 29 (where generation is unavailable) always scan. PARTIAL access always scans and cannot skip.
- Added SQLite schema v2 table volume_sync_state. The migration preserves all media rows and intentionally forces an initial scan because no legacy tokens are backfilled.
- After a successful FULL-access scan, the new token set is saved transactionally.
- If attached-volume topology changes, the aggregate query is merged as PARTIAL rather than replacing the catalog. This prevents an ejected storage volume from being mistaken for deleted media.
- Added eight policy tests covering unchanged generation, changed generation, version invalidation, partial access, topology change, missing generation, and first scan, plus unsupported-platform topology behavior.

## Important limitations
- The scanner still queries the aggregate VOLUME_EXTERNAL collection whenever a scan is required. This stage skips unchanged aggregate scans; it does not yet query only changed rows.
- A generation change triggers a complete aggregate query because this implementation has no deletion tombstone pipeline. Full re-query keeps deletion reconciliation correct when topology is stable.
- On topology change, unseen rows are deliberately retained. This avoids false deletion on ejection but can leave stale entries for removed media. A later per-volume catalog and availability-state UI are needed to distinguish mounted, ejected, and permanently removed volumes.
- If permission scope changes during a scan, the final scope is rechecked before persistence; partial scope never authorizes a skip.
- No Gradle build, unit-test execution, APK, emulator, or physical-device test was run for this increment.

## Validation status
Source files and test source were fetched back from the target branch after the commits. Static review confirmed the API guards, conservative skip conditions, migration, and scan wiring. Compile/runtime correctness is not established.
