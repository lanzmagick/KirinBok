package app.kirinbok.engine.player
import app.kirinbok.engine.extensions.anime.AnimeStream
data class PlayerSessionInfo(val durationMs: Long?, val title: String, val subtitle: String? = null)
interface PlayerEngine {
    suspend fun prepare(stream: AnimeStream, title: String): PlayerSessionInfo
    suspend fun play()
    suspend fun pause()
    suspend fun seekTo(positionMs: Long)
    suspend fun setPlaybackSpeed(speed: Float)
    suspend fun release()
}
