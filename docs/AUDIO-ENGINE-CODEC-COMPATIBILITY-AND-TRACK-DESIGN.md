# OS Audio Engine, Codec Compatibility & Track Architecture

**Document ID:** OS-P0-009  
**Version:** 1.0  
**Date:** 2026-12-02  
**Status:** Proposed architecture baseline — requires product-owner approval  
**Branch:** `redesign/phase-0-architecture`

---

## 1. Purpose and scope

Define OS audio playback behavior for local video: audio-track discovery and selection, codec/container compatibility, decoder strategy, channel layout and downmix, output routing, volume behavior, playback speed/pitch, optional audio processing, synchronization, diagnostics, resource management and tests.

This is a design contract, not implementation. No codec is claimed to work universally and no decoder, equalizer, audio effect or device benchmark is certified by this document.

OS remains a video-focused local media player. This scope covers audio tracks belonging to video and optional audio-only continuation of a video. A standalone music-library experience remains an open product decision.

Related contracts:
- OS-P0-001/002 product requirements and MX parity.
- OS-P0-003 modular architecture.
- OS-P0-004 domain data and persistence.
- OS-P0-005 playback lifecycle and MediaSession.
- OS-P0-007 AI audio extraction and resource governance.
- OS-P0-008 subtitle track and synchronization behavior.

## 2. Binding requirements and principles

- Playback of supported local media must work without network access.
- Multiple embedded audio tracks and user language selection are P0.
- Track switching must not unexpectedly restart playback; if a platform reprepare is unavoidable, preserve position and playback intent.
- Track metadata must be honest: unknown language/codec/channel information remains unknown.
- Hardware decoding is preferred when supported and stable; a validated fallback may be attempted within a bounded policy.
- Never promise universal codec, container, passthrough or channel-layout support.
- Preserve audio/video synchronization through seek, speed change, track switch, route change and lifecycle transitions.
- Audio focus, calls, headphone disconnect and Bluetooth route changes follow OS-P0-005; this document defines the audio-engine integration boundary.
- Any optional effect must be bypassable and must not make baseline playback depend on the effect engine.
- Avoid clipping, distortion, unsafe output jumps and unexpected speaker playback after headphone removal.
- AI extraction uses a separate authorized local pipeline and must not capture the live output or interfere with playback.
- No audio/video data is transmitted as part of ordinary playback.

## 3. User journeys and controls

### 3.1 Audio-track selection

Track picker displays, where available:
- language tag/name and original label;
- embedded track index/identifier scoped to the current player session;
- codec and channel layout;
- default/forced/accessibility-description flags if exposed;
- selected state and decoder/renderer availability;
- unknown metadata explicitly labelled.

User can choose Auto/Default where appropriate, a specific track, or a supported disabled/off option only when the container and playback semantics allow it. Audio and subtitle selection remain independent.

Selection priority:
1. explicit user choice for this media item;
2. saved preference matching reliable track metadata;
3. user preferred language;
4. valid container default track;
5. first supported track as a clearly disclosed fallback.

Do not infer spoken language from filename alone. If multiple tracks share identical/unknown metadata, show distinguishing technical details rather than inventing labels.

### 3.2 Audio controls

Baseline controls:
- system/media volume through platform volume APIs and audio stream policy;
- mute/unmute where safe and clearly represented;
- playback speed with tested pitch behavior;
- audio delay adjustment if required by user-visible sync correction;
- track selection;
- reset to defaults for optional processing.

Optional advanced controls, capability-gated:
- equalizer bands/presets;
- bass enhancement;
- virtualizer/spatial processing;
- loudness normalization;
- bounded gain/volume boost.

Do not display controls as active if the platform/device cannot honor them. Avoid two independent volume sliders that fight each other: distinguish system output volume from an optional in-player gain control.

## 4. Module boundaries and ownership

| Module | Responsibility | Must not own |
|---|---|---|
| `:core:audio-api` | Track/audio metadata, output route, audio capability, audio-processing settings, typed errors and engine events | Android AudioTrack/Media3 concrete classes |
| `:core:playback-api` | Playback commands/events and stable session track-selection contract | Codec implementation details |
| `:platform:playback` | Media3 player, audio renderer/decoder selection, track groups, AudioFocus and session integration | Feature UI and persistence policy |
| `:platform:audio-output` | Platform route/output capability adapter, volume/effect availability, route events | Player ownership and product policy |
| `:data:audio` | Track preference and audio setting repositories, stable preference matching | Direct platform callbacks |
| `:feature:player` | Track picker, volume/speed/delay/effect UI and diagnostics | Media3 internals or decoder SDK objects |
| `:feature:settings` | User defaults and optional audio-processing preferences | Runtime audio focus state |
| `:platform:ai-local` / `:data:ai-orchestration` | Separate authorized audio extraction for AI | Live playback output ownership |

