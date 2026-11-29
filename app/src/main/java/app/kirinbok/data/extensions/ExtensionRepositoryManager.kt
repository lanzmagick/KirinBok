package app.kirinbok.data.extensions

import android.content.Context
import app.kirinbok.engine.extensions.ExtensionCatalogEntry
import app.kirinbok.engine.extensions.ExtensionKind
import app.kirinbok.engine.extensions.ExtensionRepositorySetting
import app.kirinbok.engine.extensions.ExtensionApkDownloader
import app.kirinbok.engine.extensions.ExtensionPackageVerifier
import app.kirinbok.engine.extensions.VerifiedExtensionPackage
import app.kirinbok.engine.extensions.ExtensionSigningFingerprint
import app.kirinbok.engine.extensions.anime.AnimeRepositoryAdapter
import app.kirinbok.engine.extensions.http.ExtensionHttpClient
import app.kirinbok.engine.extensions.manga.MangaRepositoryAdapter
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ExtensionRepositoryManager(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        "kirinbok_extension_repositories",
        Context.MODE_PRIVATE,
    )
    private val cacheDirectory = File(appContext.filesDir, "extension-catalogues")
    private val json = Json { ignoreUnknownKeys = true }
    private val animeAdapter = AnimeRepositoryAdapter()
    private val mangaAdapter = MangaRepositoryAdapter()

    fun repositories(): List<ExtensionRepositorySetting> {
        val saved = preferences.getString(KEY_REPOSITORIES, null)
            ?: return DefaultExtensionRepositories.all
        return runCatching {
            json.decodeFromString<List<ExtensionRepositorySetting>>(saved)
        }.getOrElse { DefaultExtensionRepositories.all }
    }

    fun cachedCatalog(repositoryId: String): List<ExtensionCatalogEntry> {
        val file = cacheFile(repositoryId)
        if (!file.isFile) return emptyList()
        return runCatching {
            json.decodeFromString<List<ExtensionCatalogEntry>>(file.readText())
        }.getOrDefault(emptyList())
    }

    fun saveRepository(
        existingId: String?,
        kind: ExtensionKind,
        name: String,
        indexUrl: String,
    ) {
        val cleanName = name.trim()
        val cleanUrl = indexUrl.trim()
        require(cleanName.isNotBlank()) { "Enter a repository name." }
        ExtensionHttpClient.requireHttpsUrl(cleanUrl)

        val current = repositories()
        val duplicate = current.firstOrNull {
            it.id != existingId &&
                it.kind == kind &&
                normalizeUrl(it.indexUrl) == normalizeUrl(cleanUrl)
        }
        require(duplicate == null) {
            "This repository is already added in the same content section."
        }

        val updated = if (existingId == null) {
            current + ExtensionRepositorySetting(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                kind = kind,
                indexUrl = cleanUrl,
                description = "Custom " + kind.name.lowercase() + " repository.",
            )
        } else {
            current.map { repository ->
                if (repository.id != existingId) {
                    repository
                } else {
                    val sourceChanged = repository.kind != kind ||
                        normalizeUrl(repository.indexUrl) != normalizeUrl(cleanUrl)
                    if (sourceChanged) cacheFile(repository.id).delete()

                    repository.copy(
                        name = cleanName,
                        kind = kind,
                        indexUrl = cleanUrl,
                        description = if (repository.description.startsWith("Custom ")) {
                            "Custom " + kind.name.lowercase() + " repository."
                        } else {
                            repository.description
                        },
                        lastRefreshedAt = if (sourceChanged) null else repository.lastRefreshedAt,
                        lastError = null,
                        cachedCount = if (sourceChanged) 0 else repository.cachedCount,
                        signingKeyFingerprint = if (sourceChanged) null else repository.signingKeyFingerprint,
                        trustedSigningKeyFingerprint = if (sourceChanged) null else repository.trustedSigningKeyFingerprint,
                    )
                }
            }
        }
        save(updated)
    }

    fun trustSigningKey(repositoryId: String) {
        val repository = repositories().firstOrNull { it.id == repositoryId }
            ?: throw IllegalArgumentException("Repository no longer exists.")
        val published = ExtensionSigningFingerprint.normalize(repository.signingKeyFingerprint)
            ?: throw IllegalArgumentException("This repository does not publish a valid signing fingerprint.")
        save(repositories().map { item ->
            if (item.id == repositoryId) {
                item.copy(trustedSigningKeyFingerprint = published)
            } else {
                item
            }
        })
    }

    fun revokeSigningKeyTrust(repositoryId: String) {
        save(repositories().map { item ->
            if (item.id == repositoryId) item.copy(trustedSigningKeyFingerprint = null) else item
        })
    }

    suspend fun downloadAndVerify(
        repositoryId: String,
        extension: ExtensionCatalogEntry,
    ): VerifiedExtensionPackage {
        val repository = trustedRepository(repositoryId, extension)
        val apkFile = ExtensionApkDownloader.download(
            filesDirectory = appContext.filesDir,
            apkUrl = extension.apkUrl,
            packageName = extension.packageName,
            versionCode = extension.versionCode,
        )
        return try {
            ExtensionPackageVerifier.verify(
                context = appContext,
                apkFile = apkFile,
                extension = extension,
                publishedSigningKeyFingerprint = repository.signingKeyFingerprint,
                trustedSigningKeyFingerprint = repository.trustedSigningKeyFingerprint,
            )
        } catch (error: Throwable) {
            ExtensionApkDownloader.delete(apkFile)
            throw error
        }
    }

    fun verifyDownloadedPackage(
        repositoryId: String,
        extension: ExtensionCatalogEntry,
        apkFile: File,
    ): VerifiedExtensionPackage {
        val repository = trustedRepository(repositoryId, extension)
        return ExtensionPackageVerifier.verify(
            context = appContext,
            apkFile = apkFile,
            extension = extension,
            publishedSigningKeyFingerprint = repository.signingKeyFingerprint,
            trustedSigningKeyFingerprint = repository.trustedSigningKeyFingerprint,
        )
    }

    private fun trustedRepository(
        repositoryId: String,
        extension: ExtensionCatalogEntry,
    ): ExtensionRepositorySetting {
        val repository = repositories().firstOrNull { it.id == repositoryId }
            ?: throw IllegalArgumentException("Repository no longer exists.")
        require(repository.enabled) { "Enable this repository before installing an extension." }
        require(repository.kind == extension.kind) {
            "Extension content type does not match the selected repository."
        }
        require(cachedCatalog(repositoryId).any { it == extension }) {
            "Extension entry is no longer in the current repository catalogue. Refresh it before installing."
        }

        val published = ExtensionSigningFingerprint.normalize(repository.signingKeyFingerprint)
            ?: throw SecurityException("Repository does not publish a valid signing fingerprint.")
        val trusted = ExtensionSigningFingerprint.normalize(repository.trustedSigningKeyFingerprint)
            ?: throw SecurityException("Review and trust this repository's signing key before downloading extensions.")
        if (published != trusted) {
            throw SecurityException("Repository signing key changed. Review the new fingerprint before downloading.")
        }
        return repository
    }

    fun setEnabled(repositoryId: String, enabled: Boolean) {
        save(repositories().map { repository ->
            if (repository.id == repositoryId) repository.copy(enabled = enabled) else repository
        })
    }

    fun removeRepository(repositoryId: String) {
        save(repositories().filterNot { it.id == repositoryId })
        cacheFile(repositoryId).delete()
    }

    suspend fun refresh(repositoryId: String): ExtensionRepositorySetting {
        val repository = repositories().firstOrNull { it.id == repositoryId }
            ?: throw IllegalArgumentException("Repository no longer exists.")
        require(repository.enabled) { "Enable this repository before refreshing it." }

        return try {
            var signingKeyFingerprint: String? = null
            val entries = when (repository.kind) {
                ExtensionKind.ANIME -> animeAdapter.fetch(repository.indexUrl).map { extension ->
                    signingKeyFingerprint = signingKeyFingerprint ?: extension.signingKeyFingerprint
                    ExtensionCatalogEntry(
                        kind = ExtensionKind.ANIME,
                        name = extension.name,
                        packageName = extension.packageName,
                        versionName = extension.versionName,
                        versionCode = extension.versionCode.toString(),
                        language = extension.language,
                        apkUrl = extension.apkUrl,
                        iconUrl = extension.iconUrl,
                        contentWarning = if (extension.isNsfw) "NSFW" else "SAFE",
                        sourceCount = extension.sourceCount,
                    )
                }
                ExtensionKind.MANGA -> mangaAdapter.fetch(repository.indexUrl).map { extension ->
                    signingKeyFingerprint = signingKeyFingerprint ?: extension.signingKeyFingerprint
                    ExtensionCatalogEntry(
                        kind = ExtensionKind.MANGA,
                        name = extension.name,
                        packageName = extension.packageName,
                        versionName = extension.versionName,
                        versionCode = extension.versionCode.toString(),
                        language = extension.language,
                        apkUrl = extension.apkUrl,
                        iconUrl = extension.iconUrl,
                        contentWarning = extension.contentWarning,
                        sourceCount = extension.sources.size,
                    )
                }
            }

            if (entries.isEmpty()) {
                throw IllegalArgumentException("Repository returned no usable extensions.")
            }

            writeCache(repository.id, entries)
            val updated = repository.copy(
                lastRefreshedAt = System.currentTimeMillis(),
                lastError = null,
                cachedCount = entries.size,
                signingKeyFingerprint = signingKeyFingerprint,
            )
            save(repositories().map { if (it.id == repositoryId) updated else it })
            updated
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val message = error.message?.take(240)?.ifBlank { null }
                ?: "Unable to refresh this repository."
            val updated = repository.copy(lastError = message)
            save(repositories().map { if (it.id == repositoryId) updated else it })
            updated
        }
    }

    private fun writeCache(repositoryId: String, entries: List<ExtensionCatalogEntry>) {
        if (!cacheDirectory.exists() && !cacheDirectory.mkdirs()) {
            throw IllegalStateException("Unable to create the extension catalogue cache.")
        }
        val file = cacheFile(repositoryId)
        val temporary = File(cacheDirectory, file.name + ".tmp")
        temporary.writeText(json.encodeToString(entries))
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }

    private fun cacheFile(repositoryId: String): File =
        File(cacheDirectory, repositoryId.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")

    private fun save(items: List<ExtensionRepositorySetting>) {
        preferences.edit()
            .putString(KEY_REPOSITORIES, json.encodeToString(items))
            .apply()
    }

    private fun normalizeUrl(url: String): String = url.trim().trimEnd('/')

    private companion object {
        const val KEY_REPOSITORIES = "repositories"
    }
}
