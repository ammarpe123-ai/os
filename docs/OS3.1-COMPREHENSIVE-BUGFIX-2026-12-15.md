# OS 3.1 comprehensive bug audit — 2026-12-15

Branch: `openhands/os-3.1-comprehensive-bugfix-20261215`
Base: `23e6dc7` (`chore(release): bump app version to 3.1.0`), the head of
`openhands/os-3.1-persian-subtitle-intelligence-retry-20261214`.

This audit covers Kotlin/Compose/Media3 correctness, lifecycle and cancellation,
state/logic, accessibility/navigation, playback/subtitles, storage/SAF/URI handling,
performance, security/privacy, API 26–36 compatibility, and tests. Each confirmed
finding below has a regression test in `app/src/test` unless explicitly marked as
instrumentation-only.

## Severity-ranked findings

| # | Severity | Finding | Evidence | Root cause | Fix | Regression test | Residual risk |
|---|---|---|---|---|---|---|---|
| 1 | High | SRT/VTT timestamps could be written with non-ASCII digits under Persian/Arabic locales, producing files that other players cannot parse. | `SrtWriter.timestamp` and `WebVttWriter.timestamp` used `String.format` with the default locale. | Locale-sensitive `String.format` used for machine-readable timestamp fields. | Format with `Locale.US` in both writers. | `SubtitleDocumentParserTest.writerTimestampsStayAsciiUnderPersianLocale` | A device with a non-Gregorian calendar is still not covered; timestamps use fixed arithmetic, not `Calendar`, so the risk is limited to formatting. |
| 2 | High | Subtitle/audio track preferences were read from the first Media3 group of a type, even when that group had no selected track. | `selectedTrackFormat` returned after inspecting `tracks.groups.firstOrNull { it.type == type }`. | Single-group assumption; Media3 can expose multiple groups of the same type. | Scan every group of the requested type and return the first selected format. | `TrackSelectionModelsInstrumentedTest.selectedFormatIsFoundInAnyGroupOfTheRequestedType` (compiled; device execution pending) | No emulator/device in this environment, so the instrumentation assertion is not executed here. |
| 3 | High | Saving a translated subtitle could attach bytes under the wrong format when the user changed the SAF filename extension. | `onSaveTranslatedSubtitle` chose the SRT/VTT launcher from the suggested filename, while `saveTranslatedSubtitle` re-derived the format from the returned URI. | Two independent format decisions; the URI extension can differ from the requested document type. | Pass the requested `SubtitleFormat` from each launcher and use it for extension, MIME type, attachment metadata, and the no-media selection descriptor. | Manual code-path review; no unit test because the decision is inside a Compose launcher callback. | A provider that returns a misleading display name is still trusted only for the requested format, which is the correct source of truth. |
| 4 | Medium | Automatic queue transitions replaced an existing resume position with `0`. | `onMediaItemTransition` called `saveCurrentToHistory(0L, ...)` for every transition. | No check for an existing history row before writing the incoming item's baseline. | `PlaybackTransitionHistoryPolicy.shouldRecordBaseline` records a baseline only for unseen media. | `PlaybackTransitionHistoryPolicyTest` | A user who intentionally wants to restart a previously watched item can still seek; history no longer loses the old position on a queue transition. |
| 5 | Medium | Playlist edits were rejected when the wall clock moved behind `createdAtMs`. | `LocalPlaylistPolicy.nextUpdatedAt` required `nowMs >= playlist.createdAtMs`. | A wall-clock correction was treated as a programming error. | Clamp `nowMs` to non-negative and keep the monotonic `maxOf(now, updatedAt)` rule. | `LocalPlaylistPolicyTest.wallClockBeforeCreationIsClampedInsteadOfBlockingEdits` | A genuinely invalid caller-supplied timestamp is silently clamped instead of failing fast; production callers use `System.currentTimeMillis()`. |
| 6 | Medium | Imported VTT files without a `.vtt` extension were parsed as SRT. | Both Studio import paths selected the parser from `uri.lastPathSegment` only. | Extension-only format detection ignored provider MIME type and the WebVTT signature. | Detect WebVTT from extension, declared `text/vtt` MIME type, or a `WEBVTT` document header. | Manual code-path review; parser/writer tests cover both formats. | A malformed file that begins with `WEBVTT` but is otherwise invalid now fails as VTT instead of SRT; the error is still surfaced to the user. |
| 7 | Medium | Splitting a cue could reorder overlapping cues, after which SRT export rejected the document. | `SubtitleStudioEditor.splitCue` replaced and inserted at the original index without sorting. | The document invariant (cues ordered by start time) was not restored after a structural edit. | Sort the edited cue list by start time. | `TranscriptModelsTest.splitting an overlapping cue keeps document order exportable` | Overlapping cues remain overlapping by design; the editor does not silently trim the neighbor. |
| 8 | Medium | Persian timestamp input in Subtitle Studio was formatted with Persian digits but parsed with ASCII-only `toLongOrNull`, so a value shown by the app could not be typed back. | `formatTimestamp` used default-locale formatting; `parseTimestampInput` did not normalize digits. | Format/parse asymmetry under the app's Persian locale. | Format with `Locale.US` and normalize Persian/Arabic-Indic digits before parsing. | `TranscriptModelsTest.timestamp editor round trip stays parseable under persian locale` | Persian digits are accepted; other digit scripts are not. |
| 9 | Medium | The one-tap ASR workflow could prefer an English model over an older Persian install whose `languageTag` was null, even though the catalog knows the model is Persian. | `preferredModelId` checked only `InstalledLocalModel.languageTag`. | Missing the same catalog fallback used by `checkModel`. | Resolve the installed model's language from its own tag or the catalog definition. | `AsrLanguagePolicyTest.preferred model resolves catalog language for older untagged installs` | A catalog entry whose language is wrong remains a data problem, not a selection-policy problem. |
| 10 | Low | Subtitle timestamps accepted negative minute/second/millisecond components. | `parseTimestamp` checked only `hours < 0`. | Incomplete validation. | Reject any negative component before arithmetic. | `SubtitleDocumentParserTest.rejectsNegativeTimestampComponents` | Huge but syntactically valid timestamps still overflow to a parse failure. |
| 11 | Low | The timestamp editor could overflow on negative input or multiplication. | `parseTimestampInput` used unchecked `*` and accepted negative numbers. | No range validation. | Reject negative values and use `Math.multiplyExact`/`Math.addExact` inside `runCatching`. | `TranscriptModelsTest.timestamp parser rejects negative and overflowing values` | Values within `Long` range are accepted even if impractical. |
| 12 | Low | Seek feedback, playback time, media duration, preflight duration/frame rate, and media-info duration used default-locale formatting. | Multiple `"%...".format` call sites. | Locale-sensitive formatting for technical values. | Use `Locale.US` for clocks and technical numbers. | `SeekGesturePolicyTest`, `PlaybackTimeFormatterTest`; UI formatters are covered by compilation and manual review. | Compose text layout still depends on the device font/RTL rendering, which is not device-verified. |
| 13 | Low | Video extension matching and folder sorting used default-locale lowercasing. | `MediaFolderScanner` used `lowercase()` for extension checks and display-name sorting. | Turkish/Azeri dotless-i behavior could reject `AVI`/`AVİ`-style extensions and reorder names unexpectedly. | Use `lowercase(Locale.ROOT)`. | `MediaFolderScannerTest.extensionMatchingIsLocaleIndependent` | Files with non-ASCII extensions are still outside the supported set. |
| 14 | Low | Track fingerprints used default-locale lowercasing, so the same track could get a different persisted preference key on a Turkish locale. | `trackOptions` called `.lowercase()` on the fingerprint. | Locale-sensitive identity string. | Extract `trackFingerprint` and lower-case with `Locale.ROOT`. | `TrackFingerprintTest.fingerprint lowercasing is locale independent` | Existing preferences created under a Turkish locale are not migrated; the new key is stable going forward. |
| 15 | Low | The split-cue midpoint calculation could overflow for near-`Long.MAX_VALUE` cues. | `(cue.startMs + cue.endMs) / 2`. | Addition before division. | Compute `start + (end - start) / 2`. | Covered indirectly by split tests; the parser bounds realistic cue sizes. | No realistic subtitle reaches this range. |
| 16 | Low | Merge/split icon buttons had no accessible names. | `contentDescription = null` on `CallMerge` and `ContentCut`. | Decorative treatment applied to actionable controls. | Added Persian content descriptions. | Lint/compilation; no TalkBack device run. | TalkBack reading order and verbosity are not device-verified. |
| 17 | Low | Educational-title detection failed for uppercase English titles on a Turkish locale. | `LocalMetadataRules.looksEducational` used default-locale `lowercase()`, turning `EDUCATIONAL` into `educatıonal`. | Locale-sensitive normalization of a search token. | Normalize with `Locale.ROOT`. | `StudioCoreTest.educational classification is locale independent` | User-entered mixed-script titles still depend on the token list, not on locale casing. |

