package app.kirinbok.engine.extensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionCompatibilityPolicyTest {
    @Test fun animeLibrarySixteenIsAccepted() {
        val result = ExtensionCompatibilityPolicy.evaluate(ExtensionKind.ANIME, setOf(ExtensionCompatibilityPolicy.ANIME_FEATURE),
            mapOf(ExtensionCompatibilityPolicy.ANIME_SOURCE_CLASS to "sample.Source; sample.Other"), "16.42")
        assertTrue(result.isCompatible)
        assertEquals(listOf("sample.Source", "sample.Other"), result.sourceClassNames)
        assertEquals("16", result.libraryVersion)
    }
    @Test fun wrongAnimeFeatureIsRejected() {
        val result = ExtensionCompatibilityPolicy.evaluate(ExtensionKind.ANIME, setOf(ExtensionCompatibilityPolicy.MANGA_FEATURE),
            mapOf(ExtensionCompatibilityPolicy.ANIME_SOURCE_CLASS to "sample.Source"), "16.42")
        assertFalse(result.isCompatible)
        assertTrue(result.reason.orEmpty().contains("feature"))
    }
    @Test fun unsupportedAnimeLibraryIsRejected() {
        val result = ExtensionCompatibilityPolicy.evaluate(ExtensionKind.ANIME, setOf(ExtensionCompatibilityPolicy.ANIME_FEATURE),
            mapOf(ExtensionCompatibilityPolicy.ANIME_SOURCE_CLASS to "sample.Source"), "11.9")
        assertFalse(result.isCompatible)
        assertTrue(result.reason.orEmpty().contains("Unsupported anime"))
    }
    @Test fun mangaLibrarySixteenIsAccepted() {
        val result = ExtensionCompatibilityPolicy.evaluate(ExtensionKind.MANGA, setOf(ExtensionCompatibilityPolicy.MANGA_FEATURE),
            mapOf(ExtensionCompatibilityPolicy.MANGA_SOURCE_CLASS to "sample.MangaSource", ExtensionCompatibilityPolicy.MANGA_LIBRARY_VERSION to "1.6"), "1.6.321")
        assertTrue(result.isCompatible)
        assertEquals("1.6", result.libraryVersion)
    }
    @Test fun unsupportedMangaLibraryIsRejected() {
        val result = ExtensionCompatibilityPolicy.evaluate(ExtensionKind.MANGA, setOf(ExtensionCompatibilityPolicy.MANGA_FEATURE),
            mapOf(ExtensionCompatibilityPolicy.MANGA_SOURCE_CLASS to "sample.MangaSource", ExtensionCompatibilityPolicy.MANGA_LIBRARY_VERSION to "1.2"), "1.2.1")
        assertFalse(result.isCompatible)
        assertTrue(result.reason.orEmpty().contains("1.4 or 1.6"))
    }
    @Test fun missingSourceClassIsRejected() {
        val result = ExtensionCompatibilityPolicy.evaluate(ExtensionKind.MANGA, setOf(ExtensionCompatibilityPolicy.MANGA_FEATURE),
            mapOf(ExtensionCompatibilityPolicy.MANGA_LIBRARY_VERSION to "1.6"), "1.6.321")
        assertFalse(result.isCompatible)
        assertTrue(result.reason.orEmpty().contains("source-class"))
    }
}
