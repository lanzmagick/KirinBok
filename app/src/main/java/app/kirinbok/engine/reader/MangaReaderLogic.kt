package app.kirinbok.engine.reader

import app.kirinbok.data.manga.MangaPageDirection
import app.kirinbok.data.manga.MangaReaderPreferences
import app.kirinbok.data.manga.MangaReadingMode

object MangaReaderLogic {
    fun clampPage(page: Int, pageCount: Int): Int =
        if (pageCount <= 0) 0 else page.coerceIn(0, pageCount - 1)

    fun pageProgress(page: Int, pageCount: Int): Float =
        if (pageCount <= 0) 0f else (clampPage(page, pageCount) + 1).toFloat() / pageCount.toFloat()

    fun spreadStartPage(pagerIndex: Int, preferences: MangaReaderPreferences): Int {
        val size = if (preferences.mode == MangaReadingMode.HORIZONTAL && preferences.doublePage) 2 else 1
        return (pagerIndex.coerceAtLeast(0) * size)
    }

    fun pageDirectionIsReversed(preferences: MangaReaderPreferences): Boolean =
        preferences.direction == MangaPageDirection.RIGHT_TO_LEFT
}
