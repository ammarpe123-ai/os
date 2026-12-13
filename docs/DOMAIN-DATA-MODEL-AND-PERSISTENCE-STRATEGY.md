# OS Domain Data Model & Persistence Strategy

**Document ID:** OS-P0-004  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed baseline — requires product-owner approval  
**Repository:** `ammarpe123-ai/lingoplay-android`  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Purpose and decision boundary

This document defines the first domain-level data model for the redesigned OS local-video player and library. It establishes identity, ownership, persistence boundaries, lifecycle behavior, indexing, migration, recovery and privacy rules before implementation.

This is a design contract, not an implemented database. No database engine, schema migration or repository implementation is claimed to exist as a result of this document.

### 1.1 Binding product constraints

- Local video playback must remain available offline and must not depend on database/network services beyond the minimum local runtime.
- The minimum Android target remains API 26.
- The app may index only media locations for which Android grants access.
- Media files are user-owned source assets. OS must not modify or delete them as a side effect of indexing, playback, subtitle generation or cleanup.
- Generated transcripts, translations and subtitle documents are separate assets.
- AI processing is local-first. Cloud processing requires explicit consent for the specific processing operation.
- Permission revocation, removable-storage absence and inaccessible media are states, not proof that the user deleted an item.
- The app must support low-end through high-end devices and large libraries without doing database or filesystem work on the UI thread.

## 2. Data architecture principles

1. **Stable identity over path identity:** a display name or path is mutable and cannot be the primary identity of a media record.
2. **Source versus app metadata:** OS-owned metadata must be separated from metadata read from the source file.
3. **No destructive inference:** an inaccessible item is not automatically deleted; a suspected duplicate is never automatically removed.
4. **Capability ownership:** library, playback, subtitle, AI, preferences and security own their records and write policies.
5. **Explicit provenance:** every derived value should identify its source, extraction time and confidence where applicable.
6. **Recoverable work:** scans and AI jobs must expose lifecycle state and survive ordinary process death where feasible.
7. **Bounded storage:** thumbnails, waveform/cache data and temporary AI artifacts require size limits and cleanup policies.
8. **Versioned persistence:** schema changes use explicit migrations; production data is never silently discarded to make a migration pass.
9. **Privacy by default:** retain only what is needed; do not put media content, transcript text or secrets in routine diagnostic logs.
10. **Platform isolation:** Android `Uri`, MediaStore IDs, SAF document IDs and permission tokens remain in platform/data adapters, not in platform-neutral domain APIs.

## 3. Entity catalogue and ownership

| Entity | Owner | Persistence | Purpose |
|---|---|---|---|
| Video | Library | Durable | One indexed media item with stable OS identity and current availability |
| MediaReference | Platform storage / Library mapping | Durable, refreshable | One or more ways to locate/access the source item |
| StorageVolume | Platform storage | Refreshable snapshot | Internal, removable or provider-backed storage identity/capability |
| Folder | Library | Durable | Logical folder representation and hierarchy |
| ScanRoot | Library | Durable | User-authorized root or MediaStore scan scope |
| PermissionGrant | Platform storage | Durable metadata only | Tracks grant provenance/status; actual Android grant remains platform-owned |
| ScanSession | Library | Durable while useful | Scan lifecycle, counters, cursor/checkpoint and diagnostics |
| ScanIssue | Library | Bounded durable | Per-item or per-root failure reason without sensitive payload |
| PlaybackHistory | Playback | Durable | Last position, completion and last-played information |
| PlaybackPreference | Playback | Durable | Per-video or global playback defaults, if user-selected |
| Favorite | Library | Durable | User's non-destructive favorite state |
| SubtitleDocument | Subtitle | Durable | Embedded/external/imported/generated subtitle asset metadata |
| SubtitleCue | Subtitle | Durable | Text, timing, style and optional speaker/confidence references |
| SpeakerLabel | AI / Subtitle | Durable | Per-video pseudonymous speaker label |
| TranscriptSegment | AI | Durable, user-controlled retention | Recognized speech segment and provenance/confidence |
| AIJob | AI | Durable | User-requested processing job and lifecycle |
| AIJobStage | AI | Durable, bounded | Stage progress, retry and failure state |
| UserSettings | Preferences | Durable | Typed application settings |
| VaultEntry | Security | Durable, protected | Metadata for protected content; secrets/keys are stored separately and securely |

