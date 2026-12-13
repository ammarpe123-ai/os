# OS-P2-011 — Player Screen, Orientation & Touch Interaction UX

Status: Specification complete; Android implementation and device validation pending.
Project: OS Android media player
Branch: redesign/phase-0-architecture
Phase: P2 UI/UX design

## 1. Goal

Define a complete, consistent player experience across portrait and landscape layouts. Preserve proven legacy behaviors while specifying controls, gestures, orientation, lifecycle, accessibility, and recovery.

## 2. Player layout

### Portrait
- Video surface occupies the largest practical area while preserving the chosen resize mode.
- Controls appear as a clear overlay with title/back, playback actions, seek bar, elapsed/remaining time, and access to audio/subtitle/queue tools.
- Secondary controls are grouped in a bottom sheet or focused panel rather than crowding the video.
- System bars are hidden or shown consistently with immersive-mode transitions.

### Landscape
- Video surface receives priority; essential controls remain reachable without covering important content longer than necessary.
- Seek bar and primary actions are arranged for wide layouts.
- Secondary actions use a compact panel or bottom sheet.
- Insets, cutouts, gesture navigation areas, and rounded corners are respected.

Both orientations must support narrow devices, tablets, foldables where practical, and dynamic window resizing. Rotation must not restart playback or lose position, track selection, subtitle state, or queue state.

## 3. Core playback controls

Required controls:
- Play / pause.
- Seek backward and forward.
- Seek bar with current and total duration; unknown/live duration must be represented honestly.
- Previous / next queue item.
- Playback speed with clearly displayed active rate.
- Resize/aspect modes: fit, fill/crop, stretch, and original where supported by renderer.
- Orientation: system/auto, portrait, landscape, and sensor behavior where supported.
- Audio track selection and audio delay where supported.
- Subtitle selection, enable/disable, timing offset, and subtitle-center entry.
- Queue access.
- Touch-control lock and unlock.
- More/options panel for secondary actions.

Every visible action must be functional or visibly disabled with an explanation. No decorative controls that imply unavailable features.

## 4. Gesture contract

Preserve these established behaviors:
- Double-tap left region: seek backward.
- Double-tap right region: seek forward.
- Single-tap center: show/hide player controls.
- Vertical swipe on left region: adjust brightness when permitted by platform.
- Vertical swipe on right region: adjust volume.
- Long-press playback-speed boost may be offered only if it can be implemented consistently and does not conflict with accessibility.

Gesture rules:
- Left always means backward; right always means forward.
- Seek interval is configurable with a sensible default and visible feedback (direction and seconds).
- Gesture zones must be consistent across orientations and mirrored correctly for RTL only where the physical interaction convention requires it; do not reverse temporal direction for RTL.
- Gesture detection must distinguish taps, double taps, drags, and system edge navigation.
- Seek-bar dragging takes priority over background gestures.
- Controls and subtitles should not accidentally trigger gestures.
- Provide a settings route to customize or disable gestures.
- Never make gesture-only actions the sole way to access essential functions.

## 5. Touch lock

- Lock mode blocks playback-surface gestures and control activation while keeping an obvious, deliberate unlock affordance.
- Accidental touches must not unlock it.
- Screen rotation and lifecycle changes must preserve or explicitly reset lock state according to a documented deterministic rule.
- Accessibility services must retain a usable unlock path.
- Do not block system emergency/navigation affordances.

## 6. Playback state and feedback

Represent buffering, preparing, playing, paused, seeking, ended, failed, and recovering states distinctly.
- Show a loading indicator only while the player is actually preparing or buffering.
- Seek feedback must not claim a seek completed until the player reports the resulting position.
- Audio/subtitle track changes show the selected track and failure state when applicable.
- Unsupported codecs or decoder failures must produce actionable, non-technical guidance and preserve a diagnostic detail path.
- A black video surface must not be presented as a successful playback state.

## 7. Lifecycle and continuity

