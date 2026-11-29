package app.kirinbok.engine.reader

import app.kirinbok.data.manga.MangaPageDirection
import app.kirinbok.data.manga.MangaReaderPreferences
import app.kirinbok.data.manga.MangaReadingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaReaderLogicTest {
    @Test fun clampsPagesToValidRange() {
        assertEquals(0, MangaReaderLogic.clampPage(-4, 8))
        assertEquals(7, MangaReaderLogic.clampPage(20, 8))
        assertEquals(0, MangaReaderLogic.clampPage(2, 0))
    }

    @Test fun progressNeverExceedsOneHundredPercent() {
        assertEquals(0.25f, MangaReaderLogic.pageProgress(1, 8), 0.001f)
        assertEquals(1f, MangaReaderLogic.pageProgress(8, 8), 0.001f)
        assertEquals(0f, MangaReaderLogic.pageProgress(0, 0), 0.001f)
    }

    @Test fun doublePageOnlyChangesHorizontalSpreadSize() {
        val prefs = MangaReaderPreferences(mode = MangaReadingMode.HORIZONTAL, doublePage = true)
        assertEquals(4, MangaReaderLogic.spreadStartPage(2, prefs))
        val vertical = prefs.copy(mode = MangaReadingMode.VERTICAL)
        assertEquals(2, MangaReaderLogic.spreadStartPage(2, vertical))
    }

    @Test fun rightToLeftDirectionIsReversed() {
        assertTrue(MangaReaderLogic.pageDirectionIsReversed(
            MangaReaderPreferences(direction = MangaPageDirection.RIGHT_TO_LEFT),
        ))
        assertFalse(MangaReaderLogic.pageDirectionIsReversed(MangaReaderPreferences()))
    }
}