Ownership is logical. Physical tables may live in one database file, but writes must pass through the owning capability's repository/use cases. A shared database does not grant every module permission to write every table.

## 4. Identity strategy

### 4.1 Video identity

Each indexed video receives an OS-generated immutable identifier (`VideoId`, opaque UUID/ULID-style string). It is never derived solely from:
- filename,
- absolute path,
- file size,
- modified timestamp,
- MediaStore row ID,
- SAF document ID,
- content hash.

A URI/path can change while the user's logical library item remains the same. Conversely, two distinct files can have identical names, sizes or even byte content and still be distinct user-visible items.

### 4.2 Media references

A Video may have zero or more MediaReference records over its lifetime. Each reference contains:
- reference ID;
- owning VideoId;
- source kind: MEDIA_STORE, SAF_DOCUMENT, APP_PRIVATE, or OTHER_SUPPORTED_LOCAL;
- opaque platform locator, stored only in the platform/data layer;
- optional volume/provider identity;
- last verified timestamp;
- access state: AVAILABLE, TEMPORARILY_UNAVAILABLE, PERMISSION_REQUIRED, SOURCE_REMOVED, INVALID_REFERENCE, UNKNOWN;
- last successful metadata observation.

Do not expose raw Android URI strings as domain identifiers or log them. A domain-facing `MediaLocationId` references the adapter-managed record.

### 4.3 Reconciliation and matching

When a scan rediscovers an item:
1. Prefer an exact match to a previously known platform reference that is still valid.
2. Otherwise use a platform-supported stable identity when available and scoped correctly.
3. Otherwise compare a conservative fingerprint composed of normalized metadata (duration, size, dimensions, modified time, container/codec hints) and source scope.
4. If ambiguity remains, create a candidate/new item and surface a possible duplicate rather than silently merging records.
5. A content hash may be computed only as an optional background operation, with resource limits and user privacy considered. It is not required for initial discovery.

Matching confidence must be explicit: EXACT_REFERENCE, PLATFORM_IDENTITY, STRONG_METADATA, WEAK_METADATA, or UNRESOLVED. Only exact/strong identity may be eligible for automatic reference reconciliation. Weak matches require review or remain separate.

### 4.4 Rename, move, removal and reinsertion

- Rename/move within an authorized provider: update the MediaReference and observed metadata; preserve VideoId, history, favorite and subtitle associations when identity is sufficiently established.
- Removable volume absent: mark affected references TEMPORARILY_UNAVAILABLE or SOURCE_REMOVED according to evidence; retain user metadata.
- SAF grant revoked: mark reference PERMISSION_REQUIRED; never attempt access until the user grants access again.
- File deleted: mark unavailable after a successful authoritative reconciliation of the relevant scan scope; retain the record for a configurable recovery/cleanup period.
- Reinserted storage: reconcile using provider/volume identity and conservative matching; do not assume a new mount path means new content.
- If identity cannot be safely re-established, retain the old unavailable record and create a new record rather than attaching old history to the wrong file.

## 5. Proposed logical schema

The following is a logical schema, independent of Room/SQLite syntax. Exact SQL types, constraints and indices belong in the implementation ADR and database migration files.

### 5.1 Video

| Field | Type / rule | Notes |
|---|---|---|
| video_id | opaque stable ID, primary key | Generated by OS |
| display_name | text, non-null | Last known filename/title; not identity |
| mime_type | nullable text | Parsed/observed |
| duration_ms | nullable integer >= 0 | Unknown remains null |
| size_bytes | nullable integer >= 0 | Last observed size |
| width_px / height_px | nullable integer >= 0 | Parsed metadata |
| frame_rate | nullable real >= 0 | Unknown remains null |
| resolution_label | derived, not authoritative | Never persist as sole source |
| date_added_at | timestamp | First indexed by OS |
| date_modified_at | nullable timestamp | Source timestamp if available |
| last_seen_at | nullable timestamp | Last successful scan observation |
| availability | enum | Derived from references and permissions |
| metadata_version | integer | Supports parser refresh |
| created_at / updated_at | timestamps | OS record lifecycle |

Do not store a fabricated duration, codec or resolution when the platform parser cannot determine it.

### 5.2 MediaReference

