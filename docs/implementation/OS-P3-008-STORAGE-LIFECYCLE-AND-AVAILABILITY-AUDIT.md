# OS P3-008 — Storage lifecycle and availability audit

## Scope
Observe storage mount/eject/removal events while the app UI is active, communicate the state to the user, and avoid treating temporary volume disappearance as permanent file deletion.

## Implementation
- Added `MediaStorageLifecycleReceiver` and a classifier for mounted, unmounted, ejected, removed, bad-removal, and media-scanner-finished broadcasts.
- Registered the receiver dynamically while the Compose UI is active, with a `file` data-scheme filter and explicit unregister on disposal.
- Mount and scanner-finished events request a fresh MediaStore reconciliation. Eject/unmount/removal events keep the existing catalog and display a Persian status message.
- Added a storage status line to the destination screen.
- Corrected the P3-007 topology transition: the first successful query after a volume topology change is merged non-authoritatively and records the new topology while clearing the authoritative-full-snapshot marker. The next scan must query again; only that stable-topology FULL result can replace stale rows and re-enable generation-based skipping.
- Added five JVM tests for storage event classification.

## Safety behavior
- Ejected or removed media is not immediately deleted from the catalog.
- A topology-change scan cannot be considered an authoritative full snapshot.
- One subsequent full query is required after the topology has stabilized before stale entries can be pruned.
- Existing MediaStore rows and playback history remain separate.

## Limitations
- The receiver is active only while this UI composition exists; there is no background service or persistent observer.
- The aggregate MediaStore scanner still does not attach a per-row physical volume identity. The UI can report storage lifecycle events but cannot yet label each cached video with its exact mounted/ejected volume.
- A permanently removed volume's stale rows are pruned only after a later authoritative full scan with stable topology.
- Broadcast delivery differs across Android versions and OEM builds; device testing is required.
- Read-back confirmed all changed source/test/document files on the target branch. Static checks passed for balanced MainActivity/navigation braces, receiver registration/unregistration, mount-triggered reconciliation, ejection preservation, UI status wiring, and the forced authoritative rescan after topology change. No Gradle build, test execution, APK, emulator, or physical-device validation was performed for this increment.
