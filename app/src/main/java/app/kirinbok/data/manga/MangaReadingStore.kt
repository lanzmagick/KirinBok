package app.kirinbok.data.manga

import android.content.Context
import app.kirinbok.core.util.MediaProgress
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MangaChapterReadingState(
    val sourceId: Long,
    val mangaId: String,
    val chapterId: String,
    val isRead: Boolean = false,
    val currentPage: Int = 0,
    val pageCount: Int = 0,
    val lastReadAt: Long = System.currentTimeMillis(),
)

object MangaReadingStore {
    private const val PREFS = "kirinbok_manga_reading"
    private const val KEY = "chapter_states"
    private val json = Json { ignoreUnknownKeys = true }

    fun states(context: Context): List<MangaChapterReadingState> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<MangaChapterReadingState>>(raw) }
            .getOrDefault(emptyList())
    }

    fun state(
        context: Context,
        sourceId: Long,
        mangaId: String,
        chapterId: String,
    ): MangaChapterReadingState? =
        states(context).firstOrNull { it.sourceId == sourceId && it.mangaId == mangaId && it.chapterId == chapterId }

    fun markRead(context: Context, sourceId: Long, mangaId: String, chapterId: String, read: Boolean) {
        val previous = state(context, sourceId, mangaId, chapterId)
        save(context, MangaChapterReadingState(
            sourceId = sourceId,
            mangaId = mangaId,
            chapterId = chapterId,
            isRead = read,
            currentPage = if (read) previous?.pageCount?.minus(1)?.coerceAtLeast(0) ?: 0 else 0,
            pageCount = previous?.pageCount ?: 0,
        ))
    }

    fun saveProgress(
        context: Context,
        sourceId: Long,
        mangaId: String,
        chapterId: String,
        currentPage: Int,
        pageCount: Int,
    ) {
        val count = pageCount.coerceAtLeast(0)
        val page = if (count == 0) 0 else currentPage.coerceIn(0, count - 1)
        val completed = count > 0 && page >= count - 1
        save(context, MangaChapterReadingState(
            sourceId = sourceId,
            mangaId = mangaId,
            chapterId = chapterId,
            isRead = completed,
            currentPage = page,
            pageCount = count,
            lastReadAt = System.currentTimeMillis(),
        ))
    }

    fun mangaProgress(context: Context, sourceId: Long, mangaId: String): Float {
        val items = states(context).filter { it.sourceId == sourceId && it.mangaId == mangaId && it.pageCount > 0 }
        if (items.isEmpty()) return 0f
        val totalPages = items.sumOf { it.pageCount }
        val readPages = items.sumOf { (it.currentPage + if (it.isRead) 1 else 0).coerceIn(0, it.pageCount) }
        return MediaProgress.normalize(readPages.toFloat() / totalPages.toFloat())
    }

    private fun save(context: Context, item: MangaChapterReadingState) {
        val all = states(context).filterNot {
            it.sourceId == item.sourceId && it.mangaId == item.mangaId && it.chapterId == item.chapterId
        } + item
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, json.encodeToString(all)).apply()
    }
}
