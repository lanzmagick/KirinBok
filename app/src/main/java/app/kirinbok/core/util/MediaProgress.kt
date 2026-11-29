package app.kirinbok.core.util

/** Shared helpers for progress values and stable Anime/Manga library identities. */
object MediaProgress {
    fun normalize(value: Float): Float =
        if (value.isNaN() || value.isInfinite()) 0f else value.coerceIn(0f, 1f)

    fun stableId(kind: String, sourceId: String, remoteId: String): String =
        listOf(kind.trim(), sourceId.trim(), remoteId.trim()).joinToString(":")
}
