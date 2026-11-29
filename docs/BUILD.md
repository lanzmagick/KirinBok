# APK Build & Release

KirinBok uses the same two-starting-method pattern as the KirinDL release workflow.

## 1. Manual method — repository owner

1. Open **Actions** in the KirinBok GitHub repository.
2. Select **KirinBok APK Release**.
3. Select the stable or prerelease release channel.
4. Optionally enter a run title, then click **Run workflow**.

## 2. Trigger-file method — ChatGPT

When asked to prepare and run a KirinBok build, ChatGPT updates exactly one trigger file on main:

- `.github/triggers/release.trigger` — stable release.
- `.github/triggers/prerelease.trigger` — pre-release.

The workflow runs from that push. Both trigger files must never be changed in the same push. Trigger files are intentionally not pre-created during workflow setup, so adding the workflow does not start an APK build.

## Release variants

The workflow exposes two release channels:

- **Stable** — publishes a normal GitHub Release and marks it as the latest release.
- **Pre-release** — publishes the same signed Release APK format as a pre-release and does not mark it as latest.

Both channels compile the Android release build type. The channel controls the GitHub Release metadata; it does not create a different app package.

## APK variants

The Release build creates five APKs, matching KirinDL's ABI split pattern:

- Universal — works across supported ABIs.
- ARM64-v8a.
- ARMv7 (armeabi-v7a).
- x86.
- x86_64.

Every APK is checked for the expected package ID, version name, version code, and signing certificate. A SHA256SUMS.txt file is generated for all five APKs and published beside them.

## Required version workflow

Before any APK build:

1. Create or update the release note at `release notes/<version>.md`.
2. Update NAME and CODE in `builtsrc/version.kt`.
3. Confirm the release note heading contains `KirinBok <version>`.
4. Start the selected workflow method.

The workflow reads the version from `builtsrc/version.kt`; it does not silently invent or increment a version.

## Signing secrets

Add only these two repository Actions secrets before the first release build:

- `KIRINBOK_KEYSTORE_BASE64` — the keystore file encoded as Base64.
- `KIRINBOK_KEYSTORE_PASSWORD` — the keystore password.

For the initial setup, the workflow uses the fixed alias `kirinbok` and reuses the same password for the key password. These are defaults prepared for later; adjust the alias/password convention if the keystore you provide uses different values.

The workflow reconstructs the keystore only inside the runner, verifies the signature, and removes the temporary signing files at the end. Never commit the keystore or password.

## APK destination

The signed APK and `SHA256SUMS.txt` are attached to the GitHub Release. The workflow does **not** upload APKs as GitHub Actions Artifacts.

## Current status

The workflow is installed but has not been run. It checks docs/ROADMAP.txt and stops before compilation unless Phase 6 is marked COMPLETED and RELEASE BUILD APPROVAL is explicitly set to APPROVED. Normal source commits do not trigger APK builds. The first build should be started only after the roadmap reaches a testable/release-ready stage and the release notes, version, and signing secrets are ready.
