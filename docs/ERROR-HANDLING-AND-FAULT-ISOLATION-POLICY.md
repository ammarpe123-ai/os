# OS Error Handling and Fault Isolation Policy

**Status:** Accepted foundation policy for the redesign  
**Applies to:** Core contracts, data/platform adapters, playback, library scanning, subtitles, AI and optional media capabilities.

## 1. Purpose

Errors must be distinguishable and actionable. A failure in an optional capability must not unnecessarily interrupt local playback or corrupt user data. The error contract must remain platform-neutral and must not leak private content.

## 2. Boundary contract

- Expected operational failures are returned as OsResult.Failure(OsError).
- Successful absence is represented as a successful nullable/domain result where the API explicitly allows it; it is not an operational failure.
- Cancellation is control flow. Coroutine cancellation must propagate; do not map CancellationException to OsError.
- Programmer errors, violated invariants and unexpected defects must remain visible to tests/crash diagnostics; do not blanket-catch Throwable or convert every exception to Internal.
- Platform adapters translate only known exceptions they can classify. Unknown exceptions may be reported to a crash/diagnostic boundary using privacy-safe metadata, then propagated or handled by the owning fatal boundary.
- Never use exception message text as a stable error code or user-facing message.

## 3. Taxonomy

| Error | Meaning | Default retry hint |
|---|---|---|
| Validation | Invalid user input or command | No |
| NotFound | Requested logical resource is absent | No |
| PermissionDenied | Required Android/user permission is missing or revoked | No; request user action |
| Unsupported | Capability or format is not supported on this device/build | No |
| StorageUnavailable | Volume/source temporarily unavailable | Potentially |
| MediaCorrupt | Media data is malformed or unreadable | No |
| DecoderUnavailable | No permitted decoder path is available | No; alternate path may be attempted separately |
| IoFailure | Transient or classified I/O operation failed | Potentially |
| OperationTimeout | Operation exceeded its deadline | Potentially |
| ProviderUnavailable | Selected AI/provider service is unavailable | Potentially |
| ConsentRequired | Required explicit user consent is absent | No; request consent |
| ResourceLimit | Memory, storage, thermal, battery or processing budget is exceeded | Only after conditions change |
| Internal | Safe generic category for a classified unexpected operational failure | No automatic retry |

Stable OsErrorCode values are for localization, metrics and diagnostics. Dynamic values such as validation reason/resource/provider must be safe identifiers, not user content or file paths.

The isRetryable property is advisory only. Retry requires an idempotent operation, bounded attempts, backoff, cancellation support and a clear user-visible state. Do not retry permission, validation, corruption, unsupported or consent failures automatically.

## 4. Fault isolation and degradation

### Playback — critical path
- Active local playback has priority over scanning, AI, thumbnails and optional effects.
- AI/provider/network failure must never stop local playback.
- A failure that makes the current media undecodable may end that session with a precise error, but must not terminate the app or corrupt library/history.
- Optional decoder/effect paths may fall back only to a known supported path; report the degraded capability accurately.

### Library and scanning
- A single unreadable/unsupported file becomes a per-item ScanIssue; continue with unrelated files.
- Permission revocation or unavailable removable storage is represented as a source/root state, not as deletion of every indexed item.
- Scan cancellation is distinct from failure and must preserve a recoverable snapshot/checkpoint where supported.
- Failed persistence must not be reported as a successful scan completion.

### Subtitles
- Failure to parse one external subtitle must not stop video/audio playback.
- Preserve source subtitle files. Editing/export creates app-owned output and must not overwrite originals by default.
- If a generated subtitle stage fails, keep prior valid subtitle/transcript artifacts and mark the failed stage.

### AI subtitles
- AI jobs are isolated from the playback session and run at lower resource priority.
- On failure, retain valid completed stages only when their provenance/status is explicit; never present partial output as complete.
- Cloud invocation requires explicit consent; ConsentRequired must not trigger a retry.
- ResourceLimit may pause/defer a job or offer a lower-cost model, but must not degrade active playback.

### Optional audio and visual enhancements
- Equalizer, bass boost, visualizer, thumbnail and similar optional paths must fail independently.
- Disable or fall back from the failed enhancement and expose its state; do not crash the player screen.

## 5. Privacy-safe diagnostics

Allowed: stable error code, operation type, app version, device/API capability class, elapsed duration, safe provider/model identifier and opaque correlation ID.

Disallowed in ordinary logs/analytics: absolute paths, content URIs, filenames, media bytes, transcript/subtitle text, personal identifiers, credentials, raw exception messages and full stack traces. Crash diagnostics requiring stack traces must use a restricted crash channel with documented retention/access controls and must not attach media content.

## 6. User-facing behavior

- Localize stable error codes; do not display internal class names or raw exception messages.
- Explain the next actionable step when known (grant permission, choose another file, free storage, select another decoder/provider).
- Distinguish retry, permission request, unsupported format, cancellation and permanent media failure.
- Avoid modal dialogs for recoverable background scan/AI item failures; show issue counts and detail on demand.
- Never claim an operation succeeded when persistence or verification failed.

## 7. Required tests

- Every OsError subtype maps to exactly one stable OsErrorCode.
- Retry hint is true only for the explicitly transient categories.
- Cancellation propagates unchanged through suspend boundaries.
- Unknown/programmer failures are not swallowed by generic catch-all conversion.
- Per-item scan failures do not abort the remaining scan.
- Subtitle/AI/thumbnail/effect failure does not stop local playback.
- Cloud provider is not called without consent.
- Logs/telemetry exclude private media references and content.
- Resource pressure causes bounded deferral/degradation rather than playback starvation.

## 8. Implementation gates

This policy defines contracts, not completed runtime behavior. Each future implementation module must add adapter-specific tests and integration/device tests for its fault boundaries before release.
