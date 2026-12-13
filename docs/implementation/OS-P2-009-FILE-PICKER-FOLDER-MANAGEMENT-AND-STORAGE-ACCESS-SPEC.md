# OS-P2-009 — File Picker, Folder Management & Storage Access UX

Status: Specification complete; Android implementation and device validation pending.
Project: OS Android media player
Branch: redesign/phase-0-architecture
Phase: P2 UI/UX design

## 1. Goal

Define a safe, predictable file and folder selection experience for local video discovery and management. The design must address the previous release's incomplete library scan while respecting Android scoped-storage rules and user-granted access.

## 2. Product principles

- Local-first: browsing and playback of already accessible local media must not require network access.
- Least privilege: request only the access needed for the action the user initiated.
- User control: folder access is granted through the system picker wherever possible; never imply access to the entire device when only selected folders are granted.
- Transparent coverage: distinguish scanned locations, excluded locations, inaccessible locations, and locations not yet scanned.
- Non-destructive: removing a folder from OS's scan scope must not delete its contents.
- Resilient: revoked permissions, unmounted removable storage, renamed folders, and interrupted scans must produce recoverable states.

## 3. Entry points and navigation

Provide two clear entry points:
1. Library > Add videos / Choose folders.
2. Folders > Add folder.

The folder browser contains:
- Locations available to the app (internal storage, user-selected folders, and currently mounted removable storage where granted).
- A list of included scan roots.
- Per-root scan status and last successful scan time.
- Add location, rescan, pause/resume where supported, and remove from scan scope.

Do not expose a fake filesystem root or paths the app cannot actually enumerate.

## 4. Android access strategy

- Use MediaStore for media discovery where platform permissions and Android version allow it.
- Use Storage Access Framework (ACTION_OPEN_DOCUMENT_TREE) for user-selected folder access and persistable URI grants when available.
- Handle Android 13+ granular media permissions and Android 14+ selected-photo/video access behavior explicitly; never assume a broad grant when the system returned selected access.
- Do not use MANAGE_EXTERNAL_STORAGE as a default solution. Any exceptional use requires a separate product/legal review and explicit justification.
- Do not request audio, image, contacts, or unrelated permissions for video discovery.
- Treat URI grants as revocable; verify access before operations and recover gracefully.
- Do not rely on hard-coded storage paths or filesystem traversal outside granted scope.

## 5. Folder selection flow

1. Explain briefly why folder access is useful, without blocking ordinary MediaStore discovery.
2. Launch the Android system folder picker.
3. Let the user select a folder and confirm the system grant.
4. Persist the URI permission if supported.
5. Register the selected root, deduplicate it against existing roots, and enqueue a scoped scan.
6. Show a clear success, partial-access, or failure result.
7. Offer a direct retry or choose-another-folder action when access fails.

If the user cancels the picker, return to the previous screen without an error toast or fabricated folder entry.

## 6. Scan scope and reconciliation UX

Each root has one of these states:
- Not scanned
- Queued
- Scanning
- Completed
- Completed with warnings
- Permission revoked
- Storage unavailable
- Failed / retry available

Show scan progress only when measurable. Do not invent percentages for indeterminate work. Partial results remain usable while scanning continues.

Reconciliation rules:
- A media item disappearing from a scan result is not immediately proof that the underlying file was deleted.
- Distinguish inaccessible root, unmounted volume, revoked grant, and confirmed missing item.
- Preserve playback history and user metadata through temporary storage unavailability.
- Reconcile duplicate media discovered through overlapping roots without creating duplicate library entries.
- Never delete user files as part of scan reconciliation.

## 7. Removable storage

When removable storage is mounted and accessible, show it as a separate location. If it is removed:
- Mark its root unavailable.
- Keep existing media metadata and history, but disable playback/actions requiring the missing URI.
- On remount, revalidate access and offer or schedule reconciliation.
- Do not report the media as permanently deleted solely because the volume is absent.

## 8. Folder management actions

Supported actions, subject to URI capabilities:
- Include in / exclude from scan scope.
- Rescan.
- Rename display label inside OS (does not rename the actual directory).
- Remove location from OS.
- Open folder contents.
- Show access status and last scan result.

Actual filesystem rename, move, or delete must be separate explicit operations with system confirmation where required. Removing a scan root only revokes OS's use of that root and must not delete its files.

## 9. Empty, error, and recovery states

Differentiate:
- No videos found after a successful scan.
- No scan roots configured.
- Permission not granted.
- Only selected media access is available.
- Selected folder no longer accessible.
- Removable storage unavailable.
- Scan interrupted.
- Unsupported or unreadable media item.

Each state must explain what happened and provide a relevant next action. Avoid repeatedly prompting for permissions after a denial; explain how to restore access in Android Settings when appropriate.

## 10. Accessibility, localization, and responsive behavior

- Persian RTL layout with correct mixed-direction paths, filenames, sizes, and technical values.
- Screen-reader labels for folder status, scan actions, and progress.
- Touch targets and focus order suitable for TalkBack and keyboard navigation.
- Support large text, narrow phones, tablets, and landscape orientation.
- Do not rely on color alone to communicate scan or permission state.

## 11. Data and privacy

- Store granted tree URIs and permission metadata, not guessed absolute paths.
- Do not upload folder names, file names, or media metadata for local scanning.
- Any optional cloud feature must disclose exactly what data leaves the device and require explicit opt-in.
- Removing a root from scan scope must not silently erase history or user annotations.
- Provide a clear way to inspect and revoke OS-managed folder access.

## 12. Acceptance criteria

1. User can discover accessible videos through MediaStore without granting unrelated permissions.
2. User can add a folder through the system picker and the app persists access where supported.
3. Canceling the picker leaves no phantom location.
4. Revoked access is detected and shown as recoverable, not as confirmed file deletion.
5. Unmounted removable storage does not erase media history.
6. Overlapping roots do not create duplicate library items.
7. Partial scan results remain available and scan status is truthful.
8. Removing a scan root never deletes underlying files.
9. RTL, TalkBack, large text, and landscape behavior are specified for implementation testing.
10. No broad storage permission is requested by default.

## 13. Validation plan

- Unit tests: URI-root deduplication, scan-state transitions, reconciliation classifications, and permission-state mapping.
- Instrumentation tests: system picker cancellation, persistable grant, revoked grant, and regrant flows.
- Device matrix: Android 8–12, Android 13, Android 14+, internal storage, and removable storage where available.
- Regression: full library discovery, partial scan behavior, playback-history preservation, and no accidental file deletion.
- Performance: measure cold scan, incremental scan, and UI responsiveness on low-memory devices.

## 14. Explicit non-goals

- No unrestricted filesystem browser.
- No silent filesystem mutations.
- No default MANAGE_EXTERNAL_STORAGE request.
- No network dependency for local media discovery or playback.

## 15. Implementation boundary

This document is a UX and behavior specification only. It does not claim that Android permissions, MediaStore/SAF integration, scanning, builds, tests, APK generation, or physical-device validation have been implemented.
