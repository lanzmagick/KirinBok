package app.kirinbok.engine.extensions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider

object ExtensionPackageInstaller {
    fun canRequestInstallPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + context.packageName),
        )

    fun installIntent(context: Context, verifiedPackage: VerifiedExtensionPackage): Intent {
        require(verifiedPackage.apkFile.isFile) { "Verified extension APK no longer exists." }
        check(canRequestInstallPermission(context)) {
            "Allow KirinBok to install unknown apps in Android settings, then try again."
        }

        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".extension-files",
            verifiedPackage.apkFile,
        )
        return Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