| Field | Type / rule | Notes |
|---|---|---|
| reference_id | primary key | Stable app ID |
| video_id | foreign key | Video owner |
| source_kind | enum | MEDIA_STORE / SAF_DOCUMENT / APP_PRIVATE |
| locator_key | opaque encrypted/encoded adapter value | Never domain-visible |
| volume_key | nullable opaque ID | No raw mount path in domain |
| provider_key | nullable opaque ID | SAF/provider scope |
| access_state | enum | As defined above |
| is_primary | boolean | At most one active primary reference per video |
| last_verified_at | nullable timestamp | Last successful open/stat |
| observed_name | nullable text | Provider-reported name |
| observed_size_bytes | nullable integer | Last observation |
| observed_modified_at | nullable timestamp | Provider timestamp |
| created_at / updated_at | timestamps | Lifecycle |

Unique constraints must be scoped to provider/source identity; a globally unique filename or path is invalid.

### 5.3 Folder and ScanRoot

Folder fields:
- folder_id (primary key);
- parent_folder_id (nullable self-reference);
- storage_scope_id (opaque);
- display_name;
- relative_display_path (presentation only; not identity);
- availability;
- last_seen_at;
- user_hidden (boolean);
- scan_excluded (boolean);
- created_at / updated_at.

ScanRoot fields:
- scan_root_id (primary key);
- source_kind;
- opaque root locator in platform adapter;
- display_label;
- enabled;
- recursive_policy;
- include_hidden_policy;
- include_nomedia_policy;
- last_successful_scan_at;
- permission_grant_id (nullable);
- created_at / updated_at.

The app must not persist a SAF grant token as if it were an ordinary string setting. Store only the minimum opaque reference/metadata required to reconnect to Android's persisted permission mechanism.

### 5.4 PermissionGrant

Fields:
- permission_grant_id;
- source_kind;
- opaque provider/root key;
- grant_kind (read / read-write where applicable);
- granted_at;
- last_verified_at;
- state (VALID, REVOKED, UNKNOWN);
- platform_version_at_grant (diagnostic only).

The database is not the authority for whether Android currently permits access. The storage adapter must verify the live grant before access. Do not store credentials, access tokens or private keys in this table.

### 5.5 ScanSession and ScanIssue

ScanSession fields:
- scan_session_id;
- scan_root_id (nullable for a global MediaStore reconciliation);
- trigger (FIRST_RUN, MANUAL, CHANGE_RECONCILIATION, SCHEDULED, RECOVERY);
- state (QUEUED, RUNNING, PAUSED, CANCELLING, CANCELLED, COMPLETED, COMPLETED_WITH_ISSUES, FAILED);
- started_at / updated_at / finished_at;
- checkpoint (opaque, adapter-owned and safely resumable);
- counters: discovered, added, updated, unchanged, skipped, inaccessible, failed;
- cancellation_requested;
- error_code (nullable stable code).

ScanIssue fields:
- scan_issue_id;
- scan_session_id;
- optional video_id / reference_id;
- issue_code;
- recoverability (RETRYABLE, USER_ACTION_REQUIRED, PERMANENT_FOR_SCOPE, UNKNOWN);
- first_seen_at / last_seen_at;
- occurrence_count;
- safe_message_key.

Do not store full exception dumps, private URI values or media contents in ordinary scan diagnostics.

### 5.6 PlaybackHistory and Favorite

PlaybackHistory:
- video_id (primary/foreign key);
- last_position_ms >= 0;
- last_duration_ms nullable;
- last_played_at nullable;
- completed_at nullable;
- play_count >= 0;
- playback_speed nullable;
- selected_audio_track_key nullable;
- selected_subtitle_document_id nullable;
- updated_at.

Persist position with throttling and on meaningful lifecycle events; do not write every rendered frame or every progress tick. Position must be clamped to known duration when safe. A completion threshold is a product setting/ADR, not an arbitrary hard-coded assumption.

Favorite:
- video_id + user_profile_id (or a single-user scope in v1);
- created_at;
- optional user_note or custom_order only if product scope approves it.

Favorite state is app metadata and never changes the source file.

### 5.7 SubtitleDocument and SubtitleCue

