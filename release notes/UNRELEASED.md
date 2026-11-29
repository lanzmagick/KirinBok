# KirinBok — Unreleased development notes

These notes track roadmap work in progress. They are not a published release and do not change the app version.

## Phase 1 — Extension repository foundation

- Added separate Anime JSON and Manga Mihon protobuf/JSON catalogue adapters, including gzip-compressed Mihon indexes.
- Added distinct Anime and Manga source contracts.
- Added repository add/edit/enable/disable/remove/refresh controls.
- Added HTTPS URL validation, duplicate checks, bounded index downloads, and refresh error handling.
- Retrieved Anime and Manga repository signing-key fingerprints and surfaced missing fingerprints as an installation blocker.
- Added last-known-good catalogue caching, extension search, and language filtering.
- Kept third-party extension APKs and source code outside the KirinBok app bundle.

## Still pending in Phase 1

- Bounded APK downloads to app-private storage and temporary-file cleanup.
- Android installer consent and explicit install/update handoff.
- Extension uninstall handling.
- Safe source implementation loading and compatibility checks.
- Full app folder separation and broader integration tests.
