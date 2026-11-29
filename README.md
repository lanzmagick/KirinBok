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

The Extensions screen now supports adding, editing, enabling, disabling, removing, and refreshing repositories. Anime JSON and Manga Mihon protobuf/JSON catalogues use separate adapters; successful catalogue snapshots are cached locally. Extension package installation, signature verification, and source execution are not implemented yet.

## Project status

**Phase 1 — extension manager foundation in progress**

Currently included: Android project structure, Material 3 navigation shell, separate Anime/Manga/Library screens, editable external repositories, separate Anime JSON and Manga protobuf catalogue adapters, local catalogue caching, search/language filters, and independent Anime/Manga source contracts.

Not yet included: extension APK installation and signature verification, loading third-party source code, online playback, manga page fetching, offline downloads, or a release APK.

## Build and release policy

The KirinDL-style **KirinBok APK Release** workflow is prepared but has not been run. It offers two ways to start a build:

- **Manual (you):** GitHub Actions → KirinBok APK Release → Run workflow, then choose Stable or Pre-release.
- **Trigger file (ChatGPT):** when you ask me to build, I update one release trigger file on main to start the same workflow.

Before a build, update the release note first and then bump NAME and CODE in `builtsrc/version.kt`. The workflow validates both, signs the APK using repository Actions secrets, and attaches the APK plus SHA-256 checksum to a GitHub Release. It does not upload APKs as Actions Artifacts.

APK builds remain paused until the roadmap reaches a testable/release-ready stage. See [docs/BUILD.md](docs/BUILD.md) for the two methods and signing setup.

## 📋 Auto Changelog

[![File Tracker](https://github.com/lanzmagick/KirinBok/actions/workflows/changelog.yml/badge.svg?branch=main)](https://github.com/lanzmagick/KirinBok/actions/workflows/changelog.yml)

> Recent commit history is generated automatically in **[CHANGELOG.md](CHANGELOG.md)**.

See [docs/ROADMAP.txt](docs/ROADMAP.txt), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and [docs/EXTENSIONS.md](docs/EXTENSIONS.md) for the project plan and technical direction.
