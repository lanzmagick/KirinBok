# Extension repositories and compatibility

KirinBok keeps extension APKs and extension source code outside the app bundle. It reads catalogue metadata from external repositories; the user decides which extension to trust and install later.

## Initial repositories

### Anime

Yuzono Aniyomi / Anikku catalogue:

https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json

This is an Aniyomi-style JSON catalogue. The Anime adapter accepts the common list-based index shape and maps package, APK, language, version, icon, and NSFW metadata.

### Manga

Yuzono Komikku / Mihon catalogue:

https://github.com/yuzono/manga-repo/raw/repo/index.pb

Keiyoushi catalogue:

https://github.com/keiyoushi/extensions/raw/repo/index.pb

Manga indexes use the Mihon extension-store protobuf model. The current model separates store metadata from an optional extension list or extension-list URL, and records package, resource, library version, version code/name, content warning, and source metadata.

## Why adapters remain separate

The Anime repository is not parsed as a Mihon manga store. Package identifiers, source APIs, library versions, and runtime requirements differ.

Implemented catalogue components:

- `AnimeRepositoryAdapter`: fetches and parses the Aniyomi-style Anime JSON index.
- `MangaRepositoryAdapter`: decodes the Mihon Manga protobuf index and JSON representation.
- `ExtensionRepositoryManager`: adds, edits, enables, disables, removes, and refreshes repositories.
- Catalogue entries are cached in app-private storage. A failed refresh leaves the previous successful catalogue intact.
- The Extensions screen provides Anime/Manga sections, search, language filtering, refresh status, cached entry details, and signing-key trust controls.
- Anime signing metadata is read from repo.json (with index.json fallback); Manga signing metadata comes from the Mihon store index.
- Published fingerprints are not trusted automatically. The user must explicitly pin or revoke a fingerprint; a changed repository key blocks verification until reviewed again.
- ExtensionPackageVerifier validates the APK package ID, version name/code, and signer certificate before any Android installer handoff.

## Transport and input validation

- Repository and APK/resource URLs must use HTTPS.
- Index downloads are limited to 16 MiB.
- Gzip-compressed Mihon protobuf indexes and extension-list payloads are decompressed before parsing.
- Duplicate repositories within the same content section are rejected.
- Malformed indexes and network failures are shown against their repository.
- Catalogue snapshots contain metadata only. An APK is downloaded only after an explicit user action, into app-private storage for verification; no extension source code is executed by this phase.

## Trust and distribution

- No extension APK or extension source file is embedded in KirinBok.
- Repository addresses are defaults, not a guarantee that upstream sources remain available.
- APK metadata and signing fingerprints are verified before any installer handoff. The verifier requires the published fingerprint to match the user's explicitly pinned key.
- Extension APKs download to app-private storage with a 128 MiB bound and HTTPS-only redirects. Partial files are removed on failure.
- After package/version/signer verification, an explicit Install button creates an Android PackageInstaller session from the verified private APK.
- Android's installer confirmation is launched when required. KirinBok never silently installs; the user must confirm the system prompt.
- Install results are persisted and displayed as pending, installed, cancelled, or failed.
- Installed extension inventory, per-KirinBok disable state, update detection, and explicit Android update/uninstall handoff are implemented.
- The Manga app-facing source contract/registry is now present, but it is not a package class loader and no installed Manga extension is executed by it.
- Current Yuzono/Keiyoushi sources use the KeiSource libVersion 1.6 API family. A compatible host runtime and source network bindings are still required before live source browsing is enabled.
- Third-party extension code must not be loaded before package compatibility, signing trust, media-kind, and enabled-state checks.
- Mihon warns that third-party repositories/extensions can have broad access to the app; see its [extension safety guidance](https://mihon.app/docs/faq/browse/extensions).

## Current status

Phase 1 repository/package management and install handoff are complete. Phase 2 adds the Manga browsing/detail/chapter UI, gated source registry, persistent reading progress, reading modes, and private offline chapter storage. The matching KeiSource/Mihon host runtime remains the blocker for live installed Manga sources; installing an APK does not by itself make it executable by KirinBok.


## Phase 2 reader and download integration

The Manga reader applies source-provided page headers to Coil image requests and preloads the next three pages using the same request builder. Header sets are included in image cache keys to avoid reusing a cached image across different authenticated request contexts. These headers come from the future source adapter; this UI wiring does not itself execute a KeiSource class.

Offline Manga transfers are coordinated independently from the Compose screen lifecycle. Pause preserves atomically written pages for resume; cancel deletes partial chapter data; retry is limited to two additional attempts for network I/O and retryable HTTP failures. The Downloads screen exposes transfer controls and per-chapter cleanup.

The remaining Phase 2 blocker is still the actual KeiSource/Mihon libVersion 1.6 host runtime. Upstream extension classes depend on host API and network implementation classes, not just the app-facing Manga contract. Do not load an extension APK into a generic class loader until its complete host classpath, network bindings, dependency compatibility, security boundary, and licence/attribution review are in place and tested.


## Phase 2 source filter preferences

The app-facing Manga source contract now exposes optional category/status/other filter groups and filtered search, popular, and latest methods. Filter values are persisted per source, so choosing a different Manga source does not overwrite another source's preferences. The UI only renders groups supplied by the active source adapter and sanitizes stored selections if an upstream source changes its available options.

This does not yet provide live Keiyoushi filter values: the runtime adapter must translate Mihon FilterList objects into these app-facing models once the compatible KeiSource host runtime is integrated.


## KeiSource host runtime research

Current Yuzono/Keiyoushi Manga extensions target KeiSource libVersion 1.6. Their extensions-lib dependency is a compile-time API, not a complete runtime implementation. The extension build expects the host to supply the corresponding Mihon source API and network/dependency classes. The separate Keiyoushi Runtime APK provides optional shared modules for particular extensions; it is not the generic source loader.

KirinBok must not execute these APKs through a generic class loader until a matching source API, host network helpers, dependency baseline, source adapter and trust checks are implemented. The technical investigation and integration sequence are documented in [MANGA_RUNTIME.md](MANGA_RUNTIME.md).
