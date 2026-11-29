package app.kirinbok.engine.extensions.anime

/** Contract for a future Aniyomi-compatible source bridge. */
interface AnimeSourceContract {
    val id: String
    val name: String
    val language: String

    suspend fun search(query: String): List<AnimeSearchResult>
    suspend fun getDetails(animeId: String): AnimeDetails
    suspend fun getEpisodes(animeId: String): List<AnimeEpisode>
    suspend fun resolveEpisode(episodeId: String): List<AnimeStream>
}

data class AnimeSearchResult(val id: String, val title: String, val url: String, val coverUrl: String?)
data class AnimeDetails(
    val id: String,
    val title: String,
    val description: String?,
    val coverUrl: String?,
    val genres: List<String>,
)
data class AnimeEpisode(val id: String, val name: String, val number: Float?, val url: String)
data class AnimeStream(
    val url: String,
    val quality: String?,
    val server: String?,
    val headers: Map<String, String> = emptyMap(),
)
