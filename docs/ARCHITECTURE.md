# Architecture

KirinBok is a single Android application with two independent content domains.

## App layers

- app: application startup, navigation, permissions, and app-wide configuration.
- feature/anime: anime discovery, entry details, episode lists, watch history, and player UI.
- feature/manga: manga discovery, entry details, chapter lists, reading history, and reader UI.
- feature/library: combined library, filters, progress, and continue-watching/reading surfaces.
- feature/extensions: repository management, extension details, installation status, and trust prompts.
- engine/player: playback engine, subtitle handling, playback session, and external playback intents.
- engine/reader: page loading, image caching, reading modes, gestures, and chapter navigation.
- engine/extensions: catalogue adapters, package verification, extension class loading, and source bridges.
- data: persistence, repositories, backups, and shared metadata.

KirinBok is one Android Gradle app, separated into responsibility-based Kotlin packages rather than separate Gradle modules. The shared navigation shell remains in `app/ui`. Home, Anime, Manga, Library, Extensions, Downloads, and Settings screens live in `feature/*`; Player and Reader contracts are isolated in `engine/player` and `engine/reader`; reusable helpers live in `core/util`; persistent data stores live in `data/*`. Anime and Manga extension adapters and source contracts remain independent.

## Extension catalogue flow

- `AnimeRepositoryAdapter` fetches and parses the Aniyomi-style JSON catalogue.
- `MangaRepositoryAdapter` independently decodes the Mihon-style protobuf index and its JSON variant.
- `ExtensionRepositoryManager` persists repository settings, enabled state, refresh time, errors, and the count of cached catalogue entries.
- Successful catalogue snapshots are saved to app-private files. A failed refresh records the error without replacing the last good cache.
- `AnimeSourceContract` and `MangaSourceContract` are separate media-specific host contracts.
- `ExtensionCompatibilityPolicy` checks package feature flags, source-class metadata, and supported source-library versions before a runtime can accept an extension.
- `InstalledExtensionInventory` detects separately installed packages, disabled state, trusted signer matches, and newer versions in the matching repository catalogue.
- Updates are downloaded and re-verified through the existing trusted-repository path before Android PackageInstaller receives them. Uninstall remains an explicit Android system confirmation.
- Phase 1 does not instantiate third-party classes. Phase 2 adds `MangaSourceRegistry`, which accepts only Manga sources after the Phase 1 runtime gate, but it is still an app-facing interface and is not a KeiSource APK class loader.
- The current Yuzono/Keiyoushi Manga extensions use the libVersion 1.6 KeiSource family. KirinBok must add a compatible host runtime/network bridge before installed Manga APKs can register real sources. Do not bundle extension APKs, and do not bypass signing, media-kind, disabled-state, or compatibility checks.


## Manga feature and offline reader

- `feature/manga` provides search, source/language selection, details, chapter lists, chapter ordering, read/unread state, Library handoff, and offline download queue controls.
- `MangaReadingStore` persists per-chapter read state and last page; `MangaReaderPreferencesStore` persists vertical/paged, LTR/RTL, fit mode, and double-page settings.
- `engine/reader/MangaReaderLogic` owns page clamping, progress, spread sizing, and direction rules. `feature/manga/reader` is independent from the Anime player.
- `MangaOfflineStore` saves complete chapters beneath app-private `filesDir/offline/manga`, using hashed manga/chapter path segments, HTTPS requests, bounded page/chapter sizes, temp-file replacement, and a completed manifest. Completed chapters can be opened from local file URIs without a source request.
- Page requests from a live extension may require source cookies or custom headers. The future KeiSource host/network bridge must supply those through the image loader before we consider broad source compatibility complete.

## Shared data, separate engines

Anime and manga share app navigation, library access, settings, and local storage patterns. They do not share extension contracts or content execution code.

Anime playback and manga page reading are separate engines. The shared library stores a media type with every entry so that progress and resume actions are routed to the correct engine.

## UI direction

Use Material 3 and a clean, content-first layout. Borrow interaction patterns rather than copying artwork or branding: source browsing and reading controls from Komikku; anime discovery, episode management, and player controls from Anikku.

## Package visibility and safety

`QUERY_ALL_PACKAGES` is used by the extension inventory to identify separately installed AniYomi/Mihon add-on APKs whose package IDs are not known in advance. It supports KirinBok's extension-manager purpose and does not grant access to another app's private data. Source execution remains blocked unless the future matching media runtime passes package kind, compatibility, enabled-state, and signing-trust checks.

## Reliability

- Keep extension catalogue parsing isolated by format.
- Do not execute extension code before package identity and signature checks.
- Use Android's package installation consent flow where required.
- Keep progress writes resilient to process death.
- Do not make the home screen depend on one source being online.

## Build and release automation

The **KirinBok APK Release** workflow follows the two-starting-method pattern used by KirinDL: a manual Actions dispatch for the repository owner, and a trigger-file push that ChatGPT can create when explicitly asked to build. The release channel is selected as Stable or Pre-release.

Before compiling, the workflow reads NAME and CODE from `builtsrc/version.kt` and requires the matching `release notes/<version>.md` file. It prepares signing from repository Actions secrets, runs unit tests, builds the Release APK, verifies its package/version/signature, and publishes the APK with SHA-256 checksums as GitHub Release assets. APKs are not uploaded as Actions Artifacts. The workflow does not automatically change the app version.

APK builds are deliberately not started by normal source commits. The KirinDL-style release workflow was prepared early at the user's request, but a workflow-level roadmap gate blocks both manual dispatch and trigger-file starts until Phase 6 is complete and the roadmap explicitly records release approval.

## Changelog automation

The root `CHANGELOG.md` is generated from Git history by the **KirinBok File Tracker** workflow. It records recent commits, authors, timestamps in Asia/Kuala_Lumpur, commit links, and changed-file statuses. README and generated tracker files are excluded from history entries to prevent self-generated commits from cluttering the changelog.

The tracker only updates changelog documentation. It does not compile or publish APKs.