SubtitleDocument:
- subtitle_document_id;
- video_id;
- origin (EMBEDDED, EXTERNAL_FILE, IMPORTED, AI_GENERATED, USER_CREATED);
- language_tag (nullable BCP-47);
- display_label;
- format (SRT, VTT, ASS, SSA, OTHER_SUPPORTED);
- source_reference_id (nullable);
- parent_document_id (nullable; e.g. translation derived from transcript);
- content_storage_kind (EXTERNAL_REFERENCE, APP_PRIVATE_FILE, DATABASE);
- content_locator (opaque adapter reference);
- is_original (boolean);
- is_user_edited (boolean);
- created_at / updated_at.

SubtitleCue:
- cue_id;
- subtitle_document_id;
- sequence_number;
- start_time_ms >= 0;
- end_time_ms > start_time_ms;
- text;
- optional style payload with a versioned schema;
- optional speaker_label_id;
- optional confidence;
- optional uncertainty_flags;
- created_at / updated_at.

Cues must be validated for non-negative time, valid end/start order, stable ordering and format-specific constraints. Overlap may be valid in some subtitle formats; do not globally reject it without format-aware rules.

### 5.8 SpeakerLabel and TranscriptSegment

SpeakerLabel:
- speaker_label_id;
- video_id;
- stable per-video label (e.g. Speaker 1);
- optional display color token;
- attribution_confidence summary;
- created_at / updated_at.

Speaker labels are pseudonymous labels for diarization within one video. They must not claim to identify a real person or link identities across unrelated videos.

TranscriptSegment:
- transcript_segment_id;
- ai_job_id;
- video_id;
- start_time_ms / end_time_ms;
- recognized_text;
- detected_language_tag;
- optional speaker_label_id;
- speech_confidence;
- speaker_confidence;
- uncertainty_flags;
- model/provider provenance;
- created_at.

Raw audio chunks and intermediate tensors are temporary artifacts by default, not durable records.

### 5.9 AIJob and AIJobStage

AIJob:
- ai_job_id;
- video_id;
- source_audio_fingerprint (non-reversible where feasible; not a media copy);
- requested_output_language;
- source_language_mode (AUTO or explicit);
- execution_mode (LOCAL or CLOUD_CONSENTED);
- consent_record_id (required for cloud);
- state (QUEUED, WAITING_FOR_RESOURCES, RUNNING, PAUSED, REVIEW_REQUIRED, COMPLETED, COMPLETED_WITH_WARNINGS, CANCELLED, FAILED);
- created_at / started_at / updated_at / finished_at;
- model_id / model_version / provider_id;
- output_subtitle_document_id;
- failure_code.

AIJobStage:
- stage_id;
- ai_job_id;
- stage_type (AUDIO_EXTRACTION, VAD, ASR, LANGUAGE_ID, DIARIZATION, ALIGNMENT, TRANSLATION, COMPOSITION, VALIDATION);
- state;
- progress_fraction nullable 0..1;
- attempt_count;
- started_at / finished_at;
- error_code;
- checkpoint_ref (opaque temporary reference).

Cloud consent must be recorded with scope, purpose, timestamp, provider, data categories and withdrawal behavior. Consent is not implied by enabling AI generally. A cloud job must be blocked if the required consent record is absent or invalid.

### 5.10 UserSettings and VaultEntry

UserSettings are typed key/value records or a typed preference store with explicit schema version. Examples: theme, default subtitle language, preferred library layout, scan policy, playback gestures, default orientation and accessibility preferences.

VaultEntry contains only protected-content metadata and an encrypted content reference. Encryption keys, recovery secrets and authentication material must never be stored as plaintext in ordinary app tables or logs. Vault cryptography and key lifecycle require a separate security design and review before implementation.

## 6. Relationships

Logical relationship summary:
- Video 1—N MediaReference.
- Video 1—N PlaybackHistory events (or 1—1 latest-state projection plus bounded event history if analytics/recovery requires it).
- Video 1—N SubtitleDocument.
- SubtitleDocument 1—N SubtitleCue.
- Video 1—N SpeakerLabel.
- SpeakerLabel 0—N SubtitleCue and TranscriptSegment.
- Video 1—N AIJob.
- AIJob 1—N AIJobStage and 1—N TranscriptSegment.
- ScanRoot 1—N ScanSession.
- ScanSession 1—N ScanIssue.
- Folder 1—N child Folder; Folder 1—N Video association through MediaReference/observed location mapping.
- PermissionGrant 0—N ScanRoot.

Avoid a rigid assumption that a video has only one path, one subtitle or one AI job.

