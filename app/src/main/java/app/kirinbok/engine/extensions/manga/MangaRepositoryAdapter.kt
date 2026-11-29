package app.kirinbok.engine.extensions.manga

import app.kirinbok.engine.extensions.MangaExtension
import app.kirinbok.engine.extensions.MangaSourceInfo
import app.kirinbok.engine.extensions.http.ExtensionHttpClient
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber

class MangaRepositoryAdapter {
    private companion object {
        const val MAX_DECOMPRESSED_INDEX_BYTES = 16 * 1024 * 1024
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun fetch(indexUrl: String): List<MangaExtension> {
        val indexBytes = ExtensionHttpClient.getBytes(indexUrl)
        val index = withContext(Dispatchers.Default) { decodeIndex(indexBytes) }
        var resourceBaseUrl = indexUrl

        val records = when {
            !index.extensionListUrl.isNullOrBlank() -> {
                val listUrl = ExtensionHttpClient.resolveUrl(indexUrl, index.extensionListUrl)
                resourceBaseUrl = listUrl
                val listBytes = ExtensionHttpClient.getBytes(listUrl)
                withContext(Dispatchers.Default) { decodeExtensionList(listBytes).extensions }
            }
            index.extensionList != null -> index.extensionList.extensions
            else -> emptyList()
        }
        if (records.isEmpty()) throw IllegalArgumentException("Manga index contains no extension entries.")

        return records.map { extension ->
            val languages = extension.sources.map { it.language }.filter { it.isNotBlank() }.distinct()
            MangaExtension(
                name = extension.name,
                packageName = extension.packageName,
                versionName = extension.versionName,
                versionCode = extension.versionCode,
                extensionLib = extension.extensionLib,
                language = if (languages.size == 1) languages.first() else "all",
                apkUrl = ExtensionHttpClient.resolveUrl(resourceBaseUrl, extension.resources.apkUrl),
                iconUrl = if (extension.resources.iconUrl.isBlank()) "" else
                    ExtensionHttpClient.resolveUrl(resourceBaseUrl, extension.resources.iconUrl),
                contentWarning = extension.contentWarning.name,
                sources = extension.sources.map { source ->
                    MangaSourceInfo(source.id, source.name, source.language, source.homeUrl)
                },
                signingKeyFingerprint = index.signingKey
                    .filterNot { it == ':' || it.isWhitespace() }
                    .lowercase()
                    .takeIf { value ->
                        value.length == 64 && value.all { char -> char in '0'..'9' || char in 'a'..'f' }
                    },
            )
        }.groupBy { it.packageName }
            .values.map { group -> group.maxBy { it.versionCode } }
            .sortedBy { it.name.lowercase() }
    }

    @OptIn(ExperimentalSerializationApi::class)
    internal fun decodeIndex(bytes: ByteArray): MangaRepositoryIndex {
        val payload = decompressIfGzipped(bytes)
        return if (payload.firstOrNull()?.toInt()?.toChar() == '{') {
            json.decodeFromString(payload.toString(Charsets.UTF_8))
        } else {
            ProtoBuf.decodeFromByteArray(MangaRepositoryIndex.serializer(), payload)
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    internal fun decodeExtensionList(bytes: ByteArray): MangaExtensionList {
        val payload = decompressIfGzipped(bytes)
        return if (payload.firstOrNull()?.toInt()?.toChar() == '{') {
            json.decodeFromString(payload.toString(Charsets.UTF_8))
        } else {
            ProtoBuf.decodeFromByteArray(MangaExtensionList.serializer(), payload)
        }
    }

    private fun decompressIfGzipped(bytes: ByteArray): ByteArray {
        val isGzip = bytes.size >= 2 &&
            bytes[0] == 0x1f.toByte() &&
            bytes[1] == 0x8b.toByte()
        if (!isGzip) return bytes
        return GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_DECOMPRESSED_INDEX_BYTES) {
                    "Decompressed manga index is larger than the 16 MiB safety limit."
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class MangaRepositoryIndex(
    @ProtoNumber(1) val name: String = "",
    @ProtoNumber(2) val badgeLabel: String = "",
    @ProtoNumber(3) val signingKey: String = "",
    @ProtoNumber(4) val contact: MangaRepositoryContact = MangaRepositoryContact(),
    @ProtoNumber(101) val extensionList: MangaExtensionList? = null,
    @ProtoNumber(102) val extensionListUrl: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class MangaRepositoryContact(
    @ProtoNumber(1) val website: String = "",
    @ProtoNumber(2) val discord: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class MangaExtensionList(
    @ProtoNumber(1) val extensions: List<MangaExtensionRecord> = emptyList(),
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class MangaExtensionRecord(
    @ProtoNumber(1) val name: String = "",
    @ProtoNumber(2) val packageName: String = "",
    @ProtoNumber(3) val resources: MangaExtensionResources = MangaExtensionResources(),
    @ProtoNumber(4) val extensionLib: String = "",
    @ProtoNumber(5) val versionCode: Long = 0L,
    @ProtoNumber(6) val versionName: String = "",
    @ProtoNumber(7) val contentWarning: MangaContentWarning = MangaContentWarning.UNSPECIFIED,
    @ProtoNumber(8) val sources: List<MangaExtensionSource> = emptyList(),
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class MangaExtensionResources(
    @ProtoNumber(1) val apkUrl: String = "",
    @ProtoNumber(2) val iconUrl: String = "",
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class MangaExtensionSource(
    @ProtoNumber(1) val id: Long = 0L,
    @ProtoNumber(2) val name: String = "",
    @ProtoNumber(3) val language: String = "",
    @ProtoNumber(4) val homeUrl: String = "",
    @ProtoNumber(5) val mirrorUrls: List<String> = emptyList(),
    @ProtoNumber(7) val message: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal enum class MangaContentWarning {
    @ProtoNumber(0)
    @JsonNames("CONTENT_WARNING_UNSPECIFIED")
    UNSPECIFIED,
    @ProtoNumber(1)
    @JsonNames("CONTENT_WARNING_SAFE")
    SAFE,
    @ProtoNumber(2)
    @JsonNames("CONTENT_WARNING_MIXED")
    MIXED,
    @ProtoNumber(3)
    @JsonNames("CONTENT_WARNING_NSFW")
    NSFW,
}
