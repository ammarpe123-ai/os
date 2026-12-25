# OS 6.0 — Domain 3 static audit: subtitles, translation, transcript ingestion, dialogue search, cue indexing, media-intelligence grounding

Date: 2026-12-25. Branch: `development/os-6.0-media-intelligence-20261223`.
Scope: domain 3 only (subtitles, translation, transcript ingestion, dialogue search, cue
indexing, summaries/Q&A grounding). Static reading only.

**Status: two confirmed defects fixed, tests authored and NOT run. Nothing was built, compiled,
linted, tested, benchmarked or run on an emulator/device. This is not a bug-free claim and not a
runtime-verified claim.**

## Preflight

| Check | Result |
| --- | --- |
| Repo root | `/workspace/project/os` (`https://github.com/ammarpe123-ai/os.git`) |
| Branch | `development/os-6.0-media-intelligence-20261223` |
| Local HEAD | `97a50fbb3bfe278b15954d723a4c41886f35cc1c` (expected) |
| Remote HEAD | `97a50fbb3bfe278b15954d723a4c41886f35cc1c` (not ahead, not diverged) |
| Worktree | clean, including untracked files, before the first edit |

## Confirmed defects fixed

### D3-01 — A downloaded subtitle was always persisted as SRT, whatever its bytes were

Severity: high for the affected flow (the track is stored and rendered with the wrong parser).

Evidence / code path:

1. `services/OnlineSubtitleGateway.kt` `download()` accepts a response `Content-Type` of
   `application/x-subrip`, `text/plain` **or** `application/octet-stream`, and
   `validateSrtPayload()` accepts the millisecond separator `[,.]`. A **WebVTT** body therefore
   passes both checks (WebVTT timestamp lines are `00:00:01.000 --> 00:00:02.000`).
2. `OnlineSubtitleSearchPanel` forwards the remote `fileName` and the bytes to
   `onDownloadSubtitle`.
3. `MainActivity` (subtitle save launcher) wrote the bytes to the SAF destination and then called
   `subtitleAttachments.saveBytes(...)` with the **hard-coded** `extension = "srt"`,
   `mimeType = "application/x-subrip"`, `format = SubtitleFormat.SRT`.

Consequences: the private attachment is named `.srt`, reported to Media3 as
`application/x-subrip` (`startPlayback(subtitleSource = attached.descriptor())`) and re-parsed as
SRT by timing offset, quality repair and the workspace, even though the content is WebVTT. The
exported file keeps the user's name, so only the in-app track is wrong — the track the user
actually watches.

Fix: `subtitles/SubtitlePayloadFormat.kt` (new, pure) decides the real format from the bytes
(`WEBVTT` signature first, then an SRT timestamp line) and uses the display name only as a
tiebreaker; an unrecognisable payload keeps the previous SRT default, so no new rejection path
appears. `MainActivity` now stores `extension`/`mimeType`/`format` from that decision.

### D3-02 — WebVTT signature metadata was lost on every rewrite

Severity: medium (round-trip fidelity; `Language:`/`Kind:` metadata silently disappeared).

Evidence / code path:

1. `SubtitleDocumentParser.parse` collected `headerBlocks` only for blocks starting with
   `STYLE`, `REGION` or `NOTE`. The `WEBVTT` signature block and its metadata lines
   (`Kind: captions`, `Language: fa`, …) were parsed, used to suppress the "not a cue" warning,
   and then dropped.
2. Every rewrite emitted `WEBVTT\n\n` plus `headerBlocks`:
   `SubtitleAttachmentStore.applyTimingOffset`, `SubtitleRepairRevisions.commit` and
   `SubtitleTranslationPipeline.translate`. So applying a timing offset, repairing quality or
   translating a WebVTT file destroyed its signature metadata.
3. `services/OsSubtitleTranslationPanel.kt` bilingual export called
   `WebVttWriter.write(cues, emptyList())`, dropping `STYLE`/`REGION` blocks as well — only the
   bilingual path, because the single-language path returns `outcome.text`.

Fix:

- `SubtitleDocument` gains `headerLines` (last, defaulted, so every existing positional/named
  construction stays valid). The parser fills it from the first block when it starts with
  `WEBVTT`, dropping blank lines and any line containing `-->` (such a line would be read as a cue
  on re-parse) and capping the count at `SubtitleDocumentLimits.MAX_HEADER_LINES`.
- `WebVttWriter.write` gains `headerLines` (defaulted) and emits them directly under `WEBVTT`, so
  `WEBVTT\n\n` output is unchanged when there is no metadata.
- All three rewrite sites pass `document.headerLines`; `SubtitleTranslationOutcome` carries
  `headerBlocks` + `headerLines` so the bilingual export can keep them.

## Audited and found consistent (no change)

- Cue identity/order/dedup: `SubtitleMerger` sorts by `(start, end)` with a stable sort and
  dedupes on `(start, end, normalized text)`; `AsrCueBuilder` enforces `end > start`,
  `MAX_CUES`/duration/character bounds and only trims a cue to the next cue start;
  `AsrWordTimeline.append` scans *every* overlapping word for re-emitted duplicates on resume.
- Parser hardening: bounded source size/cues/line length, invalid ranges rejected instead of
  clamped, cue identifiers and settings preserved, blank lines inside cue text dropped so later
  cues stay parseable.
