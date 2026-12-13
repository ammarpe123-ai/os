# OS-P1-006 — Error taxonomy and fault-isolation policy

## Objective
Make expected failures distinguishable, actionable and safe to report. Define cross-module rules so optional capabilities cannot take down local playback.

## Repository evidence
- :core:common already owns the platform-neutral OsError sealed hierarchy and OsResult.
- Playback and library APIs already return OsResult for expected operational failures.
- Existing error taxonomy only covered validation, not-found, permission, unsupported, storage-unavailable and internal failures.
- The legacy app has not yet migrated to the redesigned API contracts; this task does not claim that migration is complete.

## Implementation
- Expanded OsError with media-corrupt, decoder-unavailable, I/O, timeout, provider-unavailable, consent-required and resource-limit categories.
- Added stable OsErrorCode mapping for diagnostics and localization.
- Added ResourceLimitKind to distinguish memory, storage, thermal, battery and processing-capacity constraints.
- Added isRetryable as a hint only; callers still own bounded retry/backoff and idempotency.
- Expanded JVM tests for stable mapping and retryability.
- Added a cross-module fault-isolation policy document.

## Core rules
- Expected operational failures cross API boundaries as OsResult.Failure.
- Cancellation remains structured-concurrency control flow and must be rethrown/propagated; never convert it into a generic failure.
- Programmer defects and invariant violations must not be hidden as Internal.
- Catch only exceptions a boundary can meaningfully translate; never blanket-catch Throwable.
- Never put raw exception messages, stack traces, paths, URIs, filenames, transcript text or secrets into OsError or ordinary logs.
- Retry only transient, idempotent operations with bounded attempts and backoff. isRetryable is not an automatic retry command.

## Fault isolation policy
- Active local playback is the critical path. AI, scanning, subtitle editing, thumbnail generation and optional audio effects must not block or terminate playback.
- A per-file scan error is recorded as a scan issue and does not abort unrelated files; permission loss for a root pauses/marks that root and requests user action.
- Subtitle parsing/rendering failure falls back to the original/another selected subtitle or no subtitle; video playback continues.
- AI failure preserves source media and existing subtitles; partial transcript output is retained only when explicitly marked partial and reviewable.
- Optional audio effects/decoder enhancements may fall back to a supported baseline path; never silently claim a feature remains active.
- Fatal playback failure affects the current playback session, not the library database or unrelated UI state.

## Validation
- Updated source and test files were fetched from the branch before editing.
- Tests have been authored but not executed.
- No Gradle build, CI run, APK, emulator or physical-device validation was performed.
- Runtime fault isolation is a policy and contract baseline; implementation-specific adapters must enforce it in later playback, scanner, subtitle and AI tasks.

## Acceptance checklist
- [x] Expanded platform-neutral error categories.
- [x] Stable error-code mapping added.
- [x] Retryability hint explicitly bounded by policy.
- [x] Resource-limit reasons are distinguishable.
- [x] Cancellation and programmer-error boundaries documented.
- [x] Fault-isolation rules defined for playback, scan, subtitles, AI and optional effects.
- [x] Focused unit tests authored.
- [ ] Execute JVM tests and Gradle build.
- [ ] Verify fault isolation in real adapters and device tests as those modules are implemented.
