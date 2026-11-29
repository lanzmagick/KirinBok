package app.kirinbok.engine.extensions

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File

data class VerifiedExtensionPackage(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val signerFingerprint: String,
    val apkFile: File,
)

/**
 * Checks a downloaded APK before it is handed to Android's installer.
 * This verifier never installs or executes the package itself.
 */
object ExtensionPackageVerifier {
    private const val MAX_APK_BYTES = 128L * 1024L * 1024L

    @Suppress("DEPRECATION")
    fun verify(
        context: Context,
        apkFile: File,
        extension: ExtensionCatalogEntry,
        publishedSigningKeyFingerprint: String?,
        trustedSigningKeyFingerprint: String?,
    ): VerifiedExtensionPackage {
        require(apkFile.isFile && apkFile.length() in 1..MAX_APK_BYTES) {
            "Extension APK is missing, empty, or larger than the 128 MiB safety limit."
        }

        val publishedKey = ExtensionSigningFingerprint.normalize(publishedSigningKeyFingerprint)
            ?: throw SecurityException("Repository does not publish a valid signing fingerprint.")
        val expectedTrustedKey = ExtensionSigningFingerprint.normalize(trustedSigningKeyFingerprint)
            ?: throw SecurityException("Trust this repository's signing key before installing extensions.")
        if (publishedKey != expectedTrustedKey) {
            throw SecurityException(
                "Repository signing key changed or is not trusted. Review the new fingerprint before installation.",
            )
        }

        val packageInfo = readPackageInfo(context.packageManager, apkFile)
            ?: throw SecurityException("Android could not read the extension APK package metadata.")

        if (packageInfo.packageName != extension.packageName) {
            throw SecurityException(
                "APK package ID mismatch. Expected " + extension.packageName +
                    " but received " + packageInfo.packageName + ".",
            )
        }

        val actualVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            packageInfo.versionCode.toLong()
        }
        val expectedVersionCode = extension.versionCode.toLongOrNull()
            ?: throw SecurityException("Repository has an invalid extension version code.")

        if (actualVersionCode != expectedVersionCode) {
            throw SecurityException(
                "APK version code mismatch. Expected " + expectedVersionCode +
                    " but received " + actualVersionCode + ".",
            )
        }

        val expectedVersionName = extension.versionName
        if (expectedVersionName.isNotBlank() &&
            !expectedVersionName.equals("Unknown", ignoreCase = true) &&
            packageInfo.versionName != expectedVersionName
        ) {
            throw SecurityException(
                "APK version name mismatch. Expected " + expectedVersionName +
                    " but received " + packageInfo.versionName + ".",
            )
        }

        val certificateBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo
                ?: throw SecurityException("APK signing information is unavailable.")
            signingInfo.apkContentsSigners.map { it.toByteArray() }
        } else {
            val signatures = packageInfo.signatures
                ?: throw SecurityException("APK signing information is unavailable.")
            signatures.map { it.toByteArray() }
        }

        val verifiedFingerprint = ExtensionSigningFingerprint.verify(
            expectedTrustedKey,
            certificateBytes,
        )

        return VerifiedExtensionPackage(
            packageName = packageInfo.packageName,
            versionName = packageInfo.versionName,
            versionCode = actualVersionCode,
            signerFingerprint = verifiedFingerprint,
            apkFile = apkFile.canonicalFile,
        )
    }

    @Suppress("DEPRECATION")
    private fun readPackageInfo(packageManager: PackageManager, apkFile: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }
    }
}
