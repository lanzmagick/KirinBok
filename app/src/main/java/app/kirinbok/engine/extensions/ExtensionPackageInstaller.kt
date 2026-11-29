package app.kirinbok.engine.extensions

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import java.io.FileInputStream

object ExtensionPackageInstaller {
    fun canRequestInstallPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + context.packageName),
        )

    @SuppressLint("RequestInstallPackagesPolicy")
    fun install(
        context: Context,
        repositoryId: String,
        verifiedPackage: VerifiedExtensionPackage,
    ): Int {
        val appContext = context.applicationContext
        check(canRequestInstallPermission(appContext)) {
            "Allow KirinBok to install unknown apps in Android settings, then try again."
        }
        val apkFile = verifiedPackage.apkFile
        require(apkFile.isFile && apkFile.length() > 0L) {
            "Verified extension APK no longer exists."
        }

        val installer = appContext.packageManager.packageInstaller
        val parameters = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(verifiedPackage.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        val sessionId = installer.createSession(parameters)

        ExtensionInstallStatusStore.record(
            appContext,
            repositoryId,
            verifiedPackage.packageName,
            verifiedPackage.versionCode.toString(),
            ExtensionInstallState.PENDING_USER_ACTION,
            "Preparing Android Package Installer.",
        )

        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0L, apkFile.length()).use { output ->
                    FileInputStream(apkFile).use { input -> input.copyTo(output) }
                    session.fsync(output)
                }

                val resultIntent = Intent(appContext, ExtensionInstallResultReceiver::class.java)
                    .setAction(ExtensionInstallResultReceiver.ACTION_INSTALL_RESULT)
                    .setPackage(appContext.packageName)
                    .putExtra(ExtensionInstallResultReceiver.EXTRA_REPOSITORY_ID, repositoryId)
                    .putExtra(ExtensionInstallResultReceiver.EXTRA_PACKAGE_NAME, verifiedPackage.packageName)
                    .putExtra(
                        ExtensionInstallResultReceiver.EXTRA_VERSION_CODE,
                        verifiedPackage.versionCode.toString(),
                    )
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
                )
                val statusReceiver = PendingIntent.getBroadcast(
                    appContext,
                    sessionId,
                    resultIntent,
                    flags,
                )
                session.commit(statusReceiver.intentSender)
            }
            return sessionId
        } catch (error: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            ExtensionInstallStatusStore.record(
                appContext,
                repositoryId,
                verifiedPackage.packageName,
                verifiedPackage.versionCode.toString(),
                ExtensionInstallState.FAILED,
                error.message ?: "Unable to start Android Package Installer.",
            )
            throw error
        }
    }
}
