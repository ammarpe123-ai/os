# OS Diagnostics and Observability Privacy Contract

**Status:** Accepted implementation foundation  
**Scope:** Platform-neutral diagnostic events in `:core:common`; no remote telemetry provider is included.

## Data minimization
- Events use stable enums for event code, severity and component.
- Correlation uses optional opaque operation IDs.
- Attributes use an explicit key allowlist and structured primitive/enum values only.
- Each event is limited to 6 attributes; duplicate keys and negative timestamps/counts are rejected.
- There is no free-form message, filename, media path, content URI, transcript, subtitle, credential, exception, stack-trace or arbitrary string field.
- Do not derive opaque operation IDs from filenames, URIs, account identifiers or content hashes.

## Runtime contract
- `DiagnosticLogger.log` is best-effort, non-blocking and non-throwing by contract.
- `NoOpDiagnosticLogger` is the safe default where no diagnostics implementation is installed.
- `InMemoryDiagnosticLogger` is bounded and process-local; it is intended for tests/development, not persistent telemetry or crash reporting.
- Platform implementations must use bounded queues/buffers and must not perform disk/network I/O on playback-critical threads.
- A diagnostics failure must never change playback, scanning, subtitle or AI operation outcomes.
- Do not add blanket `catch(Throwable)`; concrete adapters must isolate only expected I/O/runtime failures and preserve cancellation/programmer defects.

## Composition
- The logger is injected through the immutable manual application graph.
- Core contracts remain Android-free. Persistent or remote reporting requires a separate reviewed adapter, explicit privacy/retention policy and user-facing disclosure where applicable.

## Verification boundary
This contract and its JVM tests do not establish that production events are currently emitted, persisted, uploaded, or viewed by operators. Those require later adapter implementation and integration/device tests.
