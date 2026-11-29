# KirinBok

**KirinBok** is an Android app project bringing anime watching and manga reading into one library.

The experience takes inspiration from the browsing, library, and reader patterns of [Komikku](https://github.com/komikku-app/komikku) and the anime discovery/player workflow of [Anikku](https://github.com/komikku-app/anikku). KirinBok will use its own UI and implementation.

## Direction

- One app with separate Anime and Manga areas.
- A shared library, history, downloads, and settings area.
- Separate anime and manga extension systems because their package APIs and repository indexes differ.
- Extensions are obtained from external repositories. Extension APKs and extension source code are **not bundled** into KirinBok.
- Android-first, built with Kotlin, Jetpack Compose, and Material 3.

## Extension repositories

The initial catalogue addresses are documented in the app:

- Anime: Yuzono Aniyomi/Anikku repository.
- Manga: Yuzono Komikku/Mihon repository.
- Manga: Keiyoushi repository.

The Extensions screen supports adding, editing, enabling, disabling, removing, and refreshing repositories. Anime JSON and Manga Mihon protobuf/JSON catalogues use separate adapters; successful catalogue snapshots are cached locally. Extension APK verification, explicit Android installer handoff, installed-extension inventory, and compatibility gates are implemented. Third-party source execution remains blocked until the matching Anime or Manga host runtime is integrated.

## Project status

**Phase 0 — foundation: completed.**

**Phase 1 — extension manager and app architecture: completed.**

**Phase 2 — Manga browsing and reader: in progress.** The Manga search/detail/chapter UI, gated source registry, reader modes, saved reading progress, private offline chapter storage, cross-chapter navigation, page preloading, source-header-aware image requests, per-source category/status filter preferences, reader brightness/orientation/full-screen controls, and download pause/resume/cancel/retry are implemented. The remaining major blocker is a compatible KeiSource/Mihon host runtime (libVersion 1.6) and its live authenticated network/source bridge; installed extension APKs are not yet executed by KirinBok. Live-source and real-device validation remain pending.

**Later phases:** Anime browsing and playback (Phase 3), shared Library/history completion (Phase 4), UX/device support (Phase 5), and full testing/release preparation (Phase 6) are not yet complete. The release APK phase remains gated until Phase 6 is complete and release approval is recorded.

The latest Phase 2 unit-test run passed after the Material 3 reader opt-in fix. This is a test result, not a real-device or live-extension verification.

## Build and release policy

The KirinDL-style **KirinBok APK Release** workflow is prepared but remains blocked until the roadmap reaches Phase 6 completion and release approval is explicitly recorded. Before a permitted release build:

1. Update the matching root release note first.
2. Bump NAME and CODE in `builtsrc/version.kt`.
3. Build and verify the signed APKs.
4. Attach the APKs and SHA-256 checksum to a GitHub Release.

The workflow signs the APK using repository Actions secrets. It does not upload APKs as Actions Artifacts. See [docs/BUILD.md](docs/BUILD.md) for the release gate and signing setup.

APK builds remain paused while roadmap implementation and real-device acceptance are incomplete.

## 📋 Auto Changelog

[![File Tracker](https://github.com/lanzmagick/KirinBok/actions/workflows/changelog.yml/badge.svg?branch=main)](https://github.com/lanzmagick/KirinBok/actions/workflows/changelog.yml)

> Recent commit history is generated automatically in **[CHANGELOG.md](CHANGELOG.md)**.

See [docs/ROADMAP.txt](docs/ROADMAP.txt), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/EXTENSIONS.md](docs/EXTENSIONS.md), and [docs/MANGA_RUNTIME.md](docs/MANGA_RUNTIME.md) for the project plan and technical direction.
