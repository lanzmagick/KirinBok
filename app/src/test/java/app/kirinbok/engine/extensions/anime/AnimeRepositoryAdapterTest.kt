package app.kirinbok.engine.extensions.anime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeRepositoryAdapterTest {
    private val adapter = AnimeRepositoryAdapter()

    @Test
    fun parsesAniyomiListAndResolvesRelativeApkUrls() {
        val source = """
            {"list":[{"name":"Sample Anime","pkg":"eu.kanade.tachiyomi.animeextension.en.sample",
            "apk":"apk/sample.apk","lang":"en","code":12,"version":"14.12","nsfw":0}]}
        """.trimIndent()
        val result = adapter.parse(source.toByteArray(), "https://example.org/repo/index.min.json")
        assertEquals(1, result.size)
        assertEquals("Sample Anime", result.single().name)
        assertEquals("https://example.org/repo/apk/sample.apk", result.single().apkUrl)
        assertEquals("en", result.single().language)
    }

    @Test
    fun keepsHighestVersionForDuplicatePackages() {
        val source = """
            [
              {"name":"Old","pkg":"sample.pkg","apk":"old.apk","lang":"en","code":1,"version":"1"},
              {"name":"New","pkg":"sample.pkg","apk":"new.apk","lang":"en","code":2,"version":"2"}
            ]
        """.trimIndent()
        val result = adapter.parse(source.toByteArray(), "https://example.org/index.min.json")
        assertEquals(1, result.size)
        assertEquals("New", result.single().name)
        assertEquals(2L, result.single().versionCode)
    }

    @Test
    fun rejectsMalformedCatalogue() {
        val result = runCatching {
            adapter.parse("""{"notTheCatalogue":[]}""".toByteArray(), "https://example.org/index.min.json")
        }
        assertTrue(result.isFailure)
    }
}