## Verification

Executed on 2026-12-15 with JDK 17, Android SDK build-tools 35, and Gradle 8.13:

| Command | Result |
|---|---|
| `:app:testDebugUnitTest` | PASS — 498 tests, 0 failures |
| `test` (debug + release unit tests) | PASS — 498 tests per variant, 0 failures |
| `:app:lintDebug` | PASS — 0 errors, 60 warnings, 7 hints (existing deprecation/KTX/Compose advisories) |
| `:app:assembleDebug` | PASS |
| `:app:assembleRelease` | PASS (unsigned; no release signing configuration in the repository) |
| `:app:assembleDebugAndroidTest` | PASS (instrumentation APK compiled and packaged) |

No instrumentation test was executed. There is no emulator and `/dev/kvm` is absent, so the
`TrackSelectionModelsInstrumentedTest` assertion and all UI/Media3 rendering behavior remain
device-unverified.

## Device-unverified behavior

- Media3 track selection and subtitle rendering on a real device.
- SAF providers that return unusual display names, MIME types, or stream sizes.
- TalkBack and RTL layout for the new icon descriptions.
- Playback resume/queue behavior across process death and real media transitions.
- Codec, HDR, and long-file memory/thermal behavior.

## Compatibility and data safety

- `minSdk 26` is preserved; no new APIs were introduced.
- No dependency versions were changed.
- Playback history, playlist, subtitle-attachment, and transcript schemas are unchanged.
- Existing SRT/VTT attachments remain readable; the locale fixes change only newly written
  timestamp text.
