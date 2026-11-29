package app.kirinbok.engine.extensions
enum class ExtensionCompatibilityState { COMPATIBLE, INCOMPATIBLE }
data class ExtensionCompatibilityResult(val state: ExtensionCompatibilityState, val reason: String?, val sourceClassNames: List<String>, val libraryVersion: String?) {
    val isCompatible: Boolean get() = state == ExtensionCompatibilityState.COMPATIBLE
}
/** Metadata-only compatibility gate. It deliberately does not execute extension code. */
object ExtensionCompatibilityPolicy {
    const val ANIME_FEATURE = "tachiyomi.animeextension"
    const val MANGA_FEATURE = "tachiyomi.extension"
    const val ANIME_SOURCE_CLASS = "tachiyomi.animeextension.class"
    const val MANGA_SOURCE_CLASS = "tachiyomi.extension.class"
    const val MANGA_LIBRARY_VERSION = "tachiyomix.extensionLib"
    private val MANGA_SUPPORTED_LIBRARIES = setOf("1.4", "1.6")
    fun evaluate(kind: ExtensionKind, requestedFeatures: Set<String>, metadata: Map<String, String>, versionName: String?): ExtensionCompatibilityResult {
        val expectedFeature = if (kind == ExtensionKind.ANIME) ANIME_FEATURE else MANGA_FEATURE
        if (expectedFeature !in requestedFeatures) return incompatible("Package does not declare the " + expectedFeature + " feature.")
        val sourceKey = if (kind == ExtensionKind.ANIME) ANIME_SOURCE_CLASS else MANGA_SOURCE_CLASS
        val classNames = metadata[sourceKey].orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
        if (classNames.isEmpty()) return incompatible("Required source-class metadata is missing: " + sourceKey + ".")
        val libraryVersion = when (kind) {
            ExtensionKind.ANIME -> versionName?.let { it.substringBeforeLast('.', it).toDoubleOrNull()?.let { value ->
                if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
            } }
            ExtensionKind.MANGA -> metadata[MANGA_LIBRARY_VERSION]?.trim()?.takeIf { it.isNotEmpty() }
        }
        val supported = when (kind) {
            ExtensionKind.ANIME -> libraryVersion?.toDoubleOrNull()?.let { it in 12.0..16.0 } == true
            ExtensionKind.MANGA -> libraryVersion in MANGA_SUPPORTED_LIBRARIES
        }
        if (!supported) {
            val supportedText = if (kind == ExtensionKind.ANIME) "12–16" else "1.4 or 1.6"
            return ExtensionCompatibilityResult(ExtensionCompatibilityState.INCOMPATIBLE,
                "Unsupported " + kind.name.lowercase() + " extension library version " + (libraryVersion ?: "unknown") + "; supported versions are " + supportedText + ".",
                classNames, libraryVersion)
        }
        return ExtensionCompatibilityResult(ExtensionCompatibilityState.COMPATIBLE, null, classNames, libraryVersion)
    }
    private fun incompatible(reason: String) = ExtensionCompatibilityResult(ExtensionCompatibilityState.INCOMPATIBLE, reason, emptyList(), null)
}
