# KirinBok — Unreleased development notes

These notes track roadmap work in progress. They are not a published release and do not change the app version.

## Phase 1 — Extension repository foundation

- Added separate Anime JSON and Manga Mihon protobuf/JSON catalogue adapters, including gzip-compressed Mihon indexes.
- Added distinct Anime and Manga source contracts.
- Added repository add/edit/enable/disable/remove/refresh controls.
- Added HTTPS URL validation, duplicate checks, bounded index downloads, and refresh error handling.
- Retrieved Anime and Manga repository signing-key fingerprints and surfaced missing fingerprints as an installation blocker.
- Added explicit per-repository signing-key pin/revoke controls; changed keys block APK verification until reviewed.
- Added APK metadata and signer verification against both the published and user-pinned fingerprints.
- Added bounded HTTPS APK downloads to app-private storage and explicit Android PackageInstaller session handoff.
- Added persisted pending/installed/cancelled/failed installation outcomes from the Android system installer.
- Added last-known-good catalogue caching, extension search, and language filtering.
- Kept third-party extension APKs and source code outside the KirinBok app bundle.

## Still pending in Phase 1

- Android install-result tracking, extension update/uninstall handling, and installed/disabled/incompatible extension state management.
- Safe source implementation loading and compatibility checks.
- Full app folder separation and broader integration tests.

## Verification

- GitHub Actions **KirinBok Unit Tests** completed successfully for the Phase 1 PackageInstaller/session and result-state changes using `:app:testDebugUnitTest` only. No APK was assembled or released.