Playback service owns the active audio renderer and its lifecycle. The output adapter reports route/capability changes. Domain contracts must remain testable without Android framework classes.

## 5. Track metadata and stable selection

Logical AudioTrackInfo fields:
- session-scoped TrackId;
- media reference and current player generation;
- container stream index when available;
- language tag (BCP-47) and label;
- codec/MIME and profile/level when available;
- sample rate, channel count and channel layout when available;
- bitrate when available;
- default/forced/description flags when exposed;
- selection/support state and unsupported reason.

A Media3 track index or group index is not a permanent identifier. Never persist it as a cross-session stable ID.

Preference matching should use a conservative composite of language, role, codec, channel layout, label and stream characteristics. If the match is ambiguous, ask the user or fall back to a safe default; do not silently select a different language.

When a media item is replaced, increment the playback generation. Ignore late track callbacks from the prior generation. A track change must preserve the subtitle selection unless the user explicitly changes it.

## 6. Codec and container compatibility strategy

### 6.1 Compatibility is a measured matrix

Container support does not imply support for every codec inside that container. Codec support depends on:
- Android API level and platform codec implementation;
- device SoC, hardware decoder and firmware;
- codec profile, level, bit depth, sample rate and channel layout;
- Media3 version, renderer configuration and extractor support;
- protected/DRM state and licensing;
- output route and passthrough capability.

Maintain a versioned compatibility matrix with columns:
- container/demuxer;
- audio codec/MIME;
- profile/bit depth/sample rate/channel layout;
- Android API and ABI;
- tested device/OS build;
- decoder selected (hardware/software/platform);
- passthrough vs decoded PCM output;
- result, known defects and fallback behavior;
- test corpus fixture/license.

Unknown combinations must be labelled unverified, not supported.

### 6.2 Candidate formats

The following are evaluation targets, not a blanket compatibility promise:
- AAC family;
- MP3;
- Opus;
- Vorbis;
- FLAC;
- WAV/PCM variants;
- AC-3 / E-AC-3 where platform/device support and licensing permit;
- DTS-family streams only where an authorized compatible decoder is available;
- ALAC and other less common formats subject to extractor/decoder validation.

The exact supported list is established from Media3/platform capability inspection plus a real device test matrix. Do not bundle proprietary codecs or decoder libraries without legal, security, distribution and maintenance review.

### 6.3 Hardware and software decoder policy

1. Query actual decoder capabilities for the stream and target device.
2. Prefer a compatible hardware decoder where it is stable and provides required channel/format support.
3. On initialization/runtime failure, release the failed decoder and attempt one validated alternative where available.
4. Preserve media position, selected track intent, speed, subtitle state and user settings across recovery.
5. If fallback is unsupported or fails, return an actionable error and keep the app stable.
6. Never loop repeatedly between decoders or consume battery in uncontrolled retries.
7. Software decoding is permitted only for tested, licensed, sufficiently performant combinations and must respect resource/thermal budgets.

Hardware acceleration is not automatically best for every malformed stream or device-specific decoder bug. Fallback decisions must be observable and bounded.

### 6.4 Custom codec packages

Custom decoder/plugin packages are out of baseline scope. Any future package requires:
- signed and trusted distribution;
- verified publisher and artifact integrity;
- explicit license and patent review;
- sandboxing/isolation strategy where feasible;
- compatibility matrix and update policy;
- security response and rollback plan;
- user-visible install/remove controls.

No arbitrary decoder binary or codec pack may be loaded from an untrusted source.

## 7. Audio output and channel mapping

### 7.1 Output modes

The engine must distinguish:
- decoded PCM output through Android audio output;
- encoded bitstream passthrough when supported and explicitly selected/appropriate;
- downmixed output to the current route.

Passthrough is device/route/codec dependent and must not be promised. If the route cannot accept the bitstream, use a supported decoded path or report that the selected output mode is unavailable.

