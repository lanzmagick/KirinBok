package app.kirinbok.data.settings
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }
data class AppSettings(val themeMode: ThemeMode = ThemeMode.SYSTEM)
object AppSettingsStore {
    private const val PREFS = "kirinbok_settings"
    private const val THEME = "theme_mode"
    private val mutableSettings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()
    fun load(context: Context) {
        val value = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(THEME, ThemeMode.SYSTEM.name)
        mutableSettings.value = AppSettings(runCatching { ThemeMode.valueOf(value.orEmpty()) }.getOrDefault(ThemeMode.SYSTEM))
    }
    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(THEME, mode.name).apply()
        mutableSettings.value = mutableSettings.value.copy(themeMode = mode)
    }
}
