package app.kirinbok.engine.reader
data class ReaderChapterRef(val mangaId: String, val chapterId: String, val title: String, val pageCountHint: Int? = null)
data class ReaderPageRef(val index: Int, val imageUrl: String, val headers: Map<String, String> = emptyMap())
interface ReaderEngine {
    suspend fun loadPages(chapter: ReaderChapterRef): List<ReaderPageRef>
    suspend fun preload(pageIndexes: List<Int>)
    suspend fun clearPageCache()
}
