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
- Update handling, uninstall controls, and dynamic source execution are not implemented yet.
- Third-party extension code must not be loaded before package compatibility and signing checks.
- Mihon warns that third-party repositories/extensions can have broad access to the app; see its [extension safety guidance](https://mihon.app/docs/faq/browse/extensions).

## Current status

Repository management, catalogue parsing, explicit signing-key pinning, bounded APK download, local package/signature verification, and Android Package Installer handoff are implemented as the Phase 1 foundation. Install-result tracking, extension update/uninstall handling, and dynamic source loading remain pending Phase 1.3–1.4.