### 7.2 Channel layouts and downmix

- Respect declared channel layout rather than assuming channel order from channel count alone.
- Preserve multichannel output when the decoder and route support it.
- Downmix to stereo/mono only when required by output capability or user selection.
- Use validated channel mapping/mix coefficients; avoid accidental center/dialogue loss or phase cancellation.
- Do not silently drop channels.
- Report when output is downmixed and provide technical details in media info.
- Handle channel-layout metadata missing or contradictory by using a safe decoder/platform behavior and marking layout unknown.
- Avoid duplicating channels to simulate surround unless a separately validated effect is enabled.

### 7.3 Sample rate and resampling

- Preserve native sample rate when supported by the output path.
- Resample only when required by the output device/processing chain.
- Avoid repeated conversion between rates in one pipeline.
- Keep timestamps and A/V sync independent of sample-rate conversion.
- Report output format only when actually known; do not confuse source format with output format.

## 8. Volume, gain and optional audio processing

### 8.1 Volume model

Separate:
- system output volume, controlled through Android/platform policy;
- player-level gain, if implemented;
- effect-specific gain such as bass boost, if implemented.

The combined gain must be bounded. A mute action must reliably silence player output without changing the system's global volume unexpectedly.

Never set system volume to maximum as a workaround for quiet content. Do not unexpectedly change volume when starting a video or switching tracks.

### 8.2 Equalizer and effects

Equalizer, bass boost, virtualizer and loudness normalization are optional and capability-gated. Android audio-effect availability and behavior vary by device, output session, API level and vendor.

Rules:
- effects are disabled by default until validated;
- create/release effects with the correct audio session lifecycle;
- detect unavailable/unsupported effects and hide or disable controls honestly;
- avoid stacking duplicate effects or applying processing twice;
- expose a flat/off mode that bypasses all processing;
- presets must be deterministic and reversible;
- persist user intent, not stale platform effect IDs;
- release resources on route/session/player teardown;
- do not attach an effect to another app's audio session.

### 8.3 Clipping and boost safety

Any boost feature must:
- have a conservative maximum gain established through measurement;
- use peak/headroom management where supported;
- prevent integer overflow and invalid gain values;
- detect clipping/distortion in test signals;
- provide immediate off/reset;
- avoid implying medical or hearing-safety guarantees.

If quality degrades, bypass the effect and preserve baseline playback. No fixed boost range is approved until device testing.

### 8.4 Loudness normalization

Normalization is not the same as equalization or dynamic-range compression. Treat it as a separate optional feature. It must not unexpectedly alter dialogue/music balance or apply destructive changes to source media. Metadata-based normalization is preferred where valid metadata exists; analysis-based normalization requires bounded analysis and clear user control. No full-file analysis may block playback startup.

## 9. Playback speed, pitch and synchronization

- Playback speed is a playback-session setting with a validated supported range.
- Pitch behavior must be explicit: pitch-preserving time stretch where supported, or natural pitch shift when selected/required.
- Do not claim pitch preservation on every codec/device.
- If pitch-preserving processing is unsupported or unstable, disclose fallback behavior.
- Speed changes must keep audio and video synchronized and subtitles tied to media time.
- Track switch must preserve current speed unless the user chooses otherwise.
- Audio delay and subtitle delay are separate corrections; never apply one control to both accidentally.
- Store delay in a well-defined integer time unit and apply as a presentation transform, not by rewriting source timestamps.
- Seek and playback generation changes must invalidate stale audio buffers/events.

Audio delay correction is optional until UX and device support are validated; if offered, include a reset and bounded range.

## 10. Audio focus, interruptions and output routes

OS-P0-005 remains the canonical state machine and resume-token authority. This section defines audio-specific obligations only.

- Request/release audio focus at the playback-service boundary using Android-version-appropriate APIs.
- Respect permanent/transient focus loss and duck requests.
- Resume after interruption only if prior playback intent remains valid and no later user action superseded it.
- On wired headset disconnect or Bluetooth route loss, pause or follow an explicit user preference; never unexpectedly continue loudly on speaker.
- On route change, re-evaluate channel layout, passthrough and effect support.
- Preserve track selection and media position when route changes.
- Handle Bluetooth latency/route changes without claiming perfect lip-sync on every device; provide diagnostic information and validated correction only.
- Calls and system interruptions must not be identified by inspecting private call data.
- Route callbacks must be generation-safe and must not crash or recreate the whole application.
- Background playback/notification behavior follows OS-P0-005 and remains subject to Android foreground-service policy.

