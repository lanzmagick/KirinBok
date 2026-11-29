package app.kirinbok.data.library
import android.content.Context
import app.kirinbok.core.util.MediaProgress
import app.kirinbok.engine.extensions.ExtensionKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class LibraryEntry(
    val id: String, val kind: ExtensionKind, val remoteId: String, val sourceId: String, val sourceName: String,
    val title: String, val coverUrl: String? = null, val description: String? = null, val isFavorite: Boolean = false,
    val progressFraction: Float = 0f, val progressLabel: String = "", val lastOpenedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

object LibraryStore {
    private const val PREFS = "kirinbok_library"
    private const val KEY = "entries"
    private val json = Json { ignoreUnknownKeys = true }
    private val mutableEntries = MutableStateFlow<List<LibraryEntry>>(emptyList())
    val entries: StateFlow<List<LibraryEntry>> = mutableEntries.asStateFlow()

    fun load(context: Context) {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        mutableEntries.value = raw?.let {
            runCatching { json.decodeFromString<List<LibraryEntry>>(it) }.getOrDefault(emptyList())
        }.orEmpty().sortedByDescending { it.lastOpenedAt }
    }

    fun upsert(context: Context, entry: LibraryEntry) {
        val fallbackId = MediaProgress.stableId(entry.kind.name, entry.sourceId, entry.remoteId)
        val clean = entry.copy(
            id = entry.id.ifBlank { fallbackId },
            title = entry.title.trim(),
            progressFraction = MediaProgress.normalize(entry.progressFraction),
            updatedAt = System.currentTimeMillis(),
        )
        require(clean.title.isNotBlank()) { "A library entry needs a title." }
        persist(context, mutableEntries.value.filterNot { it.id == clean.id } + clean)
    }

    fun setFavorite(context: Context, id: String, favorite: Boolean) {
        update(context, id) { it.copy(isFavorite = favorite, updatedAt = System.currentTimeMillis()) }
    }

    fun updateProgress(context: Context, id: String, fraction: Float, label: String) {
        update(context, id) {
            it.copy(
                progressFraction = MediaProgress.normalize(fraction),
                progressLabel = label.take(120),
                lastOpenedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
        }
    }

    fun remove(context: Context, id: String) {
        persist(context, mutableEntries.value.filterNot { it.id == id })
    }

    private fun update(context: Context, id: String, transform: (LibraryEntry) -> LibraryEntry) {
        val old = mutableEntries.value.firstOrNull { it.id == id } ?: return
        persist(context, mutableEntries.value.map { if (it.id == id) transform(old) else it })
    }

    private fun persist(context: Context, list: List<LibraryEntry>) {
        val ordered = list.sortedByDescending { it.lastOpenedAt }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(ordered)).apply()
        mutableEntries.value = ordered
    }
}
