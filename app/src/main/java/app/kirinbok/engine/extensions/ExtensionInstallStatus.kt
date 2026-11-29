package app.kirinbok.engine.extensions

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ExtensionInstallState {
    PENDING_USER_ACTION,
    INSTALLED,
    CANCELLED,
    FAILED,
}

data class ExtensionInstallStatus(
    val state: ExtensionInstallState,
    val message: String?,
    val updatedAt: Long,
)

/**
 * Persists PackageInstaller outcomes and exposes them to the Extensions UI.
 * The system installer remains responsible for the user's final approval.
 */
object ExtensionInstallStatusStore {
    private const val PREFERENCES_NAME = "kirinbok_extension_install_status"
    private val mutableStatuses = MutableStateFlow<Map<String, ExtensionInstallStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, ExtensionInstallStatus>> = mutableStatuses.asStateFlow()

    fun key(repositoryId: String, packageName: String, versionCode: String): String =
        repositoryId + "|" + packageName + "|" + versionCode

    fun record(
        context: Context,
        repositoryId: String,
        packageName: String,
        versionCode: String,
        state: ExtensionInstallState,
        message: String? = null,
    ) {
        val key = key(repositoryId, packageName, versionCode)
        val status = ExtensionInstallStatus(
            state = state,
            message = message?.take(240),
            updatedAt = System.currentTimeMillis(),
        )
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key + ".state", state.name)
            .putString(key + ".message", status.message)
            .putLong(key + ".updatedAt", status.updatedAt)
            .apply()
        mutableStatuses.value = mutableStatuses.value + (key to status)
    }

    fun load(context: Context) {
        val preferences = context.applicationContext.getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE,
        )
        val loaded = mutableMapOf<String, ExtensionInstallStatus>()
        preferences.all.keys.filter { it.endsWith(".state") }.forEach { stateKey ->
            val key = stateKey.removeSuffix(".state")
            val state = runCatching {
                ExtensionInstallState.valueOf(preferences.getString(stateKey, null).orEmpty())
            }.getOrNull() ?: return@forEach
            loaded[key] = ExtensionInstallStatus(
                state = state,
                message = preferences.getString(key + ".message", null),
                updatedAt = preferences.getLong(key + ".updatedAt", 0L),
            )
        }
        mutableStatuses.value = loaded
    }
}
