# OS Media Library Scanner & Reconciliation Design

**Document ID:** OS-P0-006  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed design baseline — requires product-owner approval  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Purpose and scope

This document defines how OS discovers, indexes, reconciles and presents locally accessible video files before scanner implementation begins.

It is a design contract, not an implementation. It does not claim that a scanner, database, permission flow or device test has been built.

The design must satisfy these product constraints:

- Android 8.0 (API 26) and later.
- Local video playback and library browsing remain usable without network access.
- Discovery is comprehensive within the locations and media Android actually makes accessible to the app; it must never promise access to every path on a device.
- MediaStore and Storage Access Framework (SAF) are complementary discovery sources, not interchangeable APIs.
- The library must preserve favorites, history and user metadata when access is revoked or storage disappears.
- A suspected duplicate must never be silently merged or deleted.
- Scanning must be cancellable, resumable where possible, resource-bounded and never run on the main thread.
- Large libraries must use paging and incremental metadata work.
- The original media files are user-owned and must never be modified or deleted by indexing.

Related contracts:
- `OS-P0-003`: modular architecture and dependency boundaries.
- `OS-P0-004`: VideoId, MediaReference, Folder, ScanRoot, PermissionGrant, ScanSession and ScanIssue data model.
- `OS-P0-005`: playback lifecycle; playback must remain independent from scan lifecycle.

## 2. Core design decisions

1. **Two discovery adapters:** MediaStore indexes media exposed by Android's media provider; SAF traverses only user-authorized document-tree roots.
2. **One library identity:** both adapters feed the same library reconciliation use case. UI does not know which Android API produced an item.
3. **No path-based identity:** names, paths, mount points and provider document IDs are mutable or scoped. They are references, not universal VideoIds.
4. **No destructive absence inference:** an item missing from a partial, failed, permission-limited or interrupted scan is not deleted or marked permanently removed.
5. **Explicit scan scope:** every scan records its source, root, policy, start/end state and completeness evidence.
6. **Incremental by default:** use change signals and persisted observations to avoid repeatedly parsing every file.
7. **Provider-aware traversal:** SAF providers may be slow, remote-backed, incomplete or inconsistent. Traversal must tolerate failures and avoid assuming filesystem semantics.
8. **Separate visibility from access:** hidden, excluded and inaccessible items have different states and user controls.
9. **Bounded resource use:** batch sizes, concurrency, metadata extraction and thumbnail generation adapt to device capacity and thermal state.
10. **User control:** users can add/remove scan roots, exclude folders, retry errors and request a full reconciliation.

## 3. Module ownership and data flow

### 3.1 Ownership

- `:platform:storage` owns MediaStore queries, SAF document operations, Android URI handling, permission checks, volume observation and provider-specific error mapping.
- `:data:library` owns scan orchestration, scan policy, reconciliation, duplicate-candidate decisions, canonical VideoId mapping, indexing transactions and scan diagnostics.
- `:data:database` owns physical persistence, transactions, indexes and migrations.
- `:core:library-api` exposes scan commands, scan state, library queries, folder policy and immutable domain results.
- `:feature:library` and `:feature:home` render state and issue user commands. They must not call MediaStore, DocumentFile, ContentResolver or DAOs directly.
- `:platform:work` may schedule deferrable reconciliation, but it does not own scanner rules or user-visible library truth.

### 3.2 Logical flow

```mermaid
flowchart TD
    UI[Library UI] --> API[Library API / use cases]
    API --> ORCH[Scan coordinator]
    ORCH --> MS[MediaStore adapter]
    ORCH --> SAF[SAF tree adapter]
    MS --> CAND[Normalized media candidates]
    SAF --> CAND
    CAND --> REC[Identity and reconciliation]
    REC --> TX[Transactional library repository]
    TX --> DB[(Persistent library data)]
    ORCH --> DIAG[Scan session and issues]
    DIAG --> DB
    DB --> QUERY[Paginated library queries]
    QUERY --> UI
```

