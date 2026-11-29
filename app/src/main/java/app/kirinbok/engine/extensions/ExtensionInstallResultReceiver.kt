package app.kirinbok.engine.extensions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

class ExtensionInstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != ACTION_INSTALL_RESULT) return

        val repositoryId = intent.getStringExtra(EXTRA_REPOSITORY_ID) ?: return
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return
        val versionCode = intent.getStringExtra(EXTRA_VERSION_CODE) ?: return
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE,
        )
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                ExtensionInstallStatusStore.record(
                    context,
                    repositoryId,
                    packageName,
                    versionCode,
                    ExtensionInstallState.PENDING_USER_ACTION,
                    message ?: "Waiting for confirmation in Android Package Installer.",
                )
                val confirmationIntent = getConfirmationIntent(intent)
                if (confirmationIntent == null) {
                    ExtensionInstallStatusStore.record(
                        context,
                        repositoryId,
                        packageName,
                        versionCode,
                        ExtensionInstallState.FAILED,
                        "Android did not provide the installation confirmation screen.",
                    )
                    return
                }
                confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirmationIntent) }
                    .onFailure { error ->
                        ExtensionInstallStatusStore.record(
                            context,
                            repositoryId,
                            packageName,
                            versionCode,
                            ExtensionInstallState.FAILED,
                            error.message ?: "Unable to open Android installation confirmation.",
                        )
                    }
            }

            PackageInstaller.STATUS_SUCCESS -> ExtensionInstallStatusStore.record(
                context,
                repositoryId,
                packageName,
                versionCode,
                ExtensionInstallState.INSTALLED,
                "Android confirmed the extension installation.",
            )

            PackageInstaller.STATUS_FAILURE_ABORTED -> ExtensionInstallStatusStore.record(
                context,
                repositoryId,
                packageName,
                versionCode,
                ExtensionInstallState.CANCELLED,
                message ?: "Installation was cancelled.",
            )

            else -> ExtensionInstallStatusStore.record(
                context,
                repositoryId,
                packageName,
                versionCode,
                ExtensionInstallState.FAILED,
                message ?: "Android Package Installer reported status " + status + ".",
            )
        }
    }

    private fun getConfirmationIntent(result: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            result.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "app.kirinbok.action.EXTENSION_INSTALL_RESULT"
        const val EXTRA_REPOSITORY_ID = "repository_id"
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_VERSION_CODE = "version_code"
    }
}
