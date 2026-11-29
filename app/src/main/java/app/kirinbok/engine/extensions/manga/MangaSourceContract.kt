package app.kirinbok.engine.extensions.manga

/** Contract for a future Mihon/Komikku-compatible source bridge. */
interface MangaSourceContract {
    val id: Long
    val name: String
    val language: String

    suspend fun search(query: String): List<MangaSearchResult>
    suspend fun getDetails(mangaId: String): MangaDetails
    suspend fun getChapters(mangaId: String): List<MangaChapter>
    suspend fun getPages(chapterUrl: String): List<MangaPage>
}

data class MangaSearchResult(val id: String, val title: String, val url: String, val coverUrl: String?)
data class MangaDetails(
    val id: String,
    val title: String,
    val description: String?,
    val coverUrl: String?,
    val genres: List<String>,
)
data class MangaChapter(val id: String, val name: String, val number: Float?, val uploadDate: Long?)
data class MangaPage(val index: Int, val imageUrl: String, val headers: Map<String, String> = emptyMap())
