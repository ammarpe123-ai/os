# OS repository migration

Imported project snapshot from the original private repository.

- Source repository: https://github.com/ammarpe123-ai/lingoplay-android
- Source branch snapshot: `work/os-p4-003-engineering-decisions`
- Source commit: `05e4ed19bedd753a37ff1a66f9875f0a2d7ed70c`
- Imported files: 196 (including README.md)
- Source tree: 330 entries including directories
- Target branch: `main`

## Important migration boundary

This is a complete file snapshot of the selected source branch, not a Git mirror. Original commit history and the distinct file contents of other source branches have not been recreated. The branch names and original head SHAs below are retained as an inventory for follow-up migration.

## Source branches

- `fix/os-005-playback-command-results` — `98bafb302598fcba8365e17eec269b698661cdbc`
- `fix/os-http-intent-media-uris` — `8e0690ec620ba669ebd9cfd27481bab8b290ace0`
- `fix/os-mediastore-scan-bound` — `550ca45cbb3175a603d2e6a7424f5b6238bb9bcd`
- `fix/os-queue-limit-notice` — `011b13a5003dfdb33cec5b8db4452062a659db96`
- `fix/os-volume-sync-baseline` — `52baa11e63eff8c853e467da0245cad8217d8f41`
- `fix/playlist-monotonic-timestamps` — `00be5407e6f68d5b75ae8106fdb1aafba92628f9`
- `fix/reliable-apk-release-delivery` — `ad19c05dcf9903e9646e42a8568fa900c418e03e`
- `fix/subtitle-reader-zero-byte-progress` — `fe482b1126991f6c79c3b538378d94758c3aecd6`
- `main` — `7e9c148a5fe9aed058bc117c0289c8775b23b3e3`
- `os-002/build-foundation` — `9226d53f1dfc63c1603348b5289d237da0b41a41`
- `os-002/library-state` — `7b71fa9952e62cba9b9cf1450660a5669a76355c`
- `os-003/library-contract-adapter` — `8ebdf0a8538cf5ebf3b43c3c34da8919c5bd4f25`
- `redesign/ci-validation-20261202` — `6ffef96c77c7e98085d7cd2f5c6cdd60d599ad91`
- `redesign/os-003-library-contract-adapter` — `8ebdf0a8538cf5ebf3b43c3c34da8919c5bd4f25`
- `redesign/os-004-library-ui-contract` — `985b6f783847e57215402d9f2472c43dd51364a5`
- `redesign/os-005-playback-controller-bridge` — `efa1c727b3237c9681e083bc8b28ec69d9cd39df`
- `redesign/os-library-progressive-results` — `0c8eb0c99bfe2d3f4cca1972423d207ecad730c9`
- `redesign/os-library-scan-bound` — `199697074ab848e76c762c5d3ac028ac5bac423c`
- `redesign/os-local-playlists` — `0de6c133ec9e9769e07a73cc0b588efc9e4e19b7`
- `redesign/os-p2-001-native-bottom-navigation` — `48819d7df531ed511eb9df303b193fb49c0377ff`
- `redesign/os-playback-command-parity` — `b21aa1c9be7f808ddc18cb351dd2573d3fd17afa`
- `redesign/os-player-orientation-controls` — `88f09b5d7179fc526f025b9424f32e83102df714`
- `redesign/os-playlist-queue` — `fcc91ea10f0b11e57e1012c242e29ef8901df2ea`
- `redesign/os-queue-controls` — `6f9fa7a184bceb90e143fb02db01d331a0d001ad`
- `redesign/os-subtitle-delay-persistence` — `2cbce839f07526a1f454cdd59c04dba9c2cd4494`
- `redesign/os-subtitle-import-gate` — `471e65e5f0c61e7ac0bfa405a3c913751574eb7c`
- `redesign/os-subtitle-import-source-resolution` — `be43cb36667361d03b8cae8b2cf212e2ba64dff4`
- `redesign/os-subtitle-import-validation` — `fe5b60f48e7c7789432968274085971b8fa07203`
- `redesign/os-subtitle-parser-hardening` — `99eb2283ce3f4125b8600a078c2818044d0658bf`
- `redesign/os-subtitle-source-reader` — `5551e726b9ff3e648e0ab1177dfa64fe43428737`
- `redesign/p4-003-engineering-decisions` — `969178626a953530420e746e2d3561d1b42aa422`
- `redesign/phase-0-architecture` — `73a7eefefaf857d2fd20fd82d62606f12f944c4a`
- `work/mas-os-search-normalization` — `73a7eefefaf857d2fd20fd82d62606f12f944c4a`
- `work/os-p2-001-native-bottom-navigation` — `48819d7df531ed511eb9df303b193fb49c0377ff`
- `work/os-p2-010-persian-search-normalization` — `2331456e8561ee7479b283f54926305f641f9ee6`
- `work/os-p2-011-restore-scan-state` — `9300d0625d446a28d4622a7101aa7052540ce28e`
- `work/os-p4-003-engineering-decisions` — `05e4ed19bedd753a37ff1a66f9875f0a2d7ed70c`

Original private repository has not been modified.

## Post-migration reconciliation (2026-12-14)

The current destination already contained the migrated feature work for the native navigation, library, playlists, queue controls, subtitle import/validation, orientation controls and player bridge. The following source-branch fixes were ported onto the destination branch `openhands/os-complete-ui-20261214`:

- `fix/os-http-intent-media-uris` — central `MediaIntentUriPolicy` for VIEW/SEND schemes.
- `fix/os-queue-limit-notice` — queue-cap notice and threshold policy.
- `fix/os-volume-sync-baseline` — MediaStore baseline commit after topology changes and on legacy platforms.
- `fix/playlist-monotonic-timestamps` — playlist `updatedAtMs` no longer regresses after wall-clock rollback.
- `fix/subtitle-reader-zero-byte-progress` — regression test for zero-length bulk reads (reader already made progress).
- `fix/os-005-playback-command-results`, `fix/os-mediastore-scan-bound` — verified present in the destination.

The destination remains a snapshot plus reconciliation, not a full Git-history mirror.