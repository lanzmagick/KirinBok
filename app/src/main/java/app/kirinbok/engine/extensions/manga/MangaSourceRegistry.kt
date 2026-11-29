package app.kirinbok.engine.extensions.manga

import app.kirinbok.engine.extensions.ExtensionKind
import app.kirinbok.engine.extensions.ExtensionRuntimeGate
import app.kirinbok.engine.extensions.InstalledExtensionInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow

data class RegisteredMangaSource(
    val extensionPackage: String,
    val source: MangaSourceContract,
)

/**
 * Registry populated only by a verified Mihon/Komikku runtime adapter.
 * UI code depends on the host contract, not on extension APK implementation classes.
 */
object MangaSourceRegistry {
    private val mutableSources = MutableStateFlow<List<RegisteredMangaSource>>(emptyList())
    val sources: StateFlow<List<RegisteredMangaSource>> = mutableSources.asStateFlow()

    @Synchronized
    fun register(
        extension: InstalledExtensionInfo,
        sources: List<MangaSourceContract>,
    ) {
        ExtensionRuntimeGate.requireLoadable(extension, ExtensionKind.MANGA)
        require(sources.isNotEmpty()) { "The Manga extension did not expose any sources." }
        require(sources.all { it.id != 0L && it.name.isNotBlank() }) {
            "The Manga extension returned an invalid source identity."
        }
        val withoutPackage = mutableSources.value.filterNot { it.extensionPackage == extension.packageName }
        val duplicates = (withoutPackage + sources.map { RegisteredMangaSource(extension.packageName, it) })
            .groupBy { it.source.id }
            .filterValues { it.size > 1 }
        require(duplicates.isEmpty()) { "Two installed Manga extensions expose the same source ID." }
        mutableSources.value = withoutPackage + sources.map {
            RegisteredMangaSource(extension.packageName, it)
        }
    }

    @Synchronized
    fun unregister(extensionPackage: String) {
        mutableSources.value = mutableSources.value.filterNot { it.extensionPackage == extensionPackage }
    }

    fun clear() {
        mutableSources.value = emptyList()
    }

    fun source(sourceId: Long): RegisteredMangaSource? =
        mutableSources.value.firstOrNull { it.source.id == sourceId }
}