All platform-specific locators remain inside storage/data adapters. Domain objects expose opaque IDs and safe display metadata only.

### 3.3 Required adapter contracts

The exact Kotlin signatures are deferred to implementation, but the contracts must express:

- enumerate candidates for a defined source/scope;
- return stable continuation/checkpoint data where the provider supports it;
- read minimal metadata without opening or decoding the full video;
- verify current access to a reference;
- observe storage/provider availability changes where supported;
- return typed errors (permission denied, provider unavailable, item vanished, unsupported operation, I/O failure, cancellation);
- close cursors and provider resources deterministically;
- support cooperative cancellation.

An adapter must not return raw exception text, private URI strings or absolute filesystem paths as user-facing diagnostics.

## 4. Discovery source strategy

### 4.1 MediaStore

MediaStore is the primary broad-discovery source for videos indexed by Android's media provider.

Expected behavior:
- Query the video collection exposed by the relevant volume(s).
- Include only rows visible under the app's current permissions and Android version.
- Read a minimal projection first: provider ID, display name, MIME type, size, duration, date-added/modified and available volume/bucket metadata.
- Treat columns as nullable and provider-dependent. Missing duration, dimensions or codec data remains unknown; never fabricate values.
- Use ContentResolver queries with deterministic ordering and cursor/batch processing.
- Avoid loading all rows and all metadata into memory at once.
- Reconcile provider rows with existing MediaReference records using provider-scoped identity.
- Refresh detailed metadata and thumbnails lazily or in bounded background work.

MediaStore is not proof that every video file on the device is indexed. Files omitted by the media provider, excluded by Android policy, or stored in protected/app-private locations may not appear.

### 4.2 Storage Access Framework (SAF)

SAF is the user-directed path for folders not represented in the MediaStore result set, and for explicit folder selection.

Expected behavior:
- Ask the user to select a folder using the system document-tree picker.
- Persist only the read (or read/write, if explicitly needed) permission actually granted by Android.
- Verify persisted grants on app startup and before each resumed scan; the database record is not authoritative for live permission.
- Traverse children through provider document APIs, not guessed filesystem paths.
- Handle providers that do not support child enumeration, return null metadata, reorder results, time out or disconnect.
- Store provider document identity as an opaque, provider-scoped reference.
- Avoid assuming every SAF provider represents a local filesystem. A provider may expose cloud-backed content; OS's library contract remains local-media-first and does not promise offline availability for provider content.
- Allow users to remove a scan root without deleting the underlying files or automatically erasing library history.

SAF traversal is inherently more expensive and less uniform than MediaStore. It should be explicit, observable and cancellable.

### 4.3 Combining sources

The same physical video may appear through MediaStore and SAF. The coordinator must normalize both into candidate records and reconcile them using the identity rules in OS-P0-004.

Rules:
- Exact existing provider reference wins.
- Provider IDs are only meaningful within their provider/volume scope.
- Strong metadata evidence may associate a new reference with an existing VideoId only when ambiguity is low and policy allows it.
- Weak or conflicting evidence creates a possible-duplicate candidate; it must not silently merge.
- A duplicate candidate is informational. OS never auto-deletes either file.
- A user decision to merge library records must preserve all references and resolve conflicting metadata/history explicitly.

## 5. Android permission and version behavior

Permission behavior depends on both OS version and target SDK. The implementation must use Android's current permission contract for the configured target SDK and must test actual runtime behavior on supported API levels. Do not hard-code one permission flow for all versions.

| Android version | Design consideration |
|---|---|
| API 26–28 (Android 8–9) | Shared-storage reads generally require the legacy external-storage read permission. SAF grants remain scoped to user-selected trees. |
| API 29 (Android 10) | Scoped storage is introduced. MediaStore access and legacy compatibility behavior depend on target SDK and platform rules. |
| API 30–32 (Android 11–12L) | Scoped storage is enforced for modern targets. SAF tree picker restricts selection of certain roots, including storage roots and protected Android/data and Android/obb locations. |
| API 33 (Android 13) | Granular media permissions replace the broad legacy read permission for modern targets; request video access only when needed. |
| API 34+ (Android 14 and later) | Selected-visual-media access and partial-grant behavior must be handled where applicable. A partial selection is not equivalent to full-library access. |

