package app.kirinbok.engine.extensions.manga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaSourceFilterLogicTest {
    private val categories = MangaSourceFilterGroup(
        id = "genre",
        title = "Genre",
        kind = MangaSourceFilterKind.CATEGORY,
        options = listOf(
            MangaSourceFilterOption("action", "Action"),
            MangaSourceFilterOption("comedy", "Comedy"),
        ),
        multiple = true,
    )
    private val status = MangaSourceFilterGroup(
        id = "status",
        title = "Status",
        kind = MangaSourceFilterKind.STATUS,
        options = listOf(
            MangaSourceFilterOption("ongoing", "Ongoing"),
            MangaSourceFilterOption("completed", "Completed"),
        ),
    )

    @Test
    fun multiSelectTogglesOptionsWithoutDroppingOtherValues() {
        val first = MangaSourceFilterLogic.toggle(emptyMap(), categories, "action")
        val second = MangaSourceFilterLogic.toggle(first, categories, "comedy")
        assertEquals(listOf("action", "comedy"), second["genre"])
        assertEquals(listOf("action"), MangaSourceFilterLogic.toggle(second, categories, "comedy")["genre"])
    }

    @Test
    fun singleSelectKeepsOnlyOneStatusAndAllowsClear() {
        val ongoing = MangaSourceFilterLogic.toggle(emptyMap(), status, "ongoing")
        val completed = MangaSourceFilterLogic.toggle(ongoing, status, "completed")
        assertEquals(listOf("completed"), completed["status"])
        assertTrue(MangaSourceFilterLogic.toggle(completed, status, "completed").isEmpty())
    }

    @Test
    fun unavailableOptionsAndGroupsAreDiscarded() {
        val saved = mapOf(
            "genre" to listOf("action", "deleted", "action"),
            "old-group" to listOf("gone"),
            "status" to listOf("ongoing", "completed"),
        )
        assertEquals(
            mapOf("genre" to listOf("action"), "status" to listOf("ongoing")),
            MangaSourceFilterLogic.retainAvailableSelections(saved, listOf(categories, status)),
        )
    }

    @Test
    fun validationRejectsDuplicateIdentifiers() {
        val duplicate = categories.copy(options = categories.options + categories.options.first())
        val error = runCatching { MangaSourceFilterLogic.validate(listOf(duplicate)) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}
