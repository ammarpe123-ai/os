# OS P2-003 — Library Scan Edge States UX Specification

**Status:** Specification completed; interactive MagicPath implementation blocked by external API quota.  
**Date:** 2026-12-02  
**Scope:** First-run access, media scan lifecycle, partial results, unavailable locations, storage changes, empty library, scan failures and recovery.  
**Design baseline:** OS Mobile UI — Design System & Navigation; preserve the approved minimal dark visual system and Persian RTL support.

## 1. Product rules

1. A permission denial must never be represented as an empty library.
2. A scan is incremental and non-destructive: already indexed media remains visible while a refresh runs.
3. Partial scan results are useful results. Do not hide them behind a blocking spinner.
4. Every failure state explains what happened, what remains available, and the next safe action.
5. The app must not silently broaden access or switch to network media. OS is an offline local-media player.
6. Never claim that every device video has been found unless the scan coverage is actually known.
7. Folder access is user-controlled. SAF-granted folders and MediaStore visibility must be represented separately.
8. State changes must be recoverable without forcing the user to clear app data or rescan everything.

## 2. First-run access flow

### State A — Access not requested
- Heading: «ویدئوهایت را یک‌جا ببین»
- Explain in one short sentence that OS needs media access to list local videos.
- Primary action: «اجازه دسترسی»
- Secondary action: «فعلاً نه»
- Do not show a fake zero-video count.

### State B — System permission prompt
- Trigger the native Android permission flow for the current OS version.
- On Android 13+ request the appropriate video media permission; on older supported versions use the platform-appropriate media/storage permission strategy.
- Do not request audio, contacts, location or unrelated permissions for library discovery.

### State C — Granted
- Start the initial scan and move to the scan lifecycle screen/state.
- Show a non-blocking progress indicator and the number of indexed items when available.

### State D — Denied once / denied repeatedly
- Explain that access is currently unavailable and that OS cannot list all permitted media.
- If the system can show the permission prompt again, offer «تلاش دوباره».
- If the permission is permanently denied, offer «باز کردن تنظیمات» plus «بعداً».
- Never loop permission prompts automatically.

### State E — User declined
- Keep the app usable where possible (settings, help, manually selected SAF folder).
- Library must show a permission-specific state, not an empty-library state.

## 3. Scan lifecycle

### Not started
Show a calm explanation and a single «اسکن ویدئوها» action when access exists but scanning has not begun.

### Scanning
- Display «در حال بررسی ویدئوها…» and a progress indicator.
- Show discovered count as a live count, not a fabricated percentage.
- If total work is unknown, use indeterminate progress; never invent 72% style progress.
- Keep existing library rows usable.
- Provide «ادامه در پس‌زمینه» only if the implementation genuinely supports it; otherwise omit it.
- A cancel action must stop work safely and retain committed scan results.

### Completed
- Show indexed video count and last scan time.
- Return to the normal library view.
- No success claim about inaccessible locations.

### Partial completion
- Show available results immediately.
- State clearly that some locations could not be checked.
- Provide «مشاهده جزئیات» and «تلاش دوباره».
- Preserve successful results and scan diagnostics.

## 4. Empty library versus access and scan states

These states must never be conflated:

| State | Meaning | Primary action |
|---|---|---|
| Permission required | OS cannot enumerate media | Grant access |
| Scan not run | Access exists; no scan yet | Scan videos |
| Scanning, zero found so far | Work is still in progress | Wait / cancel |
| Completed, no videos | Scan finished and found none in accessible locations | Choose folders / rescan |
| Partial results | Some videos found; some locations failed | Review issues |
| Scan failed | Scan could not complete | Retry |
| Storage unavailable | Previously indexed source is currently missing | Check storage |
| Folder inaccessible | A specific folder grant/path is invalid | Re-select folder |

