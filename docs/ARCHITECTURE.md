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

The first scaffold currently places the UI shell in the app module. These boundaries are the target as the project grows; they are not all implemented modules yet.

## Shared data, separate engines

Anime and manga share app navigation, library access, settings, and local storage patterns. They do not share extension contracts or content execution code.

Anime playback and manga page reading are separate engines. The shared library stores a media type with every entry so that progress and resume actions are routed to the correct engine.

## UI direction

Use Material 3 and a clean, content-first layout. Borrow interaction patterns rather than copying artwork or branding: source browsing and reading controls from Komikku; anime discovery, episode management, and player controls from Anikku.

## Reliability

- Keep extension catalogue parsing isolated by format.
- Do not execute extension code before package identity and signature checks.
- Use Android's package installation consent flow where required.
- Keep progress writes resilient to process death.
- Do not make the home screen depend on one source being online.

## Build and release automation

The **KirinBok APK Release** workflow follows the two-starting-method pattern used by KirinDL: a manual Actions dispatch for the repository owner, and a trigger-file push that ChatGPT can create when explicitly asked to build. The release channel is selected as Stable or Pre-release.

Before compiling, the workflow reads NAME and CODE from `builtsrc/version.kt` and requires the matching `release notes/<version>.md` file. It prepares signing from repository Actions secrets, runs unit tests, builds the Release APK, verifies its package/version/signature, and publishes the APK with SHA-256 checksums as GitHub Release assets. APKs are not uploaded as Actions Artifacts. The workflow does not automatically change the app version.

APK builds are deliberately not started by normal source commits. Trigger files are only created/updated when a build has been requested and the project is ready.

## Changelog automation

The root `CHANGELOG.md` is generated from Git history by the **KirinBok File Tracker** workflow. It records recent commits, authors, timestamps in Asia/Kuala_Lumpur, commit links, and changed-file statuses. README and generated tracker files are excluded from history entries to prevent self-generated commits from cluttering the changelog.

The tracker only updates changelog documentation. It does not compile or publish APKs.
