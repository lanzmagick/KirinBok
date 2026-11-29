package app.kirinbok.core.util
import org.junit.Assert.assertEquals
import org.junit.Test
class MediaProgressTest {
    @Test fun progressIsClampedToRange() {
        assertEquals(0f, MediaProgress.normalize(-0.25f), 0f)
        assertEquals(1f, MediaProgress.normalize(1.25f), 0f)
        assertEquals(0.5f, MediaProgress.normalize(0.5f), 0f)
    }
    @Test fun invalidProgressFallsBackToZero() {
        assertEquals(0f, MediaProgress.normalize(Float.NaN), 0f)
        assertEquals(0f, MediaProgress.normalize(Float.POSITIVE_INFINITY), 0f)
    }
    @Test fun libraryIdIncludesKindAndSource() {
        assertEquals("ANIME:sample.source:42", MediaProgress.stableId("ANIME", "sample.source", "42"))
    }
}