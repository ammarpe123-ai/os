# OS P2-008 — Media Details, Technical Metadata and File Management UX Specification

**Status:** Specification committed; read-back verification pending.
**Date:** 2026-12-02
**Branch:** redesign/phase-0-architecture
**Design baseline:** Minimal dark OS design system; Persian RTL; Android 8.0+; offline-first local media.

## 1. Goals and boundaries

Provide a useful details surface for each media item and safe file-management actions that respect Android storage permissions and source ownership.

The screen must:
- Help users identify a media file and understand its technical properties.
- Offer relevant playback and library actions.
- Distinguish metadata known from the file, inferred by OS, unavailable, or not yet scanned.
- Never imply that OS can rename, move, delete or edit a file when the current URI/permission does not allow it.
- Never modify media contents as a side effect of viewing details or changing library metadata.

This is not a general file manager. Scope is limited to media items and folders accessible to OS.

## 2. Entry points and navigation

Open details from:
- Library item overflow menu.
- Folder item overflow menu.
- History item menu.
- Continue Watching item menu.
- Player overflow/menu action.

Details must be presented consistently regardless of entry point. Back returns to the exact previous screen and preserves scroll, search, filter and selection context.

## 3. Details screen hierarchy

Header:
- Media thumbnail or generated preview.
- Display title, with filename available as secondary information.
- Media type and availability state.
- Primary action: Play or Resume.
- Secondary action: Add/remove favorite.

Information sections:
1. General
2. Video
3. Audio tracks
4. Subtitles
5. File and storage
6. Playback activity

Use progressive disclosure for technical fields. Most users should see the essential facts first; advanced metadata can be expanded.

## 4. General metadata

Show when available:
- Display title.
- Original filename.
- Container/extension.
- Duration.
- Resolution and orientation.
- File size.
- Date added to library.
- Last modified timestamp, if reliably available.
- Last played timestamp.
- Playback progress and completion state.
- Favorite status.

Do not fabricate missing values. Use a consistent «نامشخص» / «در دسترس نیست» state and distinguish unsupported metadata from scan failure.

## 5. Video technical metadata

Show only when actually parsed:
- Video codec and profile.
- Resolution (width × height).
- Frame rate, including variable frame rate indication if known.
- Bitrate if known.
- Pixel format and bit depth if available.
- HDR/color metadata only when reliably detected.
- Aspect ratio.
- Rotation/orientation metadata.
- Decoder path used in the current playback session, if available and accurate.

Do not claim a codec is supported merely because it appears in metadata. Separate source properties from actual playback capability. Do not expose decoder names or advanced jargon without explanatory labels.

## 6. Audio track metadata

For each available audio track:
- Track index/identifier.
- Language when known.
- Display label/title when present.
- Codec.
- Channel count/layout when known.
- Sample rate and bitrate when known.
- Selected track state.

Track selection belongs to player controls; details screen may provide a shortcut to select a track if the player session is active. Never imply that all listed tracks are necessarily decodable on every device.

## 7. Subtitle metadata

List:
- Embedded subtitle tracks.
- External subtitle files associated with the media, when accessible.
- Language, format and track label when known.
- Current selected subtitle.
- AI-generated subtitle artifacts only when actually created and stored.

Actions:
- Open Subtitle Center.
- Select an available track for the current playback session.
- Open an external subtitle picker where permitted.
- View generated subtitle file details where applicable.

Do not expose full subtitle text in media details by default. Never upload subtitles as part of diagnostics without explicit user action.

## 8. File and storage information

Show:
- Display name and source filename.
- Storage/provider label (e.g. internal storage, removable storage, document provider) where available.
- Human-readable parent folder label only when accessible.
- URI/source identifier only in a technical diagnostic view, not as the primary user-facing location.
- File size and timestamps where provider metadata supports them.
- Availability/permission state.

Avoid leaking full absolute paths in normal UI. Android Storage Access Framework URIs and MediaStore identifiers are not necessarily filesystem paths.

## 9. File actions and capability-aware behavior

Available actions depend on source and granted permissions:
- Rename.
- Delete.
- Move/copy.
- Share.
- Open containing folder / source location.
- Remove from OS library only.
- Refresh metadata / rescan.

For every action:
- Check capability and permission before presenting it as enabled.
- Use Android platform confirmation or document-provider flow where required.
- Explain whether the operation affects the actual source file or only OS's library record.
- Handle provider rejection, revoked permission, read-only media and storage removal.
- Update the library only after the underlying operation succeeds.
- Avoid optimistic UI that falsely reports success.

### Remove from library versus delete file

