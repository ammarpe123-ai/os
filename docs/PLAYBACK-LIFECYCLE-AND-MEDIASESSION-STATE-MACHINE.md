# OS Playback Lifecycle & MediaSession State Machine

**Document ID:** OS-P0-005  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed baseline — requires product-owner approval  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Purpose

Define the runtime lifecycle and state contract for local video playback before implementation. This document covers player ownership, service/session lifecycle, UI attachment, interruptions, audio focus, rotation, process death, persistence, error recovery and concurrency.

It is a design specification only. No playback service, MediaSession, state machine or device test is implemented by this document.

## 2. Non-negotiable invariants

1. One active playback engine/session per app playback service instance; UI recreation must never create a second player.
2. The playback engine is not owned by an Activity, Compose screen, ViewModel or navigation destination.
3. UI is a client: it observes immutable state and submits commands through `:core:playback-api`.
4. The playback service/platform adapter owns Media3 player, MediaSession, audio focus and foreground-service integration.
5. Local playback must not require network access, account login, AI availability, library scanning or cloud services.
6. Rotation, recomposition and navigation do not implicitly pause, restart or seek playback.
7. Audio focus, noisy-output events, calls and route changes are explicit state transitions, not ad-hoc UI callbacks.
8. Persisted progress is a recovery snapshot, not a high-frequency event log.
9. Process death is not guaranteed to preserve active playback; recovery must be deterministic and honest.
10. Every asynchronous callback/event is scoped to the current playback generation so stale events cannot mutate a newer item/session.

## 3. Ownership and module boundaries

### 3.1 Runtime ownership

- `:platform:playback` owns the concrete Media3 ExoPlayer instance, MediaSession, service lifecycle, audio focus integration and platform callbacks.
- `:core:playback-api` exposes platform-neutral commands, immutable state, typed errors and event contracts.
- `:feature:player` renders the player screen, controls and gestures; it never creates or releases the engine.
- `:data:library` resolves a VideoId to an authorized media source through a storage abstraction; it does not own playback.
- Playback history persistence is called through an interface/use case. The service must not access a database DAO directly.
- `:app` wires implementations and navigation; it does not own playback policy.

### 3.2 Service and session

Recommended implementation direction: a dedicated Android playback service integrating Media3 Player and MediaSession. The exact foreground-service declaration, notification behavior, permissions and restrictions must be validated against each supported Android version and current target SDK.

The service:
- creates at most one player for its active session;
- owns player listeners and maps platform callbacks to domain state;
- exposes transport controls through MediaSession;
- publishes media metadata and playback state to Android system surfaces;
- handles audio focus and noisy-output transitions;
- saves a final progress snapshot on meaningful state changes and teardown;
- releases player/session resources exactly once when service ownership ends.

A screen bind/attach must not be interpreted as ownership. Detaching the screen must not release the player.

## 4. Domain state model

### 4.1 Primary states

| State | Meaning |
|---|---|
| IDLE | No media is loaded |
| RESOLVING | Resolving VideoId to an accessible local source |
| PREPARING | Player is configured and loading media |
| READY_PAUSED | Media is prepared and paused |
| PLAYING | Media is actively advancing |
| BUFFERING | Player is waiting for local read/decoder readiness; no network buffering is expected |
| PAUSED_USER | Paused by explicit user action |
| PAUSED_TRANSIENT | Temporarily paused by interruption/policy |
| SUPPRESSED_DUCKED | Playback continues at reduced volume after focus loss/duck request, if policy and platform behavior permit |
| ENDED | Current item reached end |
| RECOVERABLE_ERROR | Playback failed but may recover after user/system action |
| FATAL_ERROR | Current playback cannot continue without selecting/reloading media |
| RELEASED | Session owner is shutting down; terminal for this instance |

Implementation may map several domain states to Media3's internal state flags, but the public API must preserve meaningful distinctions.

### 4.2 Orthogonal state dimensions

Do not multiply the main state enum into every possible combination. Track orthogonal dimensions separately:
- desired playback intent: PLAY / PAUSE;
- actual engine state;
- interruption reason: NONE / AUDIO_FOCUS_TRANSIENT / AUDIO_FOCUS_LOSS / NOISY_OUTPUT / CALL_OR_SYSTEM / USER_BACKGROUND_POLICY;
- screen attachment: ATTACHED / DETACHED (presentation only);
- audio route: SPEAKER / WIRED / BLUETOOTH / OTHER / UNKNOWN;
- current media identity and playback generation;
- recovery eligibility and error code.

