# OS P2-004 — Player Experience and Playback Controls UX Specification

**Status:** UX specification committed; interactive MagicPath implementation remains blocked by account API quota.  
**Date:** 2026-12-02  
**Branch:** redesign/phase-0-architecture  
**Design baseline:** Approved OS minimal dark design system; Persian RTL; Android 8.0+.

## 1. Goals

Deliver a focused, low-friction playback experience that feels immediate and predictable. The player must keep video content visually dominant, expose frequent controls quickly, and place advanced controls in discoverable secondary surfaces.

This specification defines UX behavior, not a claim that the Android player implementation is complete.

## 2. Player screen structure

### Immersive playback canvas
- Video occupies the available display area using the selected resize mode.
- System bars are hidden in immersive mode and restored through the normal system interaction.
- Overlay controls appear on tap and auto-hide after a short inactivity interval.
- Overlay visibility must not pause playback.
- Video aspect ratio and crop behavior must never silently distort the image.

### Top overlay
- Back action.
- Current media title, truncated safely with access to full filename.
- More/options action.
- Optional playback status when buffering, seeking or recovering.

### Center overlay
- Play/pause control.
- Brief seek feedback when double-tap seeking.
- Buffering indicator only while actually buffering.
- Error state with a clear recovery action.

### Bottom overlay
- Seek bar with elapsed and total time.
- Current position and duration.
- Previous/next media actions when a valid queue exists.
- Playback speed shortcut.
- Subtitle and audio track shortcuts.
- More controls entry.

Controls must adapt to portrait and landscape without covering important video content unnecessarily.

## 3. Gesture contract

Gestures must be consistent, discoverable and disabled or modified when touch lock is active.

| Gesture | Default behavior | Feedback |
|---|---|---|
| Single tap | Toggle overlay visibility | Controls fade in/out |
| Center double tap | Play / pause | Center icon |
| Left-side double tap | Seek backward by configured interval | Negative seek amount |
| Right-side double tap | Seek forward by configured interval | Positive seek amount |
| Vertical drag on left zone | Adjust screen brightness | Brightness indicator |
| Vertical drag on right zone | Adjust media volume | Volume indicator |
| Horizontal drag | Optional seek preview, only if enabled | Preview time / thumbnail when available |
| Pinch | Optional zoom mode if supported by selected resize mode | Zoom state |
| Long press | Optional temporary speed boost; configurable and off unless reliable | Playback speed indicator |

Implementation must prevent accidental conflict between tap, double-tap and drag recognition. Gesture zones should be large enough for one-handed use and must not steal system navigation gestures at screen edges.

### Regression requirements
Preserve the previously working behaviors:
- Double-tap seek forward/backward.
- Brightness and volume gestures.
- Full-screen playback.
- Touch lock.

The earlier reversed-control bug must be explicitly tested: left side always means backward; right side always means forward.

## 4. Seek behavior

- Seek bar supports precise scrubbing.
- Dragging shows target time; commit seek on release unless the chosen interaction design requires live preview.
- Seeking during active playback must not leave the player paused unexpectedly.
- Seeking while paused must remain paused.
- Clamp target positions to valid media duration.
- Unknown duration disables percentage-based seeking and shows a clear unavailable state.
- Very large files and long durations must not overflow time formatting.
- Double-tap seek interval is configurable (default 10 seconds).
- Repeated taps accumulate from the intended timeline position without race conditions.
- If the media source cannot seek, explain this rather than silently ignoring input.

## 5. Playback controls

### Play / pause
- Reflect actual player state, not the last requested state.
- Provide immediate interaction feedback while state transition is pending.
- Audio focus loss and interruptions must update the visible state correctly.

### Queue navigation
- Previous/next only enabled when a queue exists.
- Define behavior for first and last item; no accidental wraparound unless the user enables it.
- Queue order must be visible and editable from a secondary panel.

### Playback speed
- Offer common rates: 0.5×, 0.75×, 1×, 1.25×, 1.5×, 1.75×, 2×.
- Display active speed clearly.
- Restore 1× on explicit user action; do not reset unexpectedly on rotation or subtitle changes.
- Unsupported rates must fail gracefully.

### Resize / aspect modes
- Fit: show the entire frame, possible letterboxing.
- Fill: fill viewport while cropping excess.
- Zoom: user-controlled crop/scale.
- Stretch: available only as an explicit distortion mode with clear labeling.
- Remember preference per user setting or media as designed; do not unexpectedly alter aspect ratio on orientation changes.

