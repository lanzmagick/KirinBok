# Manga host runtime research — KeiSource 1.6

**Status:** Research completed; host runtime not integrated. This document records why the existing Manga source contract cannot yet execute installed Yuzono/Keiyoushi source APKs.

## What the extension targets

Current Keiyoushi extensions declare libVersion 1.6 and annotate their source class with @Source, extending keiyoushi.source.KeiSource. KSP generates an entry-point subclass and injects source metadata such as name, language, ID, and base URL from the Gradle source declaration.

References:
- [Keiyoushi extension authoring guide](https://github.com/keiyoushi/extensions-source/blob/main/CONTRIBUTING.md)
- [Keiyoushi extension build plugin](https://github.com/keiyoushi/extensions-source/blob/main/gradle/build-logic/src/main/kotlin/ExtensionPlugin.kt)
- [Keiyoushi source base class](https://github.com/keiyoushi/extensions-source/blob/main/core/src/main/kotlin/keiyoushi/source/KeiSource.kt)

## Why adding one dependency is not enough

The Keiyoushi extension build plugin compiles its shared core code into the extension payload, but declares the Mihon/Tachiyomi extension API and shared dependency bundle as compile-only. Its extension-JAR packaging task removes classes already supplied by that compile-only classpath. This means the installed extension expects the host app to supply the matching API and runtime dependency classes.

The com.github.keiyoushi:extensions-lib v1.6 repository is a compile-time compatibility API. In that artifact, classes such as eu.kanade.tachiyomi.network.NetworkHelper and the HttpSource.network property contain Stub! placeholders; they are not a usable network implementation to include as KirinBok's runtime API.

Relevant references:
- [Keiyoushi v1.6 extension API](https://github.com/keiyoushi/extensions-lib/tree/42255ee5fa/library/src/main/java)
- [NetworkHelper compatibility stub](https://github.com/keiyoushi/extensions-lib/blob/42255ee5fa/library/src/main/java/eu/kanade/tachiyomi/network/NetworkHelper.kt)
- [HttpSource compatibility stub](https://github.com/keiyoushi/extensions-lib/blob/42255ee5fa/library/src/main/java/eu/kanade/tachiyomi/source/online/HttpSource.kt)
- [Keiyoushi extension JAR packaging logic](https://github.com/keiyoushi/extensions-source/blob/main/gradle/build-logic/src/main/kotlin/io/github/keiyoushi/gradle/tasks/CreateExtensionJarTask.kt)

## Keiyoushi Runtime is a separate feature

The [Keiyoushi Runtime repository](https://github.com/keiyoushi/runtime) describes itself as shared code that selected Keiyoushi extensions install as a separate extension. It supplies optional modules required by those extensions; it is not the general Manga APK class loader and does not replace the Mihon source API/network host.

## Host requirements still outstanding

Before a real Manga source can be registered, KirinBok needs a compatible host implementation that provides all of the following as a matched set:

1. The exact Mihon extension API surface required by libVersion 1.6, including source models, HttpSource, page and filter models, and the real host network helper.
2. The networking behavior expected by KeiSource and its bundled Keiyoushi core: user-agent, cookies, Cloudflare handling, exception translation, rate limiting, browser/WebView helpers, and source-specific request/image headers.
3. The dependency and initialization baseline expected by the extension compiler, including Kotlin/coroutines, serialization, OkHttp/Okio, Jsoup, Injekt and any optional Keiyoushi runtime modules. A mismatched binary can load successfully and still fail with linkage errors on search or page requests.
4. A trusted extension loader that checks package metadata, exact supported lib version, signing key, enabled state and media kind before loading; uses an isolated/delegate-last class loader with a deliberate parent API classpath; and handles class/linkage failures per extension without crashing the app.
5. An adapter that maps Mihon search, popular/latest, details, chapter, page and FilterList values into MangaSourceContract, including filter and authenticated image-header plumbing already prepared in the KirinBok UI.
6. License/notice review and regression tests for catalogue fixtures, one real trusted extension, cancellation, network failures, chapter images and offline reopening.

Mihon's current [ExtensionLoader implementation](https://github.com/mihonapp/mihon/blob/main/app/src/main/java/eu/kanade/tachiyomi/extension/util/ExtensionLoader.kt) is a useful reference: it checks supported library versions and trust before creating a class loader and instantiating source classes. It is app-internal code, not a ready-made standalone dependency for KirinBok. Do not point a generic DexClassLoader at an extension APK and assume its compile-only host APIs will be available.

## Current KirinBok boundary

KirinBok currently has:
- package/install signature verification and a gated Manga source registry;
- a separate Manga source contract and reader;
- app-side filter controls for select, text, checkbox, tri-state, sort, header, and separator values, with per-source preference storage;
- private offline chapter storage, resumable downloads, page-header-aware image requests and preloading.

KirinBok does **not** yet have the host API/network/class-loading implementation described above. The Manga registry therefore remains empty until a compatible runtime adapter is integrated. No installed third-party Manga source class is currently executed.

## Next implementation sequence

1. Select and pin the Mihon source API / host dependency revision compatible with the repository's target extension index.
2. Add the required host API and dependency implementations with their original notices, rather than compile-time stubs.
3. Implement the trusted source loader and KeiSource adapter.
4. Map live Mihon filters, chapter/page data and source-specific request headers into KirinBok's app-facing model.
5. Add fake-source and compatibility tests, then verify one user-pinned Yuzono/Keiyoushi extension on a real Android device.
6. Verify offline chapter reading with network access disabled.

Do not mark Phase 2 completed until those live-source and real-device exit criteria pass.
