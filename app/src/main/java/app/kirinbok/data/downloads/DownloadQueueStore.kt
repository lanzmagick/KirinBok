package app.kirinbok.data.downloads
import android.content.Context
import app.kirinbok.engine.extensions.ExtensionKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class DownloadTaskState { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED }
@Serializable
data class DownloadTask(
    val id: String, val kind: ExtensionKind, val title: String, val destination: String,
    val state: DownloadTaskState = DownloadTaskState.QUEUED, val progressFraction: Float = 0f,
    val errorMessage: String? = null, val createdAt: Long = System.currentTimeMillis(),
    val sourceId: Long? = null,
    val mangaId: String? = null,
    val chapterId: String? = null,
    val chapterTitle: String? = null,
    val chapterNumber: Float? = null,
    val chapterUploadDate: Long? = null,
    val chapterScanlator: String? = null,
)
object DownloadQueueStore {
    private const val PREFS = "kirinbok_download_queue"
    private const val KEY = "tasks"
    private val json = Json { ignoreUnknownKeys = true }
    @Synchronized
    fun tasks(context: Context): List<DownloadTask> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<DownloadTask>>(raw) }.getOrDefault(emptyList()).sortedByDescending { it.createdAt }
    }
    @Synchronized
    fun upsert(context: Context, task: DownloadTask) {
        val progress = if (task.progressFraction.isFinite()) task.progressFraction.coerceIn(0f, 1f) else 0f
        save(context, tasks(context).filterNot { it.id == task.id } + task.copy(progressFraction = progress))
    }
    @Synchronized
    fun remove(context: Context, id: String) = save(context, tasks(context).filterNot { it.id == id })
    private fun save(context: Context, list: List<DownloadTask>) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.encodeToString(list)).apply()
    }
}