Implementation rules:
- Request only permissions required for the selected feature and current platform/target combination.
- Explain why permission is needed before requesting it.
- A denied permission must not crash or trap the user in a repeated prompt loop.
- Support “limited/selected access” as a valid state and communicate that the library may be incomplete.
- Re-check permission after returning from Settings, after process recreation and before a scan resumes.
- A permission grant is not permanent proof of access to every previously indexed item.
- Do not use MANAGE_EXTERNAL_STORAGE as a shortcut to bypass scoped-storage design. Any future request for broad file access requires a separate legal, policy, security and product review.
- Do not claim access to Android/data, Android/obb, another app's private sandbox, arbitrary root paths or inaccessible provider documents.
- API 26 compatibility must be verified for every Android API used by the adapters.

The precise manifest and runtime permission implementation is an implementation-stage task after the product owner approves this design.

## 6. Scan roots and user policy

A ScanRoot is one of:
- the app's default MediaStore discovery scope;
- a user-selected SAF tree;
- a future explicitly supported local source.

Each root records:
- source kind and opaque root key;
- display label safe for UI;
- enabled/paused state;
- recursion policy;
- hidden-file policy;
- `.nomedia` policy;
- last successful complete scan time;
- permission-grant association where applicable;
- last known provider/volume state.

User controls:
- add a folder;
- pause/resume a root;
- exclude/include a folder;
- retry a failed root;
- remove a root from OS indexing;
- request a full rescan;
- inspect why a file/folder was skipped.

Removing a root removes the scan configuration and may mark its references out of scope; it does not delete source media. The retention/reconciliation policy must preserve user history and favorites during temporary removal, with any final cleanup being explicit and reversible where feasible.

## 7. Traversal policy: nested folders, hidden files and .nomedia

### 7.1 Nested folders

- Recursive traversal is supported for providers that expose children.
- Traversal uses an explicit queue/stack and bounded concurrency; it must not recurse on the main thread or rely on unbounded call-stack recursion.
- Detect repeated document IDs within a provider scope to avoid cycles or provider loops.
- Do not assume symlink semantics or canonical filesystem paths for SAF.
- A maximum traversal depth, item count or time budget may be used as a safety guard, but hitting a guard must produce a visible “partially scanned / limit reached” issue. Never report a complete scan when work was truncated.
- Defaults and limits must be validated on low-memory devices and representative slow providers before release.

### 7.2 Hidden files and folders

- Hidden status is provider-specific; dot-prefixed names are only a heuristic, not a universal definition.
- Default behavior should avoid surprising users by excluding clearly hidden entries from the ordinary library, while allowing an explicit “show hidden media” option.
- Hidden entries skipped by policy are counted separately from inaccessible entries.
- Changing hidden-file policy triggers a scoped reconciliation, not a destructive reset.

### 7.3 .nomedia

- For MediaStore, honor Android media-scanner behavior; do not assume files excluded by `.nomedia` will be returned.
- For explicit SAF traversal, define and document a consistent policy: default to respecting a `.nomedia` marker in a selected tree, with an explicit user override if product approval permits.
- Marker detection must be provider-safe; if the provider cannot expose marker files reliably, report the limitation rather than infer absence.
- A `.nomedia` change affects visibility/indexing policy, not source-file deletion.

## 8. Scan lifecycle, checkpoints and recovery

### 8.1 State machine

Allowed states:
- QUEUED
- RUNNING
- PAUSE_REQUESTED
- PAUSED
- RESUMING
- CANCELLING
- CANCELLED
- COMPLETED
- COMPLETED_WITH_ISSUES
- PARTIAL_LIMIT_REACHED
- FAILED