For the true empty state:
- Heading: «هنوز ویدئویی پیدا نشد»
- Explain that no videos were found in locations OS could access.
- Actions: «افزودن پوشه» and «اسکن دوباره».
- Do not imply the device contains no videos.

## 5. Inaccessible folder

When a folder permission is revoked, its document tree is moved, or access fails:
- Mark that folder as unavailable; do not delete its indexed metadata immediately.
- Show folder name and concise reason when known.
- Offer «انتخاب دوباره پوشه» and «حذف از فهرست».
- Removing the folder from OS must be a deliberate user action.
- Do not repeatedly prompt or retry an invalid SAF URI in a tight loop.
- Other folders and the rest of the library remain usable.

## 6. Removable / unmounted storage

- Detect storage availability changes and reconcile only affected sources.
- Mark media from the missing volume as temporarily unavailable.
- Keep history and metadata, but disable playback for unavailable files with a clear explanation.
- When storage returns, reconcile the volume and restore availability without duplicate entries.
- Do not report the whole library as empty because one volume is missing.
- If the OS cannot reliably identify a volume, state «محل ذخیره‌سازی در دسترس نیست» rather than guessing.

## 7. Scan error and recovery

Error details should be grouped by source/location and use human-readable labels. Technical diagnostics may be available in a secondary details view.

Suggested categories:
- Permission revoked
- Folder moved or deleted
- Storage removed
- Provider temporarily unavailable
- File unreadable / metadata extraction failed
- Scan interrupted
- Unexpected internal error

Recovery:
- Retry only failed sources where safe.
- Keep successful scan results.
- Use bounded retries; no endless automatic loops.
- Offer full rescan as a secondary action, not the default recovery.
- Do not expose raw stack traces in the primary UI.

## 8. Required interaction and accessibility

- All primary actions must be real and have loading/disabled states while executing.
- Use semantic headings and buttons; visible focus for keyboard/remote navigation.
- TalkBack labels must explain both control and state.
- RTL layout must remain correct with Latin file names, paths, numbers and timestamps.
- Support large text without clipping primary actions.
- Portrait and landscape layouts must preserve status clarity and action reachability.
- Color must not be the only indication of success, warning or failure.
- Provide a concise announcement when scan state changes; avoid announcing every discovered file.

## 9. Acceptance criteria

- [ ] Permission denied never renders the completed-empty-library screen.
- [ ] Permanent denial offers a settings route and does not prompt-loop.
- [ ] A scan with unknown total uses indeterminate progress.
- [ ] Existing indexed media remains visible during refresh.
- [ ] Partial scan displays successful results and failed-source details.
- [ ] A cancelled/interrupted scan preserves committed results.
- [ ] An inaccessible folder can be re-authorized or deliberately removed.
- [ ] Unmounted storage does not erase media history or make unrelated sources disappear.
- [ ] Re-mounted storage does not create duplicate media entries.
- [ ] True empty state is shown only after a completed scan over currently accessible sources.
- [ ] Every error offers a safe, relevant recovery action.
- [ ] Persian RTL, mixed-direction filenames, large text and TalkBack are reviewed.
- [ ] No fabricated counts, percentages, locations or scan-completion claims.

## 10. Implementation notes / unresolved engineering validation

- Permission behavior must be implemented against Android API 26–36 and validated on representative Android versions.
- MediaStore and SAF source state should remain distinct in the domain model.
- Scanner progress should report discovered/processed counts and whether total work is known.
- Source availability should be modeled separately from media metadata retention.
- The UI must consume explicit scan/access states rather than infer state from an empty list.
- This document does not claim that Android implementation, device behavior, APK build or tests have been completed.

## 11. P2-003 delivery note

The GitHub UX specification is committed. The MagicPath interactive prototype update could not be submitted because the connected MagicPath account reached its external agent API quota (50/50 calls). No claim is made that the interactive edge-state prototype was built or previewed. Resume that part after quota access is restored, using the existing component and its latest revision.
