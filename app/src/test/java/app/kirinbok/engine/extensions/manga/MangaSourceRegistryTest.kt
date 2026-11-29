package app.kirinbok.engine.extensions.manga

import app.kirinbok.engine.extensions.ExtensionCompatibilityResult
import app.kirinbok.engine.extensions.ExtensionCompatibilityState
import app.kirinbok.engine.extensions.ExtensionKind
import app.kirinbok.engine.extensions.InstalledExtensionInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaSourceRegistryTest {
    private class FakeSource(
        override val id: Long,
        override val name: String = "Sample Manga",
        override val language: String = "en",
    ) : MangaSourceContract {
        override suspend fun search(query: String) = emptyList<MangaSearchResult>()
        override suspend fun getDetails(mangaId: String) =
            MangaDetails(mangaId, "Sample", null, null, emptyList())
        override suspend fun getChapters(mangaId: String) = emptyList<MangaChapter>()
        override suspend fun getPages(chapterUrl: String) = emptyList<MangaPage>()
    }

    private fun installed(
        compatibility: ExtensionCompatibilityResult = ExtensionCompatibilityResult(
            ExtensionCompatibilityState.COMPATIBLE, null, listOf("sample.MangaSource"), "1.6",
        ),
        kind: ExtensionKind = ExtensionKind.MANGA,
    ) = InstalledExtensionInfo(
        packageName = "sample.manga.extension",
        name = "Sample Manga Extension",
        kind = kind,
        versionName = "1.6.1",
        versionCode = 1L,
        language = "en",
        compatibility = compatibility,
        isDisabledInKirinBok = false,
        isDisabledInAndroid = false,
        isTrusted = true,
        upstreamRepositoryName = "Manga repo",
        upstreamRepositoryUrl = "https://example.test/index.pb",
        updateCandidate = null,
    )

    @Test
    fun registersAndUnregistersMangaSources() {
        MangaSourceRegistry.clear()
        val source = FakeSource(42L)
        MangaSourceRegistry.register(installed(), listOf(source))

        assertEquals(1, MangaSourceRegistry.sources.value.size)
        assertEquals("Sample Manga", MangaSourceRegistry.source(42L)?.source?.name)

        MangaSourceRegistry.unregister("sample.manga.extension")
        assertTrue(MangaSourceRegistry.sources.value.isEmpty())
    }

    @Test
    fun rejectsDuplicateSourceIdsAcrossExtensions() {
        MangaSourceRegistry.clear()
        MangaSourceRegistry.register(installed(), listOf(FakeSource(42L)))

        val secondExtension = installed().copy(packageName = "another.manga.extension")
        assertThrows(IllegalArgumentException::class.java) {
            MangaSourceRegistry.register(secondExtension, listOf(FakeSource(42L, "Duplicate")))
        }
        MangaSourceRegistry.clear()
    }

    @Test
    fun rejectsWrongMediaKind() {
        MangaSourceRegistry.clear()
        assertThrows(SecurityException::class.java) {
            MangaSourceRegistry.register(installed(kind = ExtensionKind.ANIME), listOf(FakeSource(99L)))
        }
        assertTrue(MangaSourceRegistry.sources.value.isEmpty())
    }

    @Test
    fun rejectsIncompatibleInstalledPackage() {
        MangaSourceRegistry.clear()
        val incompatible = ExtensionCompatibilityResult(
            ExtensionCompatibilityState.INCOMPATIBLE,
            "Unsupported Manga extension library version.",
            emptyList(),
            "1.2",
        )
        assertThrows(SecurityException::class.java) {
            MangaSourceRegistry.register(installed(compatibility = incompatible), listOf(FakeSource(100L)))
        }
        assertTrue(MangaSourceRegistry.sources.value.isEmpty())
    }
}
