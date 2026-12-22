# OS 5.1 — Unit PLAYBACK — adversarial audit & remediation

- Branch: `audit/os51-unit-playback` (created from verified `openhands/os-4.0-advanced-engines-ecosystem-20261216` @ `2a944861ca6dd6c93564a876df40b81e35f8896b`).
- Scope: playback engine, Media3/ExoPlayer integration, player controls/overlays/gestures,
  audio/video track selection, MediaSession commands, PiP, background playback, sleep timer.
  Subtitle pipeline, vault, sync and plugins were not modified.
- PR #11, `main`, and the shared source branch were not touched. No merge, tag, signing,
  release-setting, version, package, schema or permission change.

## Verification environment

The default image had no JDK and no Android SDK. Provisioned locally (not committed):

- Temurin JDK 17.0.21 → `/workspace/tools/jdk17` (`JAVA_HOME`).
- Android SDK: platform-tools, `platforms;android-35`, `build-tools;35.0.0` → `/workspace/tools/android-sdk`.
- `local.properties` (`sdk.dir`) is a local, git-ignored file.

## Commands run and results

```
./gradlew --no-daemon :app:testDebugUnitTest --tests '*SleepTimerPolicyTest' --tests '*PipEligibilityPolicyTest'   # PASS
./gradlew --no-daemon test testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug  # BUILD SUCCESSFUL
```

