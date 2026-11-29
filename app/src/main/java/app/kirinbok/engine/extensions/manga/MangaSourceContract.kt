package app.kirinbok.engine.extensions.manga

/**
 * Stable host-side Manga API. The runtime adapter translates Mihon/Komikku source
 * objects into these models; Anime sources never implement this contract.
 */
interface MangaSourceContract {
    val id: Long
    val name: String
    val language: String

    suspend fun getBrowseFilters(): List<MangaSourceFilterGroup> = emptyList()
    suspend fun search(query: String): List<MangaSearchResult>
    suspend fun search(query: String, selectedFilters: Map<String, List<String>>): List<MangaSearchResult> =
        search(query)
    suspend fun getPopular(page: Int): List<MangaSearchResult> = search("")
    suspend fun getPopular(page: Int, selectedFilters: Map<String, List<String>>): List<MangaSearchResult> =
        getPopular(page)
    suspend fun getLatest(page: Int): List<MangaSearchResult> = search("")
    suspend fun getLatest(page: Int, selectedFilters: Map<String, List<String>>): List<MangaSearchResult> =
        getLatest(page)
    suspend fun getDetails(mangaId: String): MangaDetails
    suspend fun getChapters(mangaId: String): List<MangaChapter>
    suspend fun getPages(chapterUrl: String): List<MangaPage>
}

enum class MangaSourceFilterKind { CATEGORY, STATUS, OTHER }

data class MangaSourceFilterOption(
    val id: String,
    val label: String,
)

data class MangaSourceFilterGroup(
    val id: String,
    val title: String,
    val kind: MangaSourceFilterKind,
    val options: List<MangaSourceFilterOption>,
    val multiple: Boolean = false,
)

data class MangaSearchResult(
    val id: String,
    val title: String,
    val url: String,
    val coverUrl: String?,
)

data class MangaDetails(
    val id: String,
    val title: String,
    val description: String?,
    val coverUrl: String?,
    val genres: List<String>,
    val author: String? = null,
    val artist: String? = null,
    val status: String? = null,
    val sourceUrl: String? = null,
)

data class MangaChapter(
    val id: String,
    val name: String,
    val number: Float?,
    val uploadDate: Long?,
    val scanlator: String? = null,
)

data class MangaPage(
    val index: Int,
    val imageUrl: String,
    val headers: Map<String, String> = emptyMap(),
)
