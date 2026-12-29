# AURORA ENGINEERING PROTOCOL (AEP) 1.0

A repeatable, evidence-first workflow for auditing and changing this repository
(`com.path.player`, offline-first Android video player). It exists because past increments
shipped claims that were stronger than the code (see `docs/OS6.0-VALIDATION-REPORT-2026-12-25.md`,
where the branch did not compile while docs said it passed). AEP makes "verified", "claimed"
and "assumed" separate, checkable things.

AEP is deliberately small: eight gates, six roles, explicit stop conditions and a fixed evidence
format. It does not replace normal review; it makes the review reproducible.

---

## The eight gates

Each gate has an entry condition, a required artefact and an exit condition. A gate that cannot
be completed is recorded as **BLOCKED** with the reason — never silently skipped.

### Gate 1 — Reconnaissance (read-only)
- Confirm repository instructions (`AGENTS.md`), current branch, HEAD hash, remotes.
- Confirm working-tree state: clean / dirty / untracked. Record `git status --porcelain=v1 -b`.
- Confirm the expected base commit matches HEAD (`git rev-parse HEAD`).
- Note shallow-clone status (`git rev-parse --is-shallow-repository`) before any history use.
- **Never** reset, clean, stash, rebase, amend, force-push or discard user work.
- Exit: the base commit and tree state are stated as facts in the report.

### Gate 2 — Architecture contract
- Write the invariants the change must satisfy *before* reading the implementation, so the audit
  judges the code against the contract, not the code's own docs.
- List acceptance criteria as testable statements.
- For AGS the contract is: AGS is UI-only; the video decoder, Surface, HDR, colour,
  aspect/crop/zoom and the player's video-fit setting are player-owned.

### Gate 3 — Independent adversarial audit
- Inspect the real diff and call sites, not the increment's own summary.
- Actively try to break the contract: hidden coupling, persistence/migration loss, profile
  equivalence, theme/RTL/accessibility, lifecycle/state bugs, unnecessary recomposition or
  overdraw, unsupported GPU/engine claims, and test blind spots.
- Record each finding with file/line and severity (P0–P3).

### Gate 4 — Targeted validation
- Run the tests that directly cover the change first; they fail fastest and cheapest.
- Confirm the tests actually executed (read the JUnit XML), not just that the task was UP-TO-DATE.

### Gate 5 — Full relevant validation
- `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`,
  `:app:compileDebugAndroidTestKotlin` (and `:app:assembleRelease` when a release is in scope).
- Compare lint counts against the recorded baseline; a new error is a stop condition.
- If there is no device/emulator, mark **device QA unavailable** explicitly. Never imply it ran.

### Gate 6 — Evidence ledger
- Every finding maps to: file/line, severity, reproduction/impact, and the test that now guards it.
- Every verification claim maps to: exact command + result (counts, hashes), not adjectives.

### Gate 7 — Remediation under branch discipline
- If a confirmed defect can be fixed safely in scope: branch from the **verified** base, fix only
  those defects, add regression tests, re-run Gates 4–5 on the new HEAD.
- If no safe fix is warranted, do not invent changes. Record the risk instead.
- Do not merge. Do not touch protected branches, signing, manifest, permissions, dependencies,
  CI or app version unless the task explicitly authorises it.

### Gate 8 — Delivery and honesty
- Ship the AEP docs and the acceptance matrix in the repo.
- The final report separates **verified facts**, **agent claims** and **unverified assumptions**.
- State branch/HEAD, commit(s), commands and results, remaining risks, and whether a PR or APK
  was created. Never claim real-device validation that was not performed.

---

## Roles

| Role | Owns | Must produce |
|---|---|---|
| Recon | Gate 1 | branch/HEAD/tree/remote facts |
| Architect | Gate 2 | invariants + acceptance criteria |
| Auditor | Gate 3 | findings ledger (file:line, severity, impact) |
| Validator | Gates 4–5 | command log, test/lint/APK evidence |
| Remediator | Gate 7 | scoped fix branch + regression tests |
| Chronicler | Gates 6, 8 | evidence ledger + three-part report |

One person may hold several roles, but the Auditor must not grade the change only from its own
summary, and the Chronicler must not upgrade a claim to a fact.

---

## Stop conditions (halt and report)

- HEAD does not match the expected base commit.
- The working tree is dirty in a way that would require reset/clean/stash/rebase/amend.
- A required change would touch manifest, permissions, dependencies, CI, signing or version
  without explicit authorisation.
- Any test/lint failure whose cause is not understood.
- A push would target a protected branch, or a merge would be required to proceed.
- No device/emulator is available **and** the task requires device behaviour: mark unavailable,
  do not fabricate.
- No artifact publication channel is available: say so plainly.

---

## Evidence requirements

- Findings: `file:line`, severity (P0–P3), reproduction or impact, guarding test.
- Build/test: exact Gradle command, and the parsed counts (classes, tests, failures, errors,
  skipped) from `app/build/test-results/testDebugUnitTest/*.xml`.
- Lint: severity counts from `app/build/reports/lint-results-debug.xml`.
- Artifacts: path + SHA-256 + signing state, only if built from the exact validated HEAD.
- Verification environment: JDK, Android SDK build-tools/platform, and device availability.

---

## Project commands

```bash
export JAVA_HOME=<jdk17> ANDROID_HOME=<android-sdk> GRADLE_USER_HOME=<gradle-home>
./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug \
    :app:assembleDebug :app:compileDebugAndroidTestKotlin
```

There is no emulator by default (`/dev/kvm` absent). UI/playback/vault/ASR behaviour is verified
by compilation, unit tests and lint only, and must be flagged for device QA.
