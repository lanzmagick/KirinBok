package app.kirinbok.engine.extensions.manga

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class MangaRepositoryAdapterTest {
    @Test
    fun decodesGzipCompressedMihonProtobufIndex() {
        val encoded = ProtoBuf.encodeToByteArray(
            MangaRepositoryIndex.serializer(),
            MangaRepositoryIndex(name = "Compressed Store"),
        )
        val compressed = ByteArrayOutputStream().use { output ->
            GZIPOutputStream(output).use { gzip -> gzip.write(encoded) }
            output.toByteArray()
        }

        val decoded = MangaRepositoryAdapter().decodeIndex(compressed)

        assertEquals("Compressed Store", decoded.name)
    }

    @Test
    fun decodesMihonProtobufExtensionList() {
        val record = MangaExtensionRecord(
            name = "Sample Manga",
            packageName = "eu.kanade.tachiyomi.extension.en.sample",
            resources = MangaExtensionResources(
                apkUrl = "https://example.org/apk/sample.apk",
                iconUrl = "https://example.org/icon/sample.png",
            ),
            extensionLib = "1.6",
            versionCode = 5L,
            versionName = "1.6.5",
            contentWarning = MangaContentWarning.SAFE,
            sources = listOf(
                MangaExtensionSource(
                    id = 100L,
                    name = "Sample Source",
                    language = "en",
                    homeUrl = "https://example.org",
                ),
            ),
        )
        val bytes = ProtoBuf.encodeToByteArray(
            MangaRepositoryIndex.serializer(),
            MangaRepositoryIndex(
                name = "Sample Store",
                extensionList = MangaExtensionList(listOf(record)),
            ),
        )
        val decoded = MangaRepositoryAdapter().decodeIndex(bytes)
        assertEquals("Sample Store", decoded.name)
        assertEquals("Sample Manga", decoded.extensionList?.extensions?.single()?.name)
        assertEquals(5L, decoded.extensionList?.extensions?.single()?.versionCode)
    }
}
