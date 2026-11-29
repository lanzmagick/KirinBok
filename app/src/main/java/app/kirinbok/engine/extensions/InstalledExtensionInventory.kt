package app.kirinbok.engine.extensions
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.util.Locale

data class ExtensionUpdateCandidate(val repository: ExtensionRepositorySetting, val entry: ExtensionCatalogEntry)
data class InstalledExtensionInfo(
    val packageName: String, val name: String, val kind: ExtensionKind, val versionName: String, val versionCode: Long,
    val language: String, val compatibility: ExtensionCompatibilityResult, val isDisabledInKirinBok: Boolean,
    val isDisabledInAndroid: Boolean, val isTrusted: Boolean, val upstreamRepositoryName: String?,
    val upstreamRepositoryUrl: String?, val updateCandidate: ExtensionUpdateCandidate?,
)

/**
 * Enumerates separately installed AniYomi/Mihon packages. It inspects package metadata only:
 * it does not instantiate or execute third-party source classes.
 */
object InstalledExtensionInventory {
    @Suppress("DEPRECATION")
    fun scan(context: Context, repositories: List<ExtensionRepositorySetting>, catalogues: Map<String, List<ExtensionCatalogEntry>>): List<InstalledExtensionInfo> {
        val app = context.applicationContext
        val flags = PackageManager.GET_META_DATA or PackageManager.GET_CONFIGURATIONS or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.packageManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else app.packageManager.getInstalledPackages(flags)

        return packages.mapNotNull { info ->
            val features = info.reqFeatures.orEmpty().mapNotNull { it.name }.toSet()
            val hasAnime = ExtensionCompatibilityPolicy.ANIME_FEATURE in features
            val hasManga = ExtensionCompatibilityPolicy.MANGA_FEATURE in features
            if (!hasAnime && !hasManga) return@mapNotNull null
            val kind = if (hasAnime xor hasManga) {
                if (hasAnime) ExtensionKind.ANIME else ExtensionKind.MANGA
            } else null
            val appInfo = info.applicationInfo ?: return@mapNotNull null
            val bundle = appInfo.metaData
            val metadata = bundle?.keySet()?.associateWith { key -> bundle.get(key)?.toString().orEmpty() }.orEmpty()
            val versionName = info.versionName.orEmpty()
            val compatibility = if (kind == null) ExtensionCompatibilityResult(
                ExtensionCompatibilityState.INCOMPATIBLE, "Package declares both Anime and Manga extension feature flags.", emptyList(), null
            ) else ExtensionCompatibilityPolicy.evaluate(kind, features, metadata, versionName)

            val fingerprints = signerFingerprints(info)
            val matchingRepository = if (kind == null) null else repositories.firstOrNull { repo ->
                repo.kind == kind && catalogues[repo.id].orEmpty().any { it.packageName == info.packageName }
            }
            val trustedRepository = if (kind == null) null else repositories.firstOrNull { repo ->
                repo.enabled && repo.kind == kind &&
                    ExtensionSigningFingerprint.normalize(repo.trustedSigningKeyFingerprint)?.let { it in fingerprints } == true &&
                    catalogues[repo.id].orEmpty().any { it.packageName == info.packageName }
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            }
            val update = if (kind == null || trustedRepository == null) null else catalogues[trustedRepository.id].orEmpty()
                .asSequence().filter { it.kind == kind && it.packageName == info.packageName }
                .filter { (it.versionCode.toLongOrNull() ?: 0L) > versionCode }
                .maxByOrNull { it.versionCode.toLongOrNull() ?: 0L }
                ?.let { ExtensionUpdateCandidate(trustedRepository, it) }

            val enabledState = runCatching { app.packageManager.getApplicationEnabledSetting(info.packageName) }
                .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            val disabledAndroid = !appInfo.enabled ||
                enabledState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                enabledState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                enabledState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED

            InstalledExtensionInfo(
                packageName = info.packageName,
                name = app.packageManager.getApplicationLabel(appInfo).toString()
                    .removePrefix("Aniyomi: ").removePrefix("Tachiyomi: ").ifBlank { info.packageName },
                kind = kind ?: if (hasAnime) ExtensionKind.ANIME else ExtensionKind.MANGA,
                versionName = versionName.ifBlank { "Unknown" }, versionCode = versionCode,
                language = metadata["tachiyomi.extension.lang"] ?: metadata["tachiyomi.animeextension.lang"] ?: "unknown",
                compatibility = compatibility,
                isDisabledInKirinBok = ExtensionControlStore.isDisabled(app, info.packageName),
                isDisabledInAndroid = disabledAndroid,
                isTrusted = trustedRepository != null,
                upstreamRepositoryName = matchingRepository?.name,
                upstreamRepositoryUrl = matchingRepository?.indexUrl,
                updateCandidate = update,
            )
        }.sortedWith(compareBy<InstalledExtensionInfo> { it.kind.name }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    @Suppress("DEPRECATION")
    private fun signerFingerprints(info: PackageInfo): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.signingInfo?.apkContentsSigners?.toList().orEmpty()
            else info.signatures?.toList().orEmpty()
        return signatures.map { ExtensionSigningFingerprint.sha256(it.toByteArray()) }.distinct()
    }
}
