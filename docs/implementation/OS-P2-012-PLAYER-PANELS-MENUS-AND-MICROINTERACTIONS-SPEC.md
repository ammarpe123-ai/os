# OS-P2-012 — Player Quick Panels, Menus & Micro-interactions UX

Status: Specification complete; Android implementation and device validation pending.
Project: OS Android media player
Branch: redesign/phase-0-architecture
Phase: P2 UI/UX design

## 1. Goal

Specify the secondary player surfaces and small interactions that make the player coherent and efficient without crowding the video. Every panel, menu, dialog, snackbar, and transient indicator must have a defined trigger, dismissal rule, state, and accessibility behavior.

## 2. Quick settings panel

Provide a compact, contextual panel reachable from the player controls. Group actions by task:
- Picture: resize mode, orientation, display options where supported.
- Playback: speed, sleep timer if implemented, repeat mode.
- Audio: audio track, channel/output options only when supported, audio delay where supported.
- Subtitles: track selection, enable/disable, timing, appearance, subtitle center.
- Queue: current item, next items, reorder and remove where allowed.

Only show actions relevant to the current media and device. Unsupported actions should be hidden or disabled with a concise explanation, never presented as working controls.

## 3. Panel behavior

- Panels open from a predictable anchor and remain within safe display insets.
- Use bottom sheets on compact screens when appropriate; use anchored popovers or side panels on wider layouts.
- One modal surface at a time. Opening a new modal surface dismisses or replaces the prior one deterministically.
- Tapping outside, Back, and explicit close follow consistent dismissal behavior.
- Do not dismiss a panel while the user is interacting with a slider, text field, or scrollable content.
- Preserve unsaved edits only when the panel explicitly supports draft state; otherwise clearly apply or cancel.
- Panel transitions must not pause or restart playback unless the action itself requires it.

## 4. Menus and action hierarchy

- Primary playback actions remain on the main overlay.
- Secondary and infrequent actions live in clearly named menus.
- Destructive actions require confirmation and describe the exact target and consequence.
- Menu ordering is stable and grouped by user intent, not implementation module.
- Avoid nested menus deeper than necessary.
- Icons must have text labels where meaning is not universally clear.
- No dead-end menus: every panel has a clear close/back route.

## 5. Track selection surfaces

Audio and subtitle selectors must show:
- Track name/language when known.
- Embedded vs external source where relevant.
- Selected state.
- Disabled/no-track state.
- Loading or selection failure where applicable.

Selecting a track must preserve playback position and queue. A track change is complete only after the playback engine confirms it. Provide a clear way to disable subtitles and return to the default audio track.

## 6. Sliders and value controls

For volume, brightness, playback speed, subtitle delay, and subtitle size:
- Show current value and units/meaning.
- Support keyboard/accessibility adjustment where applicable.
- Prevent accidental panel dismissal while dragging.
- Clamp to supported ranges and display the actual applied value, not merely the requested value.
- Handle unsupported system brightness or audio routes with explanatory feedback.
- Avoid writing settings repeatedly on every pointer movement when a debounced or commit-on-release strategy is appropriate.

## 7. Transient feedback

Define consistent feedback for:
- Seek direction and amount.
- Volume and brightness change.
- Playback speed change.
- Resize mode and orientation change.
- Track selected or selection failed.
- Touch lock enabled/disabled.
- Subtitle timing adjustment.
- Playback error and recovery.

Feedback must be brief, readable over video, and announced accessibly when meaningful. Do not stack duplicate messages or cover subtitles and essential controls unnecessarily. Never show success before the underlying operation succeeds.

## 8. Dialogs and confirmations

Confirmation dialogs are required for:
- Deleting a media file from device storage.
- Removing a folder from OS scan scope when the distinction may be unclear.
- Clearing history or other persistent user data.
- Resetting settings.

The dialog must identify the exact action and distinguish app metadata from original media files. Non-destructive actions such as closing a panel or clearing a search query should not require confirmation.

## 9. Error surfaces and recovery

- Prefer inline recovery inside the panel when the error is local to that panel.
- Use a non-blocking message for recoverable transient failures.
- Use a blocking dialog only when the user must make a decision before continuing.
- Provide actionable next steps for permission loss, unsupported track, decoder failure, and unavailable media.
- Keep diagnostic details available without exposing raw stack traces to ordinary users.
- Preserve playback state whenever technically possible during recovery.

## 10. Dismissal, focus, and input arbitration

- Back closes the topmost transient surface before leaving the player.
- System navigation gestures must not be swallowed by panel edges.
- Focus moves into a modal surface on open and returns to the invoking control on close.
- Touch lock blocks panel activation except for its documented unlock action.
- Gesture zones defined in P2-011 must not conflict with panel controls or sliders.
- Keyboard, remote, and TalkBack navigation must reach all actionable items in a logical order.

## 11. Visual and motion system

- Use the approved OS design tokens and minimal visual identity.
- Maintain contrast across arbitrary video frames; use scrims/surfaces behind controls where needed.
- Motion should communicate hierarchy and state, not decorate every action.
- Respect system reduced-motion preferences where available.
- Avoid heavy blur, large shadows, and unnecessary transparency on low-end devices.
- Prevent layout jumps when track names or localized strings are long.

## 12. Acceptance criteria

1. Every secondary action has one discoverable entry point and a defined outcome.
2. Panels adapt to portrait, landscape, and wider layouts without clipping.
3. Back, outside tap, and close behavior are consistent.
4. Only one modal surface is active at a time.
5. Sliders remain usable without accidental dismissal.
6. Track selection preserves playback position and confirms actual engine state.
7. Unsupported features are not presented as functional.
8. Destructive actions clearly distinguish app data from original files and require confirmation.
9. Feedback reflects confirmed operation state and does not stack excessively.
10. Accessibility focus and announcements work for all panels and transient feedback.
11. Touch lock and player gestures do not conflict with panel interactions.
12. Low-end devices can animate and use panels without blocking playback.

## 13. Validation plan

- Unit tests: modal-surface arbitration, dismissal priority, slider value mapping, and feedback state mapping.
- UI tests: every panel entry point, Back/outside dismissal, track selection, confirmation dialogs, and error recovery.
- Accessibility tests: TalkBack focus restoration, announcements, keyboard/remote navigation, and large text.
- Device tests: portrait/landscape, cutouts, tablets/wide layouts, reduced motion, and low-end hardware.
- Playback regression: opening and closing panels never unexpectedly restarts or pauses playback.

## 14. Explicit non-goals

- No decorative or non-functional menu items.
- No confirmation for harmless reversible actions.
- No false success feedback.
- No heavy visual effects that compromise playback performance.

## 15. Implementation boundary

This document specifies UX and acceptance criteria only. It does not claim that Compose panels, dialogs, menu actions, playback-engine callbacks, builds, tests, APK generation, or physical-device validation have been implemented.