## 7. Persistence technology decision (ADR-007 candidate)

**Status: OPEN. Room is a candidate, not an approved selection.**

Evaluation criteria:
- API 26 compatibility and stable Android support.
- Transactional integrity and foreign-key enforcement.
- Migration tooling and testability.
- Query performance for large libraries, paging and indexed search.
- Compatibility with Kotlin coroutines/Flow.
- Ability to recover from interrupted writes and detect corruption.
- Operational complexity, binary size and dependency maintenance.
- Test support for in-memory and on-disk databases.

Candidate direction:
- Room over SQLite is the leading candidate because it provides typed DAOs, schema export, compile-time query validation and migration tests.
- Direct SQLite remains a valid fallback if Room introduces material limitations.
- DataStore is suitable for small typed preferences, not relational media-library records.
- No persistence technology should be accepted solely by familiarity; ADR-007 must record evidence and a decision.

## 8. Indexing and query performance

- Index foreign keys and common filters: availability, folder/scope, display name search key, date added/modified, duration, last played and favorite state.
- Use paginated queries for large libraries; do not load the full library into memory.
- Use stable sort keys and a deterministic tie-breaker (VideoId) to prevent items jumping between pages.
- Normalize search keys separately from display names; preserve original Unicode text and support Persian/Arabic, Latin and mixed-script search.
- Search normalization must not destroy the original filename or alter displayed spelling.
- Keep expensive metadata parsing and thumbnail generation off the main thread.
- Thumbnail cache keys include source identity and a media revision/fingerprint so a changed file does not keep a stale thumbnail.
- Cache is disposable and rebuildable. Database records and source files must not depend on cache existence.
- Large-library acceptance tests must include at least 10,000 indexed records as an initial engineering fixture; the final target and performance thresholds require device measurements.

## 9. Deletion, cleanup and retention policy

| Data | Default policy |
|---|---|
| Original video/audio files | Never delete or modify automatically |
| External subtitle source | Never edit/delete automatically |
| Generated subtitle/transcript | Keep until user deletes or an explicit retention policy is approved |
| Playback history | Retain until user clears history or removes app data |
| Favorite and organization metadata | Retain through temporary source unavailability |
| Scan sessions/issues | Keep recent bounded history; prune old diagnostics after a defined period |
| AI temporary files | Delete after job completion/cancellation unless needed for safe resume; enforce size/time bounds |
| Thumbnails/cache | Evictable under storage pressure |
| Cloud consent audit record | Retain only as long as needed to demonstrate and enforce consent; policy to be finalized |
| Vault secrets/keys | Separate secure lifecycle; never included in ordinary cleanup |

A user-initiated “remove from library” operation must be distinct from “delete source file”. The UI must clearly identify which action is being taken. The default action is removal from the OS index only.

## 10. Migration, backup and recovery

### 10.1 Schema migration

- Every released schema has an integer version and exported schema definition.
- Every version transition has an explicit, deterministic migration.
- Destructive migration is forbidden for production user data.
- Migration tests cover representative prior-version databases, empty databases and malformed/partial data.
- Migrations must be transactional where supported.
- If migration fails, preserve the original database and enter a recoverable diagnostic path; do not repeatedly overwrite the only copy.
- Database downgrade behavior must be explicit. Unsupported downgrade must not silently erase user data.

### 10.2 Backup and restore

Backup scope is not finalized. Candidate user-facing backup should include app-owned metadata (favorites, history, settings and user-created/generated subtitle assets where selected), not source media by default.

Any export must:
- be user-initiated and clearly scoped;
- avoid exporting platform permission tokens as if they were portable;
- identify external media references as potentially needing relinking;
- protect sensitive/private-vault metadata;
- validate schema/version/checksum on restore;
- never overwrite source media without explicit user action.

### 10.3 Corruption and interrupted operations

- Use database transactions for multi-record state changes.
- Keep scan checkpoints idempotent and safe to replay.
- Use atomic temporary-file write + rename for generated subtitle exports where supported.
- Detect database open/integrity errors and preserve diagnostic codes without leaking private content.
- Recovery must prefer preserving user data over silently resetting the database.
- A corrupt cache can be deleted and rebuilt; a corrupt primary database requires backup/restore or a guided recovery flow.

## 11. Privacy and security classification

