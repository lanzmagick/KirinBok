package app.kirinbok.engine.extensions

import kotlinx.serialization.Serializable

@Serializable
enum class ExtensionKind { ANIME, MANGA }

@Serializable
data class ExtensionRepositorySetting(
    val id: String,
    val name: String,
    val kind: ExtensionKind,
    val indexUrl: String,
    val description: String = "",
    val enabled: Boolean = true,
    val lastRefreshedAt: Long? = null,
    val lastError: String? = null,
    val cachedCount: Int = 0,
    val signingKeyFingerprint: String? = null,
    val trustedSigningKeyFingerprint: String? = null,
)

/** Shared display/cache model. Anime and Manga domain adapters remain separate. */
@Serializable
data class ExtensionCatalogEntry(
    val kind: ExtensionKind,
    val name: String,
    val packageName: String,
    val versionName: String,
    val versionCode: String,
    val language: String,
    val apkUrl: String,
    val iconUrl: String = "",
    val contentWarning: String = "",
    val sourceCount: Int = 0,
)

data class AnimeExtension(
    val name: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val language: String,
    val apkUrl: String,
    val iconUrl: String,
    val isNsfw: Boolean,
    val sourceCount: Int,
    val signingKeyFingerprint: String? = null,
)

data class MangaExtension(
    val name: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val extensionLib: String,
    val language: String,
    val apkUrl: String,
    val iconUrl: String,
    val contentWarning: String,
    val sources: List<MangaSourceInfo>,
    val signingKeyFingerprint: String? = null,
)

data class MangaSourceInfo(
    val id: Long,
    val name: String,
    val language: String,
    val homeUrl: String,
)