Every transition is persisted transactionally with counters and timestamps. Invalid transitions are rejected by the coordinator.

### 8.2 Checkpoint model

A checkpoint is adapter-owned, opaque and versioned. It may contain a MediaStore continuation/order key or a SAF traversal frontier and provider-scoped document IDs.

Requirements:
- Commit discovered candidates and checkpoint progress in bounded transactions.
- Checkpoint only after the corresponding batch has been durably reconciled, so a restart cannot skip uncommitted items.
- Replaying a batch must be idempotent.
- If a provider's continuation token becomes invalid, restart that root safely and rely on idempotent reconciliation.
- Never serialize raw permission tokens or credentials into ordinary scan checkpoints.
- Checkpoint schema changes require versioning and safe invalidation behavior.

### 8.3 Pause, resume and cancel

- Pause stops scheduling new work and allows the current small batch to finish or safely abort.
- Resume verifies permissions, provider availability and checkpoint version before continuing.
- Cancel is cooperative and reaches a terminal CANCELLED state; it must not delete already indexed items.
- User-visible progress distinguishes discovered, indexed, updated, unchanged, skipped, inaccessible and failed counts.
- Progress is approximate until a source provides a reliable total. Do not show a falsely precise percentage for an unbounded SAF provider.
- The UI must remain responsive while scans run.

### 8.4 Process death and reboot

- Persist session state and the last committed checkpoint.
- On process restart, identify sessions left RUNNING/RESUMING and transition them to recoverable PAUSED/QUEUED state.
- Resume only after validating the root and live permission.
- A provider may no longer honor a prior continuation token; restart safely if required.
- WorkManager may be used for deferrable work, but user-visible interactive scans must not depend on a worker surviving indefinitely.
- Reboot, force-stop, battery restrictions and provider unavailability must be treated as ordinary interruption scenarios.

## 9. Incremental scan and reconciliation algorithm

### 9.1 Triggers

- first-run discovery;
- user-requested full scan;
- user-requested scan of one root;
- app resume / permission revalidation;
- MediaStore change signal where available;
- storage-volume attach/detach;
- periodic low-priority reconciliation where product settings and Android background limits permit;
- recovery of an interrupted scan.

Change observers are hints, not a complete event log. A periodic or user-requested reconciliation remains necessary to repair missed changes.

### 9.2 Per-candidate algorithm

1. Validate source scope and current permission.
2. Normalize only safe metadata and an opaque provider reference.
3. Look for an exact provider-scoped MediaReference match.
4. If exact match exists, update observed metadata and last-seen values transactionally.
5. Otherwise evaluate platform identity and conservative metadata matching.
6. If a strong unique match exists, attach a new reference to the existing VideoId.
7. If evidence is weak or conflicting, create a new candidate and a possible-duplicate issue/link.
8. If no match exists, create Video and MediaReference records.
9. Queue expensive metadata extraction and thumbnail generation separately.
10. Commit the batch and checkpoint atomically.

### 9.3 Handling missing items

Absence is actionable only after a successful, complete reconciliation of the exact scope that previously exposed the reference.

- Partial scan, timeout, provider error, permission loss, cancellation or limit reached: do not infer deletion.
- Complete scan with item absent: mark the reference unavailable/possibly removed according to source guarantees; retain Video metadata, history and favorites during a recovery window.
- SAF providers may return incomplete child lists; treat completeness as provider-specific evidence, not an assumption.
- Permanent cleanup requires a separate retention policy and must not silently delete user metadata.
- A user-facing “remove from library” action is separate from deleting the source file.

## 10. Duplicate detection and identity safety

Duplicate handling must prefer false negatives over false merges: showing two possible duplicates is safer than attaching the wrong history or subtitle to a file.

Evidence hierarchy:
1. exact existing provider reference;
2. stable provider identity within the same provider/volume;
3. strong, unique metadata fingerprint in the same source scope;
4. optional content hash, computed only as bounded background work when justified;
5. weak filename/size/time similarity, which is never sufficient for automatic merge.