### Orientation
- Support system orientation, portrait, landscape and sensor-based behavior as appropriate.
- Rotation must preserve playback position, play/pause state, selected tracks, speed and overlay state where sensible.
- Provide an accessible orientation action.
- Never force landscape when the user has selected portrait lock.

### Touch lock
- Lock prevents playback-affecting gestures and accidental taps.
- Show a clear locked indicator and a deliberate unlock affordance.
- Unlock must remain possible without requiring app restart.
- System back/navigation behavior must remain safe and predictable.

## 6. Audio and subtitle entry points

- Audio and subtitle actions open track selection surfaces.
- Show track language/label and selected state when metadata is available.
- Distinguish embedded tracks from external subtitle files.
- Subtitle settings entry includes synchronization, size, style and encoding options where supported.
- Subtitle selection failure must not stop video playback.
- Track changes must preserve playback position and state.
- When no subtitle exists, offer «افزودن زیرنویس» and, in later AI-enabled stages, «ساخت زیرنویس هوشمند» only when the feature is actually available.

## 7. Secondary player panel

The overflow panel should contain:
- Audio track
- Subtitle track
- Subtitle settings
- Playback speed
- Resize mode
- Orientation
- Sleep timer (only if implemented)
- Playback information / media details
- Player settings

Avoid duplicating every primary control in the overflow panel. Use clear labels and selected values.

## 8. Lifecycle, interruption and recovery

- Incoming call/audio-focus loss: follow Android audio-focus rules; pause or duck according to the interruption type and user settings.
- App background: preserve state and use the supported playback service/session lifecycle.
- Return to foreground: restore controls and state without duplicate playback.
- Screen rotation: no playback restart.
- Decoder failure: show a useful error and offer supported recovery (e.g. try another decoder only if the implementation genuinely supports it).
- File removed/unmounted: stop safely, preserve history, and explain unavailability.
- App process death: restore last known media and position when permitted and valid.
- Audio-only or unsupported video track: show a deliberate fallback rather than a black, unresponsive surface.

## 9. Accessibility and localization

- All controls need meaningful TalkBack labels and state descriptions.
- Minimum touch targets must follow Android accessibility guidance.
- Focus order must be logical in portrait and landscape.
- Controls must remain usable with large font settings.
- RTL must not reverse semantic seek direction: backward remains backward and forward remains forward.
- Mixed-direction filenames and time values must render correctly.
- Do not use color alone to communicate lock, error or active track.
- Provide an option to reduce or disable nonessential animations.

## 10. Performance and quality constraints

- Overlay animation must not cause playback frame drops.
- Gesture handling must not block decoder/rendering work.
- Avoid unnecessary recomposition during playback position updates.
- Seek updates should be throttled for UI rendering while final seek precision is preserved.
- Controls should remain responsive on low-memory devices.
- No arbitrary polling loops; use lifecycle-aware player state observation.
- No visual claim of 4K/HDR/codec support unless verified by device capability and actual playback.

## 11. Acceptance criteria

- [ ] Video remains undistorted in Fit mode.
- [ ] Single tap shows/hides controls without pausing playback.
- [ ] Center double tap toggles play/pause.
- [ ] Left/right double taps seek in the correct direction.
- [ ] Brightness and volume gestures affect the correct system/player values.
- [ ] Tap, double-tap and drag recognition do not conflict in tested scenarios.
- [ ] Seek while playing continues playback; seek while paused remains paused.
- [ ] Rotation preserves position, state, speed and selected tracks.
- [ ] Touch lock blocks accidental gestures and offers a reliable unlock route.
- [ ] Track selection does not restart playback.
- [ ] File removal/unmounted storage produces a recoverable state.
- [ ] Player controls are usable in portrait, landscape, RTL, large text and TalkBack.
- [ ] Performance is measured on low-, mid- and high-tier devices.
- [ ] Existing working playback behaviors are regression-tested.

## 12. Validation plan

Required test matrix:
- Android API 26, 29/30, 33 and 36 representative devices/emulators.
- Portrait and landscape.
- Short clip, long-duration file, variable frame rate and high-resolution sample.
- Slow storage and removable storage where available.
- Rapid repeated seek taps and gesture boundary cases.
- Audio focus interruption and app background/foreground.
- External subtitle present/absent and multiple audio tracks.
- Low-memory device profile.

A successful prototype build is not equivalent to Android integration, APK validation or physical-device acceptance. Those remain separate gates.

## 13. P2-004 delivery note

This specification is committed to the OS redesign branch. The interactive MagicPath update is still blocked by the account's external agent API quota (50/50 calls). No interactive prototype, Android implementation, APK build, automated test run or physical-device test is claimed as completed.