## 11. AI extraction boundary

AI audio extraction is not an audio output effect and must not capture the player's rendered output.

- AI resolves a separately authorized local source and selected audio track through the media platform boundary.
- Extract/decode only the requested source track; preserve source timestamps and track offsets.
- AI resampling/channel mapping belongs to the AI audio-preparation pipeline (OS-P0-007), not the playback equalizer/output chain.
- AI work must not hold or mutate the active player's audio renderer.
- AI resource use yields to playback and is throttled/paused when output underruns, playback frame drops, thermal pressure or memory pressure occur.
- Cloud processing follows the OS-P0-007 per-job consent gate; ordinary playback never uploads audio.
- Protected/DRM extraction is not bypassed.

## 12. Persistence and preferences

Persist through repositories:
- preferred audio language(s);
- per-video explicit track preference using stable metadata, not transient track index;
- playback speed preference (global and/or per-video only if user-facing scope is approved);
- audio delay correction per video/track if supported;
- optional effect settings and preset;
- output mode preference only where platform allows a stable user choice.

Do not persist:
- Android AudioFocus request objects;
- audio session IDs as permanent identifiers;
- Bluetooth device identifiers without a justified user-facing feature and privacy review;
- transient route objects;
- decoder instances or Media3 track-group indices.

Schema changes must follow OS-P0-004 migration and recovery policy. Unknown or unsupported settings must fall back safely without destructive reset.

## 13. Diagnostics and error model

Typed outcomes include:
- AUDIO_TRACK_UNAVAILABLE;
- AUDIO_CODEC_UNSUPPORTED;
- AUDIO_PROFILE_UNSUPPORTED;
- AUDIO_CHANNEL_LAYOUT_UNKNOWN/UNSUPPORTED;
- AUDIO_DECODER_INIT_FAILED;
- AUDIO_DECODER_RUNTIME_FAILED;
- AUDIO_OUTPUT_UNAVAILABLE;
- AUDIO_FOCUS_DENIED;
- AUDIO_ROUTE_CHANGED;
- AUDIO_PASSTHROUGH_UNAVAILABLE;
- AUDIO_EFFECT_UNAVAILABLE;
- AUDIO_EFFECT_FAILED;
- AUDIO_FORMAT_CONVERSION_FAILED;
- AUDIO_SYNC_OUT_OF_RANGE;
- AUDIO_PROTECTED_CONTENT;
- AUDIO_RESOURCE_PRESSURE.

User-facing diagnostics should identify the likely cause and next step (select another track, disable passthrough/effect, try validated fallback, reconnect output, or use another file). Avoid jargon by default; offer a technical details view for advanced users.

Diagnostics may record codec/MIME, decoder name, sample rate, channel count, API/device class and error category. Do not log raw audio, transcript, full file path, private URI or credentials.

## 14. Performance and reliability

- Audio initialization and processing must not run on the main thread.
- Do not recreate the video decoder for an equalizer UI update unless platform constraints require a documented reconfiguration.
- Bound decoder fallback attempts.
- Avoid simultaneous decoder churn and AI model loading.
- Prioritize audio continuity and A/V sync over AI inference and nonessential scanning.
- Release effects and output resources deterministically.
- Avoid per-frame database reads or allocations in the audio render path.
- No blocking disk/network operation in renderer callbacks.
- Ensure mute, pause and route-loss actions take effect promptly.
- Measure audio underruns, output latency, decoder init time, route-switch recovery, effect overhead, CPU, memory, battery and thermal impact.
- Numeric thresholds must be set from representative device measurements, not assumed.

## 15. Acceptance criteria and test plan

### 15.1 Track and metadata

1. A local file with multiple audio tracks lists all tracks exposed by the extractor.
2. User can switch supported audio tracks during playback.
3. Track switch preserves position and playback intent.
4. Explicit user selection outranks default track metadata.
5. Language preferences match conservatively and do not invent missing language labels.
6. Unsupported tracks are visible as unavailable with a reason where possible.
7. Track selection persists by stable metadata and is re-resolved for a new player session.
8. Stale callbacks from a previous media generation cannot change the current track.

