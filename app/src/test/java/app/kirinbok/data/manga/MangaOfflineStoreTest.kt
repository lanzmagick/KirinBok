package app.kirinbok.data.manga

import org.junit.Assert.assertTrue
import org.junit.Test

class MangaOfflineStoreTest {
    @Test fun directorySegmentsAreOneWayHashed() {
        // The public path API must not preserve path separators or traversal segments.
        val first = MangaOfflineStoreTestAccess.directorySegment("../escape")
        val second = MangaOfflineStoreTestAccess.directorySegment("..\\escape")
        assertTrue(first.matches(Regex("[a-f0-9]{32}")))
        assertTrue(second.matches(Regex("[a-f0-9]{32}")))
    }
}

private object MangaOfflineStoreTestAccess {
    fun directorySegment(value: String): String = MangaOfflineStore.testSafeSegment(value)
}
