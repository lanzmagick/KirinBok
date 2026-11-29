package app.kirinbok.engine.extensions
import android.content.Context
import android.content.Intent
import android.net.Uri
/** Per-host source disable state; it does not disable the Android package for other apps. */
object ExtensionControlStore {
    private const val PREFS = "kirinbok_extension_controls"
    private const val DISABLED = "disabled_packages"
    fun isDisabled(context: Context, packageName: String): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(DISABLED, emptySet()).orEmpty().contains(packageName)
    fun setDisabled(context: Context, packageName: String, disabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val packages = prefs.getStringSet(DISABLED, emptySet()).orEmpty().toMutableSet()
        if (disabled) packages.add(packageName) else packages.remove(packageName)
        prefs.edit().putStringSet(DISABLED, packages).apply()
    }
    fun uninstallIntent(packageName: String) = Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageName))
}
