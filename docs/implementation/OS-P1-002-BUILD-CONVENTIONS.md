# OS-P1-002 — Centralized Build Configuration

**Date:** 2026-12-02  
**Branch:** `redesign/phase-0-architecture`  
**Status:** Source changes committed; Gradle execution not verified.

## Objective

Reduce configuration drift by centralizing SDK levels, Java toolchain, application version and recurring dependency groups in the Gradle version catalog.

## Changes

- Added catalog values for minSdk (26), compileSdk (36), targetSdk (36), Java (17), app versionCode (1) and versionName (1.0.0).
- Added Compose UI, Media3 player and Android instrumentation-test bundles.
- Updated `:app` to consume catalog-backed SDK/version/toolchain values and dependency bundles.
- Updated all four Kotlin/JVM core modules to read their toolchain version from the same catalog value.
- Kept dependency versions explicit and centralized; no dynamic or floating versions were introduced.
- Preserved the existing application namespace/applicationId, SDK values and dependency set.

## Build governance

- Repositories remain centralized in settings with `FAIL_ON_PROJECT_REPOS`.
- API 26 remains the minimum supported Android version.
- Java source/target and Kotlin JVM target remain 17.
- Compose BOM remains the source of Compose library alignment.
- DI framework and persistence engine remain open ADR decisions; this increment does not select Hilt/Koin/Room/DataStore.
- No convention plugin was added yet: the current module count is small, and a custom build-logic layer would add complexity before there is enough repeated Android module configuration to justify it. Reassess when the first Android library/platform modules are introduced.

## Verification

- Re-fetched modified Gradle files from the target branch after writes.
- Static checks confirmed catalog keys, bundle aliases, SDK references, toolchain references and repository policy.
- No Gradle sync, wrapper invocation, dependency resolution, unit test, Android build, CI workflow run, APK generation or device test was performed. Static inspection is not a substitute for Gradle validation.

## Acceptance result

**Configuration centralization:** source-level checks pass.  
**Dependency resolution and Gradle configuration:** pending execution.  
**Stage 1:** in progress.