- `:app:testDebugUnitTest` — **1206 tests, 0 failures, 0 errors, 0 skipped** (171 suites).
- `:app:testReleaseUnitTest` (via `test`) — **1206 tests, 0 failures, 0 errors, 0 skipped**.
- `:app:lintDebug` — **0 errors**.
- `:app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL.
- `:app:assembleDebug` — `app/build/outputs/apk/debug/app-debug.apk`,
  SHA-256 `34835c987e53855b9450e40adb4b680e980c08cfb823ffb33444c97e6d96efa9`,
  debug-signed (`CN=Android Debug`).
- Baseline before this unit was 1199 JVM tests (OS 5.0 ledger); the +7 are the new tests below.

No emulator/physical device was available, so no device QA was performed. Every device-only
claim below is marked **NOT DEVICE-VERIFIED**.

---

## Confirmed defects fixed

### P-1 (High) — “Stop at end of this video” never stops a multi-item queue

- Files: `app/src/main/java/com/path/player/feature/player/SleepTimer.kt`,
  `app/src/main/java/com/path/player/MainActivity.kt`.
- Reproduction (deterministic on any device): play a playlist / folder / multi-select queue
  (e.g. Library → play a folder, or History → play queue). Player tools → «تایمر خواب» →
  «پایان این ویدیو». Let the first item finish. Expected: playback stops at the end of the
  current video. Actual: the next queue item starts automatically and playback continues
  through the whole queue.
- Root cause: end-of-video was detected only through `playbackUiState.hasEnded`, i.e.
  `Player.STATE_ENDED`. With more than one media item and default repeat mode, ExoPlayer
  **auto-advances** to the next item and never reports `STATE_ENDED` for the item that just
  finished, so the timer never fired.
- Fix: `SleepTimerPolicy.shouldStopAtEndOfVideo(state, autoAdvanced, playbackEnded)` is the
  single decision. The player listener now reacts to `MEDIA_ITEM_TRANSITION_REASON_AUTO`: for an
  end-of-video timer it clears the timer, records the clock and **pauses** the newly started
  item (with on-screen feedback). The final item still stops via `STATE_ENDED`. A user-initiated
  “next” (reason `SEEK`) is untouched. Fixed timers are unaffected.
- Tests: `SleepTimerPolicyTest` — `end of video timer stops when a queue auto advances`,
  `end of video timer ignores transitions it did not trigger`,
  `fixed and cancelled timers never stop on a queue advance`.
- Residual risk: the pause is issued from the transition callback and is asynchronous through
  the `MediaController`, so the next item can render a frame before it pauses. The timer state
  is still cleared synchronously. Device QA recommended.

### P-2 (Medium) — PiP action offered on devices that cannot do PiP (notably Android TV)

- Files: `app/src/main/java/com/path/player/feature/player/PipEligibilityPolicy.kt` (new),
  `app/src/main/java/com/path/player/MainActivity.kt`.
- Reproduction: on a device without `FEATURE_PICTURE_IN_PICTURE` (Android TV is a first-class
  target here — `LEANBACK_LAUNCHER`, `tv_banner`), open a video and the top overflow menu.
  Expected: no “پنجرهٔ شناور” action. Actual: the action is shown and does nothing, because
  `enterPictureInPictureMode` returns `false` silently.
- Root cause: `pipAvailable` and `PipController.eligible` were computed from vault/lock state
  only; neither consulted `PackageManager.FEATURE_PICTURE_IN_PICTURE`.
- Fix: `PipEligibilityPolicy.available(...)` / `eligible(...)` encode the rule (feature present,
  not vault media, no whole-app/vault lock gate, player open + playing + has media). The menu
  flag and the `onUserLeaveHint` auto-entry flag both route through it. Vault media remains
  excluded from PiP in all cases (unchanged intent, now enforced in one place).
- Tests: `PipEligibilityPolicyTest` — feature absent, all-available, vault/lock gating,
  auto-entry preconditions.
- Residual risk: `hasSystemFeature` is read once via `remember`; it is constant for the process.

### P-3 (Medium) — `PlayerView` leaked onto the long-lived `MediaController` on every surface switch

- File: `app/src/main/java/com/path/player/ui/PlayerScreen.kt` (`VideoSurface`).
- Reproduction: open a video, then toggle portrait ⇄ fullscreen (or enter/exit PiP) repeatedly.
  Each switch disposes one `VideoSurface` and creates another. The old `OsGesturePlayerView`
  stays registered as a listener on the shared `MediaController` for the whole session.
- Root cause: the Compose `AndroidView` had no `onRelease`, so `PlayerView.player` was never
  cleared on disposal. `PlayerView` does not detach its player listeners in
  `onDetachedFromWindow`, so each disposed view leaked its listeners (and itself) until the
  controller was released on `ON_STOP`.
- Fix: `onRelease = { view -> view.player = null }` on the `VideoSurface` `AndroidView`, the
  documented Media3 + Compose pattern.
- Test: compile-verified only. This is an Android-view lifecycle path with no pure logic to
  exercise on the JVM and no emulator in this environment; **NOT DEVICE-VERIFIED**. Marked as
  such deliberately rather than adding a test that only re-asserts Media3 behaviour.

---

## Audited, deliberately not changed (risks / judgement calls)

- `PlaybackResumePolicy.smartResumePosition`: the 15 s absolute near-end window means any video
  shorter than 15 s always restarts from 0 (a 10 s clip resumed at 3 s → 0). Intentional-looking
  and covered by existing tests for long videos; changing the rule is a product decision.
  Classified **risk**, not fixed.
- Gesture brightness (`OsGesturePlayerView`) is per-view; switching portrait ⇄ fullscreen
  restores the original brightness because the view is recreated. **Risk** (would need hoisting
  brightness into the Activity — a refactor, out of this unit’s “no speculative refactor”).
- Fullscreen transport uses `ui.controlScale` while portrait uses `effectiveControlScale`
  (one-hand mode enlargement). One-hand is a portrait affordance; left as **risk**.
- After a horizontal swipe-seek the UP is still forwarded to `GestureDetector`, which never saw
  the MOVEs and can read the gesture as a tap; two very fast swipe-seeks could be read as a
  double-tap seek. Needs a real `View` to reproduce; left as **risk**.
- Launch-intent media is re-extracted in `MainActivity.onCreate` without a `savedInstanceState`
  guard. Rotation is absorbed by `android:configChanges`, but a non-orientation recreation
  (theme/density/fontScale, “Don’t keep activities”, process restore) re-consumes the intent and
  can re-open/re-prepare playback. Suggested patch (owner of app entry, not playback core):
  gate the extraction with `savedInstanceState == null`. Left as **risk** to avoid cross-unit
  churn.
- MediaSession command policy (`PlaybackAccessPolicy`) was checked against the Media3 command
  set for anything that can start or move playback; the blocklist is complete. No change.

## Files changed

- `app/src/main/java/com/path/player/feature/player/SleepTimer.kt` (pure decision added).
- `app/src/main/java/com/path/player/feature/player/PipEligibilityPolicy.kt` (new).
- `app/src/main/java/com/path/player/MainActivity.kt` (wiring: queue-advance stop, PiP flag/eligibility).
- `app/src/main/java/com/path/player/ui/PlayerScreen.kt` (`onRelease` player detach).
- `app/src/test/java/com/path/player/feature/player/SleepTimerPolicyTest.kt` (+3 tests).
- `app/src/test/java/com/path/player/feature/player/PipEligibilityPolicyTest.kt` (new, 4 tests).

## Counts

- Confirmed defects fixed: **3** (P-1 High, P-2 Medium, P-3 Medium).
- Regression tests added: **7** (all JVM, all green).
- Risks documented, not fixed: 5.

## Final SHA

- Implementation commit: `68e65772a976608d5cd314fced9f5f363c0b9cbe`
- Branch head (this report’s commit): recorded by the documentation commit that follows; the
  code/test fixes are exactly `68e65772a976608d5cd314fced9f5f363c0b9cbe`.
