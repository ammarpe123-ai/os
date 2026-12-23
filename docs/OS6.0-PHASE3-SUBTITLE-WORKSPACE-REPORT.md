# OS 6.0 Phase 3 — Subtitle Workspace report (2026-12-23)

- Repository: `ammarpe123-ai/os`
- Branch: `development/os-6.0-media-intelligence-20261223`
- Starting HEAD: `9a3024b9b4636cc6b02ca34b6e4f61c24f096d67`
- Installed app version unchanged: `app-version-name = 4.1.0`, `app-version-code = 9`
- No package, schema, permission, dependency, signing, release or engine change.

## Goal

Replace the parallel subtitle panels with one workspace that keeps the existing source,
translation, quality and export behavior, adds truthful adjacent-cue context selection, and makes
safe quality repairs undoable through the existing attachment revision store.

## What changed

### Workspace and shared UI

- `ui/studio/SubtitleWorkspaceScreen.kt` — one screen with four sections: **منبع**, **ترجمه**,
  **کیفیت**, **خروجی**. It loads the transcript and attachment for the selected media, keeps the
  section state, and delegates to the existing screens/panels.
- `ui/studio/SubtitleExportPanel.kt` — the SRT/VTT export, copy and "attach to media" logic moved
  out of `SubtitleStudioScreen` so the editor and the workspace use one implementation. No second
  serializer was added; it still calls `SubtitleStudioEditor.exportSrt/exportVtt` and the existing
  `onAttachSubtitle` callback.
- `ui/studio/SubtitleStudioScreen.kt` — now renders the shared export panel. Its import flow and
  editor behavior are otherwise unchanged.
- `ui/studio/SubtitleQualityScreen.kt` — accepts an `embedded` flag so the workspace can show it
  without a second page header. It loads existing `TranslationGlossary` and speaker turns, shows
  the revision notice, and records a repair only through `SubtitleRepairRevisions`.
- `ui/studio/StudioScreen.kt` — `SUBTITLES` and `QUALITY` deep links open
  `SubtitleWorkspaceScreen` on the requested section. The old Studio entries remain reachable; no
  navigation destination was removed.

### Context window

- `services/TranslationContextPolicy.kt` — pure policy:
  - `supportedWindowSizes(capabilities)` returns `1..contextWindowCues`, clamped to
    `SubtitleTranslationEngine.MAX_CONTEXT_CUES = 3`;
  - `resolve(requested, capabilities)` clamps a request to the provider's real window;
  - `supportsContext(capabilities)` is false for every single-cue provider.
- `services/SubtitleTranslationEngine.kt` — accepts `requestedContextWindowCues` and resolves it
  through the policy. The grouping/assembly path is the existing `ContextualCueGroupPlanner` and
  `ContextualCueAssembler`; no new translation logic was written.
- `services/OsSubtitleTranslationPanel.kt` — shows the effective window and, only when the provider
  reports more than one cue, offers the supported window chips. ML Kit and the OS server both
  report `contextWindowCues = 1`, so the UI shows the single-cue explanation instead of a fake
  selector.
- `services/MlKitTranslationProvider.kt` — unchanged capability (`1`); it now marks a failed cue
  with `TranslationRejectionReason.PROVIDER_FAILED` or `QUALITY_GUARD`. It still translates one cue
  per request.
- `services/OsTranslationProvider.kt` — same single-cue capability, now exposed as
  `CAPABILITIES` for the UI; the notes state that the API takes one cue per request.
- `services/OnlineFeatureContracts.kt` — adds `TranslationRejectionReason` and
  `TranslatedCue.rejectionReason`.

### Rejected cues

- `services/SubtitleTranslationPipeline.kt` — `SubtitleTranslationOutcome` now carries
  `sourceCues`, `translatedCues` and `rejectedCues`. A rejected cue keeps its original source line
  and timing in the output; the pipeline still refuses a result where every cue failed.
- `services/OsSubtitleTranslationPanel.kt` — lists up to five rejected cues with their index,
  source line and a Persian reason, plus how many further rows are kept in the file. It does not
  present a partially translated file as complete.

### Undoable quality repairs

- `subtitles/SubtitleRepairRevisions.kt` — commits a dedupe/overlap repair by re-saving the
  attachment through `SubtitleAttachmentStore.saveBytes`, which makes the previous file a
  revision. WebVTT header blocks and the original display name are preserved. It refuses to
  record a revision when there is no attachment, when the attachment has no parseable format, when
  a timing offset is applied (re-saving would silently reset it), or when the attachment's parsed
  cues do not exactly match the edited transcript (so a different track is never overwritten).
- `restoreLatest` restores the newest revision through `SubtitleAttachmentStore.restoreVersion`
  and returns the restored cues plus the new revision id, so the user can undo again.