- Preserve playback position, queue, selected tracks, speed, resize mode, and subtitle timing through configuration changes.
- Handle app background/foreground, incoming interruptions, audio focus loss, headset/Bluetooth route changes, and process recreation.
- Save resume position at safe intervals and on meaningful lifecycle transitions without excessive disk writes.
- On process death, restore only state that can be validated against the current media item.
- If the media URI becomes inaccessible, retain history and explain how to restore access; do not silently substitute another file.
- Prevent duplicate playback sessions when returning from external settings or subtitle selection.

## 8. Orientation and display behavior

- Respect system orientation by default unless user selects a player-specific override.
- Manual portrait/landscape choice must not be undone by transient sensor noise.
- Support sensor orientation only when enabled.
- Handle Android multi-window and fold/unfold transitions without assuming fixed screen dimensions.
- Keep playback running during rotation; verify actual lifecycle behavior on target API levels.
- Do not force landscape globally outside the player.

## 9. Subtitle and audio integration

- Provide direct, discoverable access to embedded and external subtitle tracks.
- Display current subtitle language/name and distinguish disabled, unavailable, and loading states.
- Expose timing offset and presentation settings through a dedicated panel.
- Provide AI subtitle entry only when the capability is available for the current media/device; show local/cloud processing disclosure before any optional cloud use.
- Audio and subtitle track switching must not reset playback position.
- The player must remain usable when no subtitle or alternate audio track exists.

## 10. Performance and visual quality

- Controls must animate without blocking decoder/rendering work.
- Auto-hide behavior must be predictable and pause while a user interacts with controls.
- Avoid excessive overlays, expensive blur, or large allocations on low-end devices.
- Thumbnail previews on seeking are optional and must be bounded/cached; disable gracefully when unsupported.
- Preserve frame pacing and audio/video synchronization during control interactions.
- Measure startup time, dropped frames, seek latency, memory, and UI jank on representative low- and high-end devices before making performance claims.

## 11. Accessibility and localization

- All controls have localized labels, state announcements, and adequate touch targets.
- Support TalkBack and keyboard/remote navigation where applicable.
- Provide accessible alternatives to brightness/volume/seek gestures.
- Ensure control contrast over bright and dark video frames.
- Persian RTL layout must not reverse time progression or seek direction.
- Filenames and mixed-script track names must render correctly.
- Support large text without hiding essential controls.

## 12. Acceptance criteria

1. Portrait and landscape layouts expose all required primary actions without overlap.
2. Rotation does not restart playback or lose validated playback state.
3. Double-tap left seeks backward and double-tap right seeks forward.
4. Brightness and volume gestures work in their documented zones and can be disabled.
5. Seek-bar interaction does not conflict with background gestures.
6. Touch lock blocks accidental actions and has a reliable accessible unlock path.
7. Every visible control performs its advertised action or explains why it is unavailable.
8. Track changes and subtitle settings do not reset playback position.
9. Lifecycle interruption and process recreation restore only valid state.
10. No false success state is shown for buffering, decoder failure, or inaccessible media.
11. UI remains responsive on low-end target hardware under playback load.
12. RTL, TalkBack, large text, cutouts, and multi-window are included in validation.

## 13. Validation plan

- Unit tests: gesture arbitration, seek direction, lock state, control visibility timer policy, and playback-state rendering.
- Instrumentation/UI tests: portrait/landscape, rotation continuity, track selection, seek bar, touch lock, and accessibility actions.
- Device tests: Android 8 through current target API, low-end and high-end devices, varied aspect ratios, cutouts, and Bluetooth audio.
- Playback regression: double-tap seek, brightness, volume, fullscreen, touch lock, audio/video sync, and subtitle continuity.
- Performance tests: startup, seek response, dropped frames, memory, and UI jank during playback.

## 14. Explicit non-goals

- No forced landscape outside the player.
- No gesture-only access to essential controls.
- No claim of codec compatibility without actual device/decoder tests.
- No network requirement for local playback.

## 15. Implementation boundary

This document defines UX and acceptance requirements only. It does not claim that Compose screens, Media3 wiring, gesture handlers, orientation handling, builds, tests, APK generation, or physical-device validation have been implemented.