### 4.3 State transition overview

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> RESOLVING: open(VideoId)
    RESOLVING --> PREPARING: source resolved
    RESOLVING --> RECOVERABLE_ERROR: permission or source unavailable
    PREPARING --> READY_PAUSED: prepared
    PREPARING --> BUFFERING: waiting for decoder/readiness
    PREPARING --> RECOVERABLE_ERROR: recoverable failure
    BUFFERING --> READY_PAUSED: ready, desired PAUSE
    BUFFERING --> PLAYING: ready, desired PLAY
    READY_PAUSED --> PLAYING: play
    PLAYING --> PAUSED_USER: user pause
    PLAYING --> PAUSED_TRANSIENT: transient interruption
    PLAYING --> SUPPRESSED_DUCKED: duck policy
    SUPPRESSED_DUCKED --> PLAYING: focus restored
    PAUSED_TRANSIENT --> PLAYING: resume policy permits
    PAUSED_TRANSIENT --> PAUSED_USER: user explicitly pauses
    PLAYING --> ENDED: end reached
    ENDED --> RESOLVING: next item
    READY_PAUSED --> RESOLVING: replace item
    PLAYING --> RESOLVING: replace item
    RECOVERABLE_ERROR --> RESOLVING: retry
    RECOVERABLE_ERROR --> IDLE: dismiss/close
    FATAL_ERROR --> IDLE: close
    IDLE --> RELEASED: service teardown
    ENDED --> RELEASED: service teardown