These must be separate, clearly named actions:
- «حذف از کتابخانهٔ OS»: removes the OS library record or exclusion state only; source media remains untouched.
- «حذف فایل از دستگاه»: destructive operation on the source file, shown only when supported and after explicit confirmation.

Never label both actions simply «حذف».

### Rename

- Use provider-supported rename APIs where available.
- Preserve extension unless a deliberate supported conversion workflow exists; renaming an extension must not be presented as format conversion.
- On failure, retain the original title and show a recoverable error.
- Reconcile media identity and playback progress after successful rename.

### Move and copy

- Use system document picker / SAF destination selection where applicable.
- Explain source and destination before committing.
- Do not silently overwrite an existing destination.
- Handle cross-provider limitations, insufficient space, partial failures and cancellation.
- Verify destination availability before updating the library.
- Do not claim atomic move if implementation uses copy-then-delete.

### Share

- Use Android Sharesheet with a content URI and temporary read permission.
- Never expose raw private filesystem paths.
- Include subtitle sidecars only if the user explicitly selects them.
- Respect provider access and revoked permissions.

## 10. Metadata refresh and caching

- Distinguish cached metadata from newly refreshed metadata.
- Refresh work must not block the main thread.
- Avoid repeated expensive parsing when metadata is unchanged.
- Invalidate cache when the source's stable identity, size or modification metadata changes.
- If source metadata cannot be read, preserve last known values but mark them stale.
- Thumbnail regeneration and metadata refresh must be separate actions.
- Never overwrite user-curated display title with a scanned filename without an explicit policy.

## 11. Error and edge states

Design distinct states for:
- Permission revoked.
- File moved or missing.
- Storage unmounted.
- Provider offline or unavailable.
- Unsupported metadata field.
- Corrupt or partially readable media.
- Read-only source.
- Rename/delete/move rejected.
- Insufficient storage.
- Destination collision.
- Share unavailable.
- Metadata refresh failure.

Recovery actions should be specific and non-destructive: re-grant access, retry, rescan, choose another destination or remove the stale library record.

## 12. Accessibility and localization

- RTL layout and mixed Latin filenames must be correct.
- Long filenames wrap or truncate with an accessible full-name affordance.
- Technical values have readable labels and units.
- Track rows expose selected state to TalkBack.
- Destructive actions use explicit labels and confirmation text.
- Touch targets and focus order meet accessibility expectations.
- Large text and landscape layouts remain usable.
- Do not use icons alone for destructive actions.

## 13. Domain and architecture contract

Represent separately:
- Stable media identity.
- Source URI and provider information.
- Display metadata and source metadata.
- Metadata freshness/availability.
- Per-source operation capabilities.
- Library membership/favorite state.
- Playback progress/history.

Do not assume filesystem-file semantics for all content URIs. Use capability-aware storage abstractions and SAF/MediaStore-specific adapters. Keep Android framework types out of domain contracts where possible.

File operations must return typed outcomes, including permission denied, unsupported operation, source unavailable, destination conflict, insufficient space and provider failure. Library reconciliation occurs only after successful source mutation.

## 14. Acceptance criteria

- [ ] Details are reachable from library, folders, history, Continue Watching and player.
- [ ] Back navigation restores prior screen context.
- [ ] Missing metadata is never fabricated.
- [ ] Source properties are distinguished from playback capability.
- [ ] Audio and subtitle track details reflect actual discovered tracks.
- [ ] File location avoids exposing private absolute paths by default.
- [ ] Remove from library and delete source file are separate actions.
- [ ] Unsupported file operations are disabled or omitted with a clear explanation.
- [ ] Rename preserves extension and reconciles media identity after success.
- [ ] Move/copy handles conflicts, insufficient space and partial failures.
- [ ] Share uses content URIs and temporary permissions.
- [ ] Library state changes only after the source operation succeeds.
- [ ] Stale metadata is identifiable and refreshable.
- [ ] RTL, TalkBack, large text and landscape are reviewed.

## 15. Validation plan

- MediaStore item versus SAF document URI.
- Read-only provider, revoked permission and unmounted removable storage.
- Rename success/failure and extension preservation.
- Delete confirmation and cancel; verify source remains untouched on cancel.
- Remove-from-library invariant versus source deletion.
- Move/copy across providers, destination collision and low-storage simulation.
- Share URI permission and expiry.
- Missing/corrupt metadata and stale cache.
- Long filenames, mixed Persian/Latin text, RTL, TalkBack and landscape.
- Playback progress/history preservation after rename and library reconciliation.

## 16. Delivery boundary

This document defines UX, capability and domain contracts. It does not claim that Android details screens, file operations, metadata parsing, APK builds, automated tests or physical-device validation are complete. Interactive MagicPath updates remain blocked while the connected external-agent API quota is exhausted.
