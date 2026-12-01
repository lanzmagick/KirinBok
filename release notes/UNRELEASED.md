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

## Phase 1 implementation completed

- Added Downloads and Settings feature areas, independent Player and Reader contracts, and shared core utilities.
- Added persistent Library entries, favourites, and media progress for Anime and Manga.
- Added a persistent download-queue model; actual Anime episode and Manga chapter transfer engines remain in their media phases.
- Added installed-extension inventory, per-KirinBok enable/disable state, Android disabled-state detection, compatibility diagnostics, trusted signer matching, update detection, update/uninstall handoff, and upstream repository links.
- Added metadata-only compatibility checks for AniYomi Anime and Mihon/Komikku Manga package feature flags, source-class declarations, and supported source-library versions.
- Added a mandatory runtime preflight gate. Third-party source instantiation remains deferred until the corresponding media phase integrates its complete source API.
- Added compatibility, source-gate, and shared progress tests. Device-level live install/update/uninstall checks remain part of release acceptance.

## Verification

- GitHub Actions **KirinBok Unit Tests** completed successfully on Phase 1 commit `a198e387` using `:app:testDebugUnitTest`. This included the new compatibility, runtime-gate, and shared-progress tests.
- GitHub Actions **KirinBok File Tracker** completed successfully and regenerated the root changelog.
- No APK build, APK artifact, or GitHub Release was created.


## Phase 2 — Manga browsing and reader (in progress)

- Added a separate Manga source contract and registry. Registration requires an installed Manga extension that passes the Phase 1 media-kind, compatibility, disabled-state, and signing-trust gate.
- Added Manga search, source selection, language filtering, Popular/Latest surfaces, manga details, chapter lists, chapter sorting, and read/unread controls.
- Added a dedicated Manga Reader screen with vertical continuous and horizontal paged modes, LTR/RTL order, single/double-page layout, page progress, restore-last-page, zoom, fit modes, and failed-image retry.
- Added persistent per-chapter reading state and reader preferences.
- Added private offline Manga chapter storage with HTTPS-only page downloads, a 500-page limit, 64 MiB per-page limit, 512 MiB per-chapter limit, hashed path segments, temporary-file cleanup, and a manifest so completed chapters can be opened offline.
- Added the offline Manga storage usage indicator in Downloads and source-registry/reader/offline-path unit tests.
- Added Coil 3 Compose/network dependencies for Manga covers and page images.

### Phase 2 runtime limitation

The Manga screen is wired to the new gated registry, but the registry is empty until a compatible host source runtime registers real sources. Current Yuzono/Keiyoushi extensions use the KeiSource API with libVersion 1.6. KirinBok does not yet include that host runtime/network implementation, and no third-party source class is executed by the new UI. Therefore live source discovery, real authenticated page-header handling, and on-device offline smoke tests remain pending.

## Verification

- GitHub Actions **KirinBok Unit Tests** passed on Phase 2 fix commit `04da0055` using `:app:testDebugUnitTest`; the Manga source-registry, reader-logic, and offline-path tests are included.
- GitHub Actions **KirinBok File Tracker** completed successfully for the Phase 2 implementation commits.
- The first Phase 2 test attempt found a Material 3 experimental API opt-in error in `MangaReaderScreen`; the opt-in was added and the repeat run passed.
- No APK build, APK artifact, or GitHub Release was created.


## Phase 2 — Manga reader and offline transfer follow-up

- Added a lifecycle-independent Manga download manager with persistent source/chapter metadata, pause/resume/cancel, restart recovery, and two bounded retries for network I/O failures and retryable HTTP responses.
- Kept completed page files when pausing so a resumed download skips pages already written successfully; cancellation removes partial chapter data.
- Added Downloads screen controls to resume, retry, pause, cancel, remove queue entries, and delete an individual completed offline chapter.
- Added previous/next chapter navigation in the reader, and preloaded the next three pages through Coil's shared image loader.
- Applied per-page source HTTP headers to visible and preloaded Manga images, while separating image cache keys by header set.
- Added reader brightness presets, orientation selection, immersive full-screen mode, keep-screen-awake, double-tap zoom, and pinch-to-zoom.
- Unit/device verification for these new paths is pending. They have not yet been exercised against a live extension or real device.


## Phase 2 — Manga source filter preferences

- Added an app-facing source filter model for category, status, and other source-defined filters.
- Added control types for multi-select, single-select, text, checkbox, tri-state, sort, header, and separator entries so the app contract can represent common Mihon FilterList controls.
- Added per-source persistence for selected filter values, with stale/removed upstream values safely discarded and invalid checkbox/tri-state values rejected.
- Expanded Manga browse filters with text inputs and checkboxes alongside the existing selection chips; values continue through filtered search, Popular, and Latest contract methods.
- Added unit coverage for text, checkbox, tri-state, sort, structural entries, multi/single select, and saved-value cleanup.
- Live Mihon FilterList conversion, nested group mapping, and application to installed sources remain pending until the KeiSource host runtime is integrated.


## Phase 2 — KeiSource host runtime investigation

- Reviewed the current Keiyoushi libVersion 1.6 extension build, compile-only API, shared core packaging and generated source entry point.
- Confirmed the Keiyoushi Runtime project is an optional shared-module extension for selected sources, not the general Manga host class loader.
- Identified the remaining host requirements: real Mihon source API and network implementation, matching dependency/DI baseline, trusted class loading, FilterList mapping, and live device verification.
- Added docs/MANGA_RUNTIME.md to preserve the findings and implementation sequence. No third-party extension source class has been enabled or executed by this work.

- Marked tablet-specific layout and gesture verification as pending; current pinch/double-tap and double-page controls exist but have not been validated on a tablet device.
