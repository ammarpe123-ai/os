# P3-009 — File availability preflight and non-destructive recovery audit

## Scope
- Add a lightweight open-only probe for local content/file URIs.
- Distinguish confirmed FileNotFoundException, permission denial, transient I/O failure, and unknown provider failures.
- Do not read the video payload, decode media, or probe every item during library scanning.
- Never delete library rows or playback history from a playback-time probe.

## Implementation
- MediaFileAvailabilityProbe opens a read-only ParcelFileDescriptor and closes it immediately.
- The probe is intended for Dispatchers.IO and only validates current provider access at that instant.
- FileNotFoundException maps to MISSING; SecurityException maps to ACCESS_DENIED; IOException maps to IO_ERROR; other failures map to UNKNOWN.
- MainActivity runs the probe before its existing media analyzer for local files. Confirmed missing/denied sources stop before prepare and show an actionable Persian message. IO_ERROR/UNKNOWN are non-destructive and playback continues with a warning.
- Existing Media3 playback errors remain the final authority for decoder/container failures.
- Existing history save path is untouched; no stale index row is deleted by this feature.

## Validation
- Four pure classifier unit tests authored: missing, permission revoked, transient I/O, unknown failure.
- Static read-back required after commit.
- No Gradle build, test execution, APK, emulator, or physical-device validation is claimed unless separately observed.

## Limitations
- A successful descriptor open does not prove that the entire file is readable or decodable.
- Providers may fail after the probe; Media3 error handling still applies.
- The probe is not run over the whole library because doing so would create avoidable I/O and latency.
- Confirmed missing items are not automatically removed; cleanup requires a later authoritative library reconciliation policy.