Rules:
- Filename alone is never identity.
- Size + filename is never identity.
- A matching content hash may show byte equality but does not prove that the user wants two library entries merged.
- Multiple candidate matches remain unresolved.
- Never auto-delete, overwrite or move a source file.
- Preserve all source references when a user explicitly merges library records.
- Record reconciliation provenance so a mistaken merge can be investigated and, where possible, undone.

## 11. Metadata extraction and thumbnails

Separate fast discovery from expensive enrichment.

**Discovery pass:** minimal provider metadata needed to show a useful row and persist identity.

**Enrichment pass:** dimensions, frame rate, codec/container details, richer duration validation, thumbnail and optional technical diagnostics.

Requirements:
- Use platform metadata APIs where possible; avoid decoding full video just to list it.
- Limit concurrent extraction based on available memory, CPU and thermal status.
- Prioritize currently visible items and the first screen of the library.
- Cache thumbnails with a key tied to media reference and revision evidence.
- Cache is disposable; cache loss must not remove library records.
- A malformed file or failed thumbnail must not fail the whole scan.
- Never block first playback while optional enrichment is pending.
- Cancel stale enrichment when the source reference changes or becomes unavailable.

## 12. Large-library query and UI contract

- All library queries are paginated; never load the complete library into Compose state.
- Sorting must be deterministic with VideoId as a stable tie-breaker.
- Search supports Persian/Arabic, Latin and mixed-script names while preserving original display text.
- Search normalization is a separate indexed key and must not rewrite filenames.
- Filters include folder/root, availability, duration, resolution when known, favorites and recently played where approved.
- Folder counts distinguish indexed, hidden-by-policy, inaccessible and failed items when useful.
- The UI exposes scan status and actionable issue summaries without dumping technical exception text.
- Empty states distinguish: no videos found, permission not granted, selected-access scope, scan still running, root unavailable and all items filtered out.
- Paging/search/filter operations must not trigger a full filesystem traversal.
- Use stable keys and avoid reordering visible rows unexpectedly during background reconciliation.

Initial engineering fixture: at least 10,000 indexed records, consistent with OS-P0-004. Final latency and memory thresholds must be measured on target devices before release; do not claim a universal threshold before measurement.

## 13. Failure matrix

| Failure | Required behavior |
|---|---|
| Permission denied | Explain limited access; allow retry/settings or SAF selection; no crash |
| Partial/selected media access | Show scope limitation; do not claim full-library scan |
| SAF grant revoked | Mark root permission-required; retain indexed records |
| Removable storage detached | Mark affected references unavailable; preserve history/favorites |
| Provider offline/slow | Pause or record retryable issue; do not block other roots |
| Provider returns null metadata | Keep fields unknown; continue if identity is sufficient |
| Corrupt/zero-byte video | Index with warning if provider exposes it; playback validation is separate |
| Duplicate candidate | Keep records separate and surface review affordance |
| Process death | Resume from committed checkpoint or restart idempotently |
| Scan cancelled | Preserve committed results; no absence-based deletion |
| Depth/time/item safety guard reached | Mark partial/limit reached and explain scope |
| Database transaction failure | Roll back batch; retain previous checkpoint; report recoverable failure |
| Thumbnail failure | Keep item; retry/skip enrichment independently |
| MediaStore observer missed change | Later reconciliation repairs stale metadata |
| API/provider unsupported operation | Record typed issue and continue other supported sources |

## 14. Performance and reliability validation

No numerical performance claim is approved until measurements exist. The implementation plan must benchmark:

- first discovery time and time-to-first-visible-item;
- time to index 1,000 and 10,000 representative records;
- incremental scan time when no files changed;
- memory peak during MediaStore and SAF scans;
- main-thread frame/jank impact while scanning and scrolling;
- thumbnail decode latency and cache hit rate;
- cancellation latency;
- resume correctness after process death;
- behavior under low storage, low memory and thermal throttling;
- provider-specific latency and error rates.