- Search tokenization: `CueFullTextIndex` uses `DialogueSearch` folding for both index and query,
  3-gram postings only as a candidate filter, then verifies every candidate with the unchanged
  all-token-substring predicate and legacy scoring; short tokens fall back to a scan. Persian
  ZWNJ, Arabic/Persian letter forms and Persian/Arabic-Indic digits are folded on both sides.
- Transcript indexing/invalidation: the index is rebuilt from `remember(videos, transcripts)`,
  vault media and vault transcripts are excluded at build time on both sides, cue ids are
  `normalizedUri#cueIndex`, and the screen falls back to a timing key only when no cue id exists.
- Privacy boundaries: `StudioStore` read/write, `SubtitleAttachmentStore` (including
  `purgeLegacyVaultAttachments`) and `TranscriptionService` reject `osvault:` before any
  plaintext write; translation caches are process-local and bounded; remote vision bodies are
  bounded.
- Grounding: `SummaryGrounding` re-resolves each line against exact cue timing and
  whitespace-collapsed text and reports unavailability instead of emitting unsupported lines.
- Cancellation: `TranscriptionService` separates pause from cancel, keeps the checkpoint only for
  a durable delivery, and `LanguageDetectionCoordinator` rethrows `CancellationException` instead
  of converting it into a probe warning.

## Risks (observed, not fixed — no confirmed user-visible failure)

1. `ui/studio/SearchAndChapters.kt` (`TranscriptSearchScreen`, `ChapterScreen`) and
   `ui/studio/SubtitleWorkspaceScreen.kt` resolve a transcript/video with a raw map lookup
   (`transcripts[selectedVideo.uri]`, `videos.associateBy { it.uri }`), while
   `ui/MediaIntelligenceScreen.kt` uses `MediaIdentity.normalize`. A stored `mediaUri` that
   differs only by scheme case or a fragment would silently show "no transcript" / a no-op jump
   there. No current code path was found that produces such a pair (library, player and ASR all
   pass the same `LibraryVideo.uri` string), so this is a robustness gap, not a confirmed defect.
2. `SubtitleWorkspaceScreen`, `SubtitleStudioScreen` and `AiStudioScreen` perform file reads
   (`store.transcript`, `attachmentStore.load/versions`) and index writes inside `remember { }`,
   i.e. on the main thread during composition. Pre-existing and pervasive; not changed here.
3. `SubtitleGatewayClient.validateSrtPayload` accepts `.` as the millisecond separator, so it
   cannot distinguish SRT from WebVTT by itself. D3-01 makes the stored format honest, but the
   validator still labels a WebVTT payload "SRT-compatible" in its error text.
4. A WebVTT signature metadata line that itself contains `-->` would still make the *parser*
   treat the signature block as a cue and fail the whole document (pre-existing). The writer now
   refuses to create such a line.
5. Library title search uses `normalizeLibrarySearchText` (no digit folding) while dialogue
   search folds Persian/Arabic-Indic digits. A Persian-digit title query does not match an
   ASCII-digit title. Inconsistent, not a data-integrity defect.
6. Chapter edits (`ChapterEditor`) are session-scoped and never persisted; the capability entry
   stays PARTIAL. Not a defect, a documented limitation.

## Tests authored, NOT run

- `app/src/test/java/com/path/player/subtitles/SubtitlePayloadFormatTest.kt` (new, 7 cases):
  WebVTT/SRT detection by content regardless of name, BOM and leading blank lines, name/SRT
  fallback, empty payload, and the `srt`/`vtt` extension contract used by `saveBytes`.
- `app/src/test/java/com/path/player/subtitles/SubtitleDocumentParserTest.kt` (+4 cases):
  signature metadata parsed, metadata survives parse → offset → write → re-parse, a `-->`-bearing
  metadata line is dropped on write, SRT documents carry no WebVTT header lines.
- `app/src/test/java/com/path/player/services/SubtitleTranslationPipelineTest.kt` (+1 case):
  signature metadata and `NOTE` blocks survive translation and are exposed on the outcome.

No Gradle task, build, compile, lint, test, benchmark, workflow, instrumentation or device QA was
executed (standing project restriction for this pass). The authored tests are therefore
unverified and may need adjustment when they are first run.

## Files changed

```
app/src/main/java/com/path/player/MainActivity.kt
app/src/main/java/com/path/player/services/OsSubtitleTranslationPanel.kt
app/src/main/java/com/path/player/services/SubtitleTranslationPipeline.kt
app/src/main/java/com/path/player/subtitles/SubtitleAttachmentStore.kt
app/src/main/java/com/path/player/subtitles/SubtitleDocument.kt
app/src/main/java/com/path/player/subtitles/SubtitlePayloadFormat.kt   (new)
app/src/main/java/com/path/player/subtitles/SubtitleRepairRevisions.kt
app/src/test/java/com/path/player/services/SubtitleTranslationPipelineTest.kt
app/src/test/java/com/path/player/subtitles/SubtitleDocumentParserTest.kt
app/src/test/java/com/path/player/subtitles/SubtitlePayloadFormatTest.kt (new)
```

No dependency, permission, schema, package, version, signing, release or unrelated file changed.
`headerLines`/`headerBlocks` are defaulted parameters, so no persisted format and no stored
attachment changes shape; existing attachments keep working unchanged.