- `ui/studio/SubtitleQualityScreen.kt` — after a successful transcript save, the safe repair is
  recorded and the button becomes **واگرد آخرین اصلاح**. Without a revision-eligible attachment,
  the UI says the repair cannot be undone instead of showing a dead button.

### Pure workspace state

- `ui/os6/SubtitleWorkspaceModel.kt` — `SubtitleSourceKind`, `SubtitleWorkspaceTab`,
  `SubtitleRepairKind`, `SubtitleRepairState`, `SubtitleWorkspaceSnapshot` and
  `SubtitleWorkspaceModel`. It decides section enablement, status text, revision eligibility and
  the honest no-undo notice. It contains no Compose and no I/O.

## Tests added

| Test | Count | Covers |
| --- | ---: | --- |
| `services/TranslationContextPolicyTest.kt` | 6 | ML Kit stays at one cue; capable providers get clamped windows; null/0/negative requests |
| `services/TranslationContextWindowEngineTest.kt` | 5 | default single-cue provider, requested window on a capable provider, ML Kit clamp, split safety, empty input |
| `services/SubtitleTranslationPipelineRejectedCueTest.kt` | 2 | rejected cue keeps source line and timing; all-failed translation is refused |
| `subtitles/SubtitleRepairRevisionsTest.kt` | 6 | exact prior file restores; undo/redo round trip; no attachment/timing-shift/different-attachment refusal; duplicate repair |
| `ui/os6/SubtitleWorkspaceModelTest.kt` | 11 | empty state, source kinds, section enablement, revision notice, repair labels, honest undo hint, tab order |

## Verification

Environment: Debian trixie, JDK 17 Temurin, Android SDK platform 36 and build-tools 35/36,
Gradle 8.13.

```
./gradlew --no-daemon :app:compileDebugKotlin
→ BUILD SUCCESSFUL

./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug
→ BUILD SUCCESSFUL in 2m 54s
```

- Unit tests: **199 classes / 1,438 tests, 0 failures, 0 errors, 0 skipped**. Previous baseline
  194 classes / 1,408 tests still pass; 5 new classes / 30 new tests.
- Lint: **0 errors**, 94 warnings, 15 hints.
- Android-test compile: `:app:compileDebugAndroidTestKotlin` **compiled** successfully. No
  instrumentation test was executed.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`, 180,339,354 bytes, SHA-256
  `f9983a408bfa1331a89a79b148d9d59b51a19bdf99f32111e9220231f9998b7f`, debug-signed.

## Acceptance check

- Existing playback and library code was not modified. The only navigation change routes the two
  Studio subtitle destinations to the new workspace.
- Cue timing is preserved. The translation engine asserts unchanged `startMs`/`endMs`; the export
  paths write the existing cues; the repair path re-saves cues with their original timing. No
  operation changes timing without an explicit user action; the workspace exposes no silent
  timing edit.
- Provider capability is respected. ML Kit reports one cue and is translated cue by cue; the
  multi-cue path is reachable only for a provider that reports `contextWindowCues > 1`.
- Undo restores the exact prior attachment file. The JVM test compares the restored file text with
  the snapshot taken before the repair.
- Rejected cues remain visible with their source line and a reason.
- No neural model is integrated, downloaded or claimed. The UI says the lexical/quality tools are
  what they are.
- UI text is Persian and RTL, uses the shared `StudioSubHeader`/`StudioCard` and `OsPalette`
  colors, and keeps visible labels and reasons on unavailable actions.

## Limitations and blockers

- **Device QA is not performed.** No emulator or physical device exists in this environment.
  Compose rendering, RTL layout, the SAF file pickers, attachment persistence and the real ML Kit
  model download are compile/logic verified only.
- Undo covers an attached SRT/WebVTT with no timing offset whose parsed cues exactly match the
  edited transcript. Embedded/ASS/SSA tracks, timing-shifted attachments and attachments that
  hold a different track (for example a translation) are deliberately excluded; the UI explains
  this and never overwrites them.
- A repair with no attached file has no revision to restore. The transcript save still works, but
  the UI does not offer undo.
- The workspace does not add a timing editor and does not merge subtitle tracks by itself; it
  exposes the existing merge/glossary/speaker-turn tools.
- ML Kit and the OS server remain cue-by-cue. No portable neural translation model is bundled,
  downloaded or wired in this phase.
- This is not completion of OS 6.0 and not a device-verified release.

## Recommended next phase

Run the Phase 5 device-QA gate for the workspace (RTL layout, file pickers, repair/undo, ML Kit
download and translation), then continue with Phase 4 media-intelligence work only where the data
supports the claim. Do not describe the workspace as generative or context-aware for ML Kit.