| Class | Examples | Handling |
|---|---|---|
| Public app metadata | App version, generic capability state | May appear in non-sensitive diagnostics |
| Local personal metadata | Filenames, folders, history, favorites | On-device by default; redact from routine logs |
| Media-derived content | Transcript, subtitle text, speaker labels | On-device by default; cloud only with explicit scoped consent |
| Sensitive protected metadata | Vault entry names, private media references | Minimize exposure; avoid notifications/logs that reveal content |
| Secrets | Encryption keys, recovery credentials, auth material | Never in ordinary database/preferences/logs; use platform-backed secure mechanisms |

No telemetry or crash report should include raw transcript text, source URI, full file path, private filenames or authentication/consent secrets by default.

## 12. Failure and edge-case rules

| Scenario | Required behavior |
|---|---|
| SAF permission revoked | Mark affected reference permission-required; retain metadata/history |
| Removable storage disconnected | Mark unavailable; preserve user data |
| Same video discovered through MediaStore and SAF | Reconcile only with reliable identity; otherwise surface duplicate candidate |
| File renamed | Preserve VideoId when identity is reliable; refresh display metadata |
| File moved across providers | Create/reconcile new reference; preserve associations only when identity is strong |
| Same filename in two folders | Treat as separate candidates unless identity proves otherwise |
| Zero-byte or malformed file | Index with parse/availability warning; do not crash scan |
| Duration/metadata unavailable | Keep null/unknown, not zero or guessed |
| Duplicate content | Flag candidate; never auto-delete |
| App process killed during scan | Resume/restart idempotently; counters remain consistent |
| App process killed during AI job | Restore resumable state or mark stage retryable; do not corrupt completed stages |
| User cancels AI | Stop safely; retain or remove intermediate data according to explicit cleanup policy |
| Cloud consent withdrawn | Block new uploads; cancel pending cloud work where possible; document provider-side deletion limitations |
| Database migration interrupted | Preserve old data and retry/recover transactionally |
| Clock/timezone changes | Store instants consistently; format local time only in UI |

## 13. Acceptance tests before implementation approval

The data contract is not ready for implementation until tests/specifications cover:

1. Stable VideoId across a verified rename.
2. Same filename in distinct folders remains distinct.
3. MediaStore + SAF discovery does not create duplicates when identity is provable.
4. Ambiguous matches are not silently merged.
5. Revoked SAF access retains video metadata, favorite and history.
6. Removable storage removal/reinsertion does not erase the library record.
7. Source deletion is distinguished from “remove from library”.
8. Playback progress writes are throttled and recover after process death.
9. Subtitle cues reject invalid timestamps but support format-valid overlaps.
10. Generated translation remains separate from original subtitle.
11. Speaker labels remain scoped to one video and uncertain attribution remains unknown.
12. Cloud AI job cannot start without valid explicit consent.
13. AI job cancellation/retry does not corrupt completed stages.
14. Migrations preserve representative user databases without destructive fallback.
15. 10,000+ item queries remain paginated and deterministic on target devices.
16. Unicode/Persian/Arabic mixed filenames remain searchable and unchanged for display.
17. Cache eviction does not remove source records or user metadata.
18. Database corruption path does not silently reset user data.

## 14. Decisions still open

The following must remain open until evidence and owner approval:
- ADR-007: Room versus direct SQLite.
- Whether latest playback state is stored as a projection only or alongside bounded event history.
- Exact media identity/fingerprint policy for each provider.
- Scan diagnostic retention duration and maximum issue count.
- Whether user profiles/multiple profiles are needed in v1.
- Backup/export scope and encryption model.
- Vault schema and secure key lifecycle.
- Full-text search implementation and minimum library performance target.
- Exact cleanup policy for interrupted AI temporary artifacts.
- Cloud consent audit retention and provider deletion guarantees.

## 15. Exit criteria for this document

OS-P0-004 is ready for approval when:
- every persistent entity has a clear owner;
- identifiers do not rely on mutable filenames/paths;
- source files and app-generated assets are clearly separated;
- permission loss and removable media are modeled as recoverable states;
- migration/recovery rules prohibit silent destructive reset;
- privacy classes and retention rules are explicit;
- open technology decisions are honestly marked open;
- architecture and product requirements remain consistent.

---

**Implementation status:** Not implemented. This document defines a proposed contract only.  
**Build/test status:** No application build or runtime test was executed as part of this documentation task.
