package app.kirinbok.engine.extensions.anime

import app.kirinbok.engine.extensions.AnimeExtension
import app.kirinbok.engine.extensions.http.ExtensionHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

class AnimeRepositoryAdapter {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun fetch(indexUrl: String): List<AnimeExtension> {
        val bytes = ExtensionHttpClient.getBytes(indexUrl)
        val signingFingerprint = fetchSigningKeyFingerprint(indexUrl)
        return withContext(Dispatchers.Default) {
            parse(bytes, indexUrl).map { it.copy(signingKeyFingerprint = signingFingerprint) }
        }
    }

    private suspend fun fetchSigningKeyFingerprint(indexUrl: String): String? {
        val repoMetadata = runCatching {
            val metadataUrl = ExtensionHttpClient.resolveUrl(indexUrl, "repo.json")
            json.parseToJsonElement(ExtensionHttpClient.getBytes(metadataUrl).toString(Charsets.UTF_8))
        }.getOrNull() as? JsonObject

        val meta = repoMetadata?.get("meta") as? JsonObject
        val legacyFingerprint = meta?.string("signingKeyFingerprint")?.normalizedFingerprint()
        if (legacyFingerprint != null) return legacyFingerprint

        val modernIndex = runCatching {
            val modernIndexUrl = ExtensionHttpClient.resolveUrl(indexUrl, "index.json")
            json.parseToJsonElement(ExtensionHttpClient.getBytes(modernIndexUrl).toString(Charsets.UTF_8))
        }.getOrNull() as? JsonObject
        return modernIndex?.string("signingKey")?.normalizedFingerprint()
    }

    private fun String.normalizedFingerprint(): String? {
        val normalized = filterNot { it == ':' || it.isWhitespace() }.lowercase()
        return normalized.takeIf { it.length == 64 && it.all { char -> char in '0'..'9' || char in 'a'..'f' } }
    }

    internal fun parse(bytes: ByteArray, indexUrl: String): List<AnimeExtension> {
        ExtensionHttpClient.requireHttpsUrl(indexUrl)
        val root = json.parseToJsonElement(bytes.toString(Charsets.UTF_8))
        val entries = when (root) {
            is JsonArray -> root
            is JsonObject -> root["list"] as? JsonArray
                ?: root["extensions"] as? JsonArray
                ?: ((root["extensionList"] as? JsonObject)?.get("extensions") as? JsonArray)
                ?: throw IllegalArgumentException("Anime catalogue does not contain an extension list.")
            else -> throw IllegalArgumentException("Anime catalogue root must be a JSON array or object.")
        }

        val parsed = entries.mapIndexedNotNull { index, element ->
            val item = element as? JsonObject
                ?: throw IllegalArgumentException("Anime catalogue item " + index + " is not an object.")
            val name = item.string("name")
            val packageName = item.string("pkg", "pkgName", "packageName")
            val apk = item.string("apk", "apkUrl", "downloadUrl")

            if (name.isNullOrBlank() || packageName.isNullOrBlank() || apk.isNullOrBlank()) {
                null
            } else {
                val versionName = item.string("version", "versionName") ?: "Unknown"
                val versionCode = item.long("code", "versionCode") ?: 0L
                val language = item.string("lang", "language") ?: "all"
                val icon = item.string("icon", "iconUrl").orEmpty()
                val apkPath = if (apk.startsWith("http", ignoreCase = true) || apk.contains('/')) {
                    apk
                } else {
                    "apk/" + apk
                }
                val iconPath = when {
                    icon.isBlank() -> "icon/" + packageName + ".png"
                    icon.startsWith("http", ignoreCase = true) || icon.contains('/') -> icon
                    else -> "icon/" + icon
                }
                val nsfw = item.int("nsfw", "isNsfw")?.let { it != 0 }
                    ?: item.boolean("nsfw", "isNsfw")
                    ?: false
                val sourceCount = (item["sources"] as? JsonArray)?.size ?: 0
                AnimeExtension(
                    name = name,
                    packageName = packageName,
                    versionName = versionName,
                    versionCode = versionCode,
                    language = language,
                    apkUrl = ExtensionHttpClient.resolveUrl(indexUrl, apkPath),
                    iconUrl = ExtensionHttpClient.resolveUrl(indexUrl, iconPath),
                    isNsfw = nsfw,
                    sourceCount = sourceCount,
                )
            }
        }

        if (entries.isNotEmpty() && parsed.isEmpty()) {
            throw IllegalArgumentException("Anime catalogue has no valid package and APK metadata.")
        }
        return parsed.groupBy { it.packageName }
            .values.map { group -> group.maxBy { it.versionCode } }
            .sortedBy { it.name.lowercase() }
    }

    private fun JsonObject.string(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull
    }
    private fun JsonObject.long(vararg keys: String): Long? = string(*keys)?.toLongOrNull()
    private fun JsonObject.int(vararg keys: String): Int? = string(*keys)?.toIntOrNull()
    private fun JsonObject.boolean(vararg keys: String): Boolean? = string(*keys)?.toBooleanStrictOrNull()
}
