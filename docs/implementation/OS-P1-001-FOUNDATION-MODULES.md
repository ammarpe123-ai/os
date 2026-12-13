# OS-P1-001 — Foundation Gradle Modules

**Date:** 2026-12-02  
**Branch:** `redesign/phase-0-architecture`  
**Status:** Source changes committed; Gradle execution not verified.

## Objective

Start Stage 1 by turning the first platform-neutral architecture boundaries into real Gradle modules. Preserve the existing application module and keep Android framework types out of the initial domain contracts.

## Changes

- Registered `:core:common`, `:core:media-model`, `:core:playback-api` and `:core:library-api` in `settings.gradle.kts`.
- Added the Kotlin/JVM plugin alias to the version catalog.
- Created four Kotlin/JVM Java-library modules targeting JDK 17.
- Added safe platform-neutral error categories.
- Added stable `VideoId` and `MediaReferenceId` value types, media source/availability models and validated media metadata.
- Added playback command/snapshot contracts with session generation and non-negative position validation.
- Added media library repository and scan-controller ports, with explicit scan states.
- Added focused JUnit tests for model and contract invariants.
- Declared API edges: media-model → common; playback-api → common + media-model; library-api → common + media-model.

## Dependency and scope rules

- These modules contain no Android `Uri`, Media3, Room, MediaStore, SAF or Compose types.
- Playback API defines intents and immutable snapshots; it does not instantiate a player or own a service.
- Library API defines ports; it does not enumerate storage or request Android permissions.
- The existing `:app` module, application ID, SDK configuration and legacy implementation were not rewritten in this increment.
- This is the first slice of the approved module graph, not the complete module inventory. Additional API and feature modules are staged for subsequent instructions.

## Verification

- GitHub files were fetched again after the writes.
- Static checks confirmed all four module includes, the Kotlin/JVM alias, Java-library plugin declarations and intended project API edges.
- No local Gradle wrapper execution, Gradle sync, unit test, Android build, CI workflow run, APK generation or device test was performed. The commit status endpoint returned no status checks; this is not evidence of a passing build.

## Acceptance result

**Source/layout checks:** pass.  
**Gradle configuration/build:** pending execution.  
**Unit tests:** authored, execution pending.  
**Stage 1:** in progress.
