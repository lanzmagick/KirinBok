package app.kirinbok.data.manga

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class MangaReadingMode { VERTICAL, HORIZONTAL }
enum class MangaPageDirection { LEFT_TO_RIGHT, RIGHT_TO_LEFT }
enum class MangaPageScale { FIT_WIDTH, FIT_HEIGHT, FIT_SCREEN }

data class MangaReaderPreferences(
    val mode: MangaReadingMode = MangaReadingMode.VERTICAL,
    val direction: MangaPageDirection = MangaPageDirection.LEFT_TO_RIGHT,
    val scale: MangaPageScale = MangaPageScale.FIT_WIDTH,
    val doublePage: Boolean = false,
)

object MangaReaderPreferencesStore {
    private const val PREFS = "kirinbok_manga_reader"
    private const val MODE = "mode"
    private const val DIRECTION = "direction"
    private const val SCALE = "scale"
    private const val DOUBLE_PAGE = "double_page"
    private val mutablePreferences = MutableStateFlow(MangaReaderPreferences())
    val preferences: StateFlow<MangaReaderPreferences> = mutablePreferences.asStateFlow()

    fun load(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        mutablePreferences.value = MangaReaderPreferences(
            mode = enumValue(prefs.getString(MODE, null), MangaReadingMode.VERTICAL),
            direction = enumValue(prefs.getString(DIRECTION, null), MangaPageDirection.LEFT_TO_RIGHT),
            scale = enumValue(prefs.getString(SCALE, null), MangaPageScale.FIT_WIDTH),
            doublePage = prefs.getBoolean(DOUBLE_PAGE, false),
        )
    }

    fun update(context: Context, transform: (MangaReaderPreferences) -> MangaReaderPreferences) {
        val next = transform(mutablePreferences.value)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(MODE, next.mode.name)
            .putString(DIRECTION, next.direction.name)
            .putString(SCALE, next.scale.name)
            .putBoolean(DOUBLE_PAGE, next.doublePage)
            .apply()
        mutablePreferences.value = next
    }

    private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
        runCatching { enumValueOf<T>(value.orEmpty()) }.getOrDefault(fallback)
}