```

All transitions must be validated in a reducer/state coordinator. Platform callbacks cannot mutate arbitrary UI state directly.

## 5. Command and event contract

### 5.1 Commands

The playback API should define typed commands, at minimum:
- OpenMedia(videoId, startPosition?);
- Play;
- Pause;
- TogglePlayPause;
- SeekTo(positionMs);
- SeekBy(deltaMs);
- SetPlaybackSpeed(speed);
- SetRepeatMode(mode);
- SetShuffle(enabled);
- SelectAudioTrack(trackId);
- SelectSubtitleTrack(trackId or disabled);
- SetVideoScaleMode(mode);
- SetOrientationPreference(mode);
- SkipToNext / SkipToPrevious (when a queue exists);
- Retry;
- Stop;
- CloseSession.

Every command returns or emits a typed outcome. Unsupported operations and invalid values are explicit; do not silently pretend a setting was applied.

### 5.2 Events

Expose immutable events/state updates:
- MediaResolving, MediaResolved;
- PlaybackStateChanged;
- PositionDiscontinuity;
- TracksChanged;
- AudioFocusChanged;
- AudioRouteChanged;
- PlayerError;
- PlaybackEnded;
- SessionAvailable / SessionUnavailable;
- ProgressSnapshotSaved;
- RecoverableActionRequired.

Events carry a session/generation identifier and monotonic event sequence where needed. Ignore callbacks belonging to an older generation after a new item is opened.

## 6. Core lifecycle flows

### 6.1 Open and prepare

1. User selects a VideoId.
2. Playback coordinator increments playback generation and enters RESOLVING.
3. Resolve a currently authorized local MediaReference.
4. If permission/source unavailable, emit a typed recoverable error and preserve existing history.
5. Configure the player with the resolved source and media metadata.
6. Enter PREPARING; wait for prepared/ready callback.
7. Restore a validated resume position if policy allows.
8. Enter READY_PAUSED or PLAYING according to explicit open intent.
9. Publish session metadata and controls.
10. Persist a first meaningful history snapshot after playback starts or state is safely established.

Opening a new item must invalidate callbacks and delayed writes from the previous generation.

### 6.2 UI attach, detach and rotation

- UI attaches to an existing playback session and receives an immediate state snapshot followed by updates.
- UI detach only unregisters presentation observers/listeners.
- Configuration change/rotation must preserve the service player instance and current position.
- Recomposition must not issue OpenMedia again.
- Navigation away follows an explicit product policy; it must not accidentally release the player.
- On reattach, UI requests the latest state instead of relying on stale local state.

### 6.3 Background and foreground

Background behavior must be explicit:
- If the user backgrounds the app while video is playing, continue only when the chosen product behavior and Android foreground-service/PiP rules allow it.
- Otherwise pause according to policy and persist progress.
- PiP is a separate presentation mode; entering/exiting PiP must not create another player.
- The screen may disappear while the service/session remains alive.
- Notification and system media controls must target the same active session.

Do not claim unrestricted background video playback; platform policy and user settings govern the allowed behavior.

### 6.4 Process death and cold recovery

Android may kill the process without a reliable final callback. Therefore:
- persist throttled progress snapshots during playback and on meaningful transitions;
- store media identity, position, duration if known, selected track preferences and last update time;
- on next launch, do not auto-start playback unless the user has explicitly enabled and approved a defined resume behavior;
- show a clear Continue Watching action using the last safe snapshot;
- validate source access and media identity before seeking;
- clamp saved position to current duration when known;
- if source is unavailable, preserve history and explain the required action;
- never rely solely on an in-memory service object or a pending teardown callback.

### 6.5 Service teardown

- Release MediaSession and player exactly once.
- Cancel or detach listeners before releasing their owners.
- Save a final best-effort snapshot without blocking the main thread.
- Clear transient focus/interruption state.
- Ensure no Activity/ViewModel retains a strong reference to the released player.
- A later open creates a new generation and a fresh service-owned player.

## 7. Audio focus, calls and output changes

### 7.1 Audio focus

Define explicit handling for:
- transient focus loss: pause or temporarily suppress according to platform callback and user policy; resume only if playback was previously active and no later user pause occurred;
- permanent focus loss: pause and do not auto-resume without a new user/system-approved action;
- duck request: reduce volume only if supported and safe; otherwise pause;
- focus regain: restore prior volume and resume only if the interruption policy permits.

Track a resume token/intent generation so a user pressing Pause during an interruption prevents later automatic resume.

### 7.2 Noisy output

When wired headphones are disconnected or a Bluetooth route becomes unavailable:
- pause promptly by default to avoid unexpected loudspeaker playback;
- do not auto-route to speaker and continue at full volume without explicit user policy;
- update route state and expose a concise explanation if useful.

Bluetooth route changes, device switching and audio output failures must not crash or reset the media item.

### 7.3 Calls and system interruptions

Respect Android audio-focus/platform signals rather than attempting to identify callers or inspect call content. On transient interruption, pause/duck according to the focus event. After interruption, resume only if prior intent remains PLAY and no explicit user action superseded it.

## 8. Seeking, progress and persistence

- Position is represented in milliseconds using a monotonic playback clock for runtime calculations; wall-clock timestamps are for history/audit only.
- UI progress updates are presentation-rate state, not database writes.
- Persist at a bounded interval and on pause, seek completion, item switch, end and safe teardown.
- Initial proposal: snapshot no more frequently than every 5–10 seconds during active playback, subject to measurement; write immediately on meaningful transitions.
- Debounce repeated seek gestures and persist the final settled position.
- Use transactional upsert for latest PlaybackHistory state.
- Never let a delayed write from an older playback generation overwrite the new item's history.
- Position must be non-negative and clamped to known duration; unknown duration remains unknown.
- Completion threshold and whether to reset resume position after completion remain product decisions.

## 9. Error taxonomy and recovery

| Error class | Example | Expected behavior |
|---|---|---|
| ACCESS_REQUIRED | SAF grant revoked | Stop resolving; explain how to re-authorize |
| SOURCE_UNAVAILABLE | Removable volume absent | Preserve history; mark reference unavailable |
| SOURCE_CHANGED | File replaced or truncated | Re-prepare if safe; otherwise show actionable error |
| UNSUPPORTED_FORMAT | No compatible decoder | Explain limitation; do not claim universal support |
| DECODER_INIT_FAILED | Hardware decoder failure | Attempt validated fallback once where supported |
| DECODER_RUNTIME_FAILED | Decoder crashes mid-playback | Release/recreate engine safely; avoid infinite retry loops |
| AUDIO_OUTPUT_FAILED | Route/device output failure | Preserve media position; allow retry/route change |
| AUDIO_FOCUS_DENIED | Another app owns focus | Remain paused and communicate state |
| CORRUPT_MEDIA | Malformed/truncated file | Fail safely; do not crash app |
| INTERNAL_FAILURE | Unexpected invariant violation | Record redacted diagnostic and recover to safe state |

Every retry must be bounded. Repeated decoder failures must not loop indefinitely or consume battery.

## 10. Concurrency and race-condition safeguards

- All player mutations are serialized through one playback command coordinator/actor on the required player application looper.
- State reduction is deterministic and separately unit-testable.
- Each OpenMedia creates a monotonically increasing generation/session token.
- Async source resolution, metadata extraction and callbacks verify that token before applying results.
- Release is idempotent.
- Listener registration/removal is paired and lifecycle-scoped.
- UI observers receive conflated current state; one slow screen cannot block the player.
- Seek commands during preparation are queued/coalesced with documented last-command-wins behavior.
- Repeated Play/Pause commands are idempotent.
- A service reconnect must attach to the existing session rather than create a second player.
- No database, file I/O, model inference or network request may run on the player application thread.

## 11. API 26+ platform compatibility

The implementation must verify:
- service and foreground-service behavior for the selected target SDK and each Android release;
- notification channel requirements and media notification behavior;
- MediaSession integration and system transport controls;
- Picture-in-Picture availability and lifecycle;
- audio focus behavior and callback APIs by OS version;
- background-start restrictions and foreground-service type requirements where applicable;
- runtime permission changes and media access model differences;
- Bluetooth/audio route callback differences.

Use version-gated platform adapters. Do not scatter SDK checks through feature UI or domain state logic. API 26 is the minimum baseline, not a guarantee that every optional feature behaves identically on every Android version.

## 12. Observability and diagnostics

Record only privacy-safe playback diagnostics:
- session/generation ID (random, ephemeral);
- state transition and stable error code;
- media technical capability summary where safe;
- decoder name/class when available;
- startup-to-first-frame duration;
- dropped-frame and rebuffer/wait counters where meaningful;
- audio focus/route transition category.

Do not log raw file paths, SAF URIs, filenames, transcript text, subtitle contents or private media metadata by default. Diagnostics should be opt-in/exportable with preview and redaction.

## 13. Acceptance test matrix

### Unit/state-machine tests
1. IDLE → RESOLVING → PREPARING → PLAYING happy path.
2. Permission denial does not erase existing history.
3. Old generation callback cannot alter the newly opened item.
4. Repeated Play/Pause is idempotent.
5. User Pause during transient focus loss prevents automatic resume.
6. Permanent focus loss never auto-resumes.
7. Noisy-output event pauses according to default policy.
8. Ended item and next-item transitions are deterministic.
9. Invalid seek positions are rejected/clamped according to contract.
10. Release called twice does not double-release resources.

### Android instrumentation/device tests
11. Rotation while playing preserves one player and current position.
12. Navigate away and back without duplicate engine/session.
13. Background/foreground behavior matches the declared policy.
14. PiP entry/exit reuses the same player when supported.
15. Wired headset unplug pauses without unexpected speaker playback.
16. Bluetooth disconnect and route switch recover safely.
17. Audio focus transient loss/regain follows resume-token rules.
18. Simulated process death recovers from last persisted snapshot without auto-playing unexpectedly.
19. Removable storage removal and reinsertion preserves history and prompts when needed.
20. Decoder initialization failure uses bounded fallback or actionable error.
21. Malformed/zero-byte media fails without crashing service or UI.
22. MediaSession notification/headset/system controls target the current item.
23. Repeated rapid open/close/seek/rotate actions do not leak player instances.
24. Playback remains functional with AI modules unavailable and network disabled.

### Performance and reliability tests
25. Measure open-to-first-frame on representative low-, mid- and high-tier devices.
26. Measure memory and battery impact for long playback sessions.
27. Verify progress persistence frequency and database write volume.
28. Verify no main-thread disk/database/model work during playback.
29. Run extended playback and repeated interruption soak tests.
30. Verify player service teardown and recreation without stale listeners.

Numerical performance thresholds are to be set from device measurements and product-owner approval; do not invent universal thresholds before a representative test corpus and device matrix exist.

## 14. Decisions still open

- Exact background playback default when app is backgrounded outside PiP.
- Whether audio-only continuation is a first-release behavior or a separate mode.
- Exact foreground-service and notification UX for target SDK at release.
- Resume prompt versus optional automatic resume after process death.
- Progress snapshot interval and completion threshold after performance measurement.
- Queue ownership and behavior when the current item becomes unavailable.
- Whether track selections persist per video, per format or per global preference.
- Decoder fallback policy and supported software decoder strategy.
- Whether service is started/bound eagerly or on first playback, subject to Android lifecycle validation.

## 15. Exit criteria

This contract is ready for implementation when:
- service/player/session ownership is unambiguous;
- all public states and commands have deterministic semantics;
- UI attach/detach cannot create or release the engine accidentally;
- interruptions and audio focus have explicit resume rules;
- process-death recovery uses persisted safe snapshots;
- races are guarded by generation tokens and serialized commands;
- API 26+ platform-specific behavior has an implementation checklist;
- unit, instrumentation and soak tests are mapped to acceptance requirements;
- unresolved product choices are recorded rather than guessed.

---

**Implementation status:** Not implemented; specification only.  
**Build/test status:** No Gradle build, unit test, instrumentation test or physical-device playback test was executed for this documentation change.