Test matrix must include:
- API 26/28 legacy permission behavior;
- API 29 scoped-storage transition;
- API 30/32 SAF restrictions;
- API 33 granular video permission;
- API 34+ partial/selected visual-media access where applicable;
- internal shared storage;
- removable SD storage where available;
- multiple SAF providers, including slow and failing providers;
- 10,000+ item synthetic library;
- same-name files in separate folders;
- duplicate MediaStore/SAF exposure;
- hidden files and `.nomedia`;
- revoked permissions, detached storage and process death.

## 15. Acceptance criteria

The scanner design is implementation-ready only when the following tests are specified and pass in implementation:

1. MediaStore discovery returns all videos visible under the current grant and reports limited scope accurately.
2. SAF scan visits all enumeratable children within the selected root, without escaping that root.
3. MediaStore and SAF exposure of the same item reconciles only with reliable identity evidence.
4. Two same-name files in different folders remain distinct.
5. Ambiguous fingerprint matches never auto-merge.
6. A partial or interrupted scan never marks unseen items as deleted.
7. A complete authoritative scan can mark a missing reference unavailable while preserving VideoId and user metadata.
8. Revoked SAF permission blocks access but retains records and offers reauthorization.
9. Selected-media permission is represented as partial scope, not full-library permission.
10. API-specific permission flows work on API 26, 29, 30, 33 and 34+ test devices/emulators.
11. Nested folder traversal handles provider errors and cycles without crashing.
12. Hidden-file and `.nomedia` policy changes cause scoped reconciliation.
13. Pause/resume/cancel transitions are valid and observable.
14. Process death after a committed batch resumes without skipping or duplicating items.
15. Process death before commit safely replays the batch.
16. A stale/invalid checkpoint triggers safe restart rather than data loss.
17. Removing a scan root does not delete source media or silently erase history/favorites.
18. Removable storage detach/reinsert preserves the logical library item when identity is provable.
19. A malformed file or thumbnail failure does not abort unrelated candidates.
20. A 10,000+ item library is paginated and deterministic.
21. Search handles Persian/Arabic, Latin and mixed-script names without altering display text.
22. Scanning and enrichment never run on the main thread.
23. Playback remains usable while a scan runs and when a scan/provider fails.
24. Network disabled does not prevent MediaStore/SAF local discovery or playback of accessible local files.
25. Diagnostics contain no raw private URI, full path, transcript or media content.

## 16. Open decisions for later approval

- Exact default policy for hidden files and `.nomedia` in explicit SAF roots.
- Whether MediaStore is scanned automatically on first launch or after a short onboarding explanation.
- Default inclusion/exclusion of removable volumes.
- User-facing scan concurrency and battery policy.
- Retention duration for unavailable references and scan diagnostics.
- Whether background periodic reconciliation is enabled by default.
- Exact metadata enrichment fields and thumbnail strategy.
- Provider-specific timeout/retry budgets.
- Whether the UI offers a duplicate-review/merge tool in v1.
- Final permission copy and onboarding flow.
- Device performance thresholds after benchmark data is collected.

These decisions must not be silently hard-coded during implementation.

## 17. Exit criteria

OS-P0-006 is ready for product-owner approval when:
- MediaStore and SAF responsibilities are distinct and correctly bounded;
- permissions and partial-access states are represented honestly;
- scan scope and completeness are explicit;
- checkpoints and recovery are idempotent;
- duplicate handling is conservative and non-destructive;
- large-library work is paginated and resource-bounded;
- failure behavior preserves user data;
- acceptance tests cover supported Android versions and provider failure modes;
- all unresolved product policies remain visible as open decisions.

---

**Implementation status:** Design only; scanner code and database schema have not been implemented by this document.  
**Build/test status:** No Gradle build, unit test, instrumentation test or physical-device scan test was executed for this documentation change.