### 15.2 Codec and decoder

9. Versioned codec/container matrix is populated from real target-device tests.
10. Unknown codec/profile combinations are not advertised as supported.
11. Hardware decoder is selected only when capability checks pass.
12. Validated fallback is attempted at most within the bounded retry policy.
13. Decoder failure does not crash the app or enter an infinite retry loop.
14. Software fallback is used only for explicitly tested and licensed combinations.
15. Protected content is not bypassed.
16. Source codec metadata is not confused with decoded output format.

### 15.3 Output and channel layout

17. Stereo output works for supported input combinations.
18. Multichannel output is preserved when decoder and route support it.
19. Downmix to stereo/mono follows tested channel mapping and does not silently drop dialogue channels.
20. Passthrough is exposed only when the codec, device and route support it.
21. Route changes re-evaluate passthrough/downmix safely.
22. Resampling occurs only when required and does not break A/V sync.

### 15.4 Volume and processing

23. Player mute does not unexpectedly alter global system volume.
24. System volume and optional player gain are clearly distinguished.
25. Unsupported equalizer/effect controls are disabled or hidden honestly.
26. Effect creation/release follows audio-session lifecycle without leaks.
27. Flat/off mode bypasses optional processing.
28. Boost processing passes clipping/distortion tests before release.
29. Loudness normalization, if shipped, does not block initial playback or modify source media.
30. Effect failure falls back to clean baseline audio.

### 15.5 Speed, sync and interruptions

31. Supported speed changes preserve A/V sync within measured release thresholds.
32. Pitch-preserving mode is advertised only for validated combinations.
33. Audio delay correction is independent from subtitle delay.
34. Seek, pause/resume and track switch do not replay stale buffers.
35. Audio focus transient/permanent loss follows OS-P0-005 resume-token rules.
36. Headphone disconnect does not unexpectedly continue at high speaker volume.
37. Bluetooth route changes preserve media position and recover without app crash.
38. Output route change does not erase user track preference.

### 15.6 Resource, privacy and device coverage

39. AI processing yields when playback reports underruns or thermal/memory pressure.
40. Ordinary local playback makes no network request containing media/audio.
41. AI extraction does not capture or mutate live rendered output.
42. Audio renderer/effects never block the main thread.
43. Audio output failure leaves the player recoverable and reports an actionable error.
44. Diagnostics exclude raw audio, transcripts, private paths/URIs and credentials.
45. The test matrix covers Android API 26 minimum plus representative constrained, balanced and capable devices, wired/Bluetooth/speaker routes and different channel configurations.

## 16. Open decisions

- Exact container/codec/profile combinations supported at public release.
- Media3 version and extractor/decoder configuration after prototype validation.
- Whether any additional licensed software decoder is required.
- Whether passthrough is exposed or left to platform automatic behavior.
- Whether equalizer, bass boost, virtualizer or normalization ship in first release.
- Maximum safe player gain/boost and clipping policy based on measurements.
- Playback speed range and pitch-preserving implementation.
- Whether audio delay correction is required in first release.
- Default headphone-disconnect behavior preference.
- Per-video versus global track/language/speed preference scope.
- Whether audio-only continuation is included in v1.
- Whether a standalone music library is ever in product scope.
- Numeric audio underrun, latency, CPU, memory, battery and thermal release budgets.
- Test device list, codec corpus and licensing evidence.

Do not silently resolve these decisions or claim support before evidence exists.

## 17. Exit criteria

OS-P0-009 is ready for approval when:
- track selection and metadata contracts are stable;
- codec support is expressed as a measured matrix rather than a blanket promise;
- decoder fallback is bounded, observable and recoverable;
- output route, channel mapping and passthrough behavior are explicit;
- volume/effects cannot destabilize baseline playback;
- speed, pitch, delay and A/V synchronization have measurable acceptance criteria;
- audio focus and interruption behavior align with OS-P0-005;
- AI extraction remains isolated and local playback remains offline;
- failure diagnostics, privacy and resource governance are testable;
- unresolved codec, effect and product-scope decisions remain visible.

---

**Implementation status:** Design only. No codec, decoder, equalizer, audio effect, passthrough path or audio UI was implemented by this documentation change.  
**Build/test status:** No Gradle build, unit test, instrumentation test, codec fixture run, audio-route test or physical-device audio benchmark was executed for this documentation change.
