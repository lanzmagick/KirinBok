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
    private val textFilter = MangaSourceFilterGroup(
        id = "author",
        title = "Author",
        kind = MangaSourceFilterKind.OTHER,
        options = emptyList(),
        control = MangaSourceFilterControl.TEXT,
    )
    private val checkbox = MangaSourceFilterGroup(
        id = "adult",
        title = "Include adult content",
        kind = MangaSourceFilterKind.OTHER,
        options = emptyList(),
        control = MangaSourceFilterControl.CHECKBOX,
    )
    private val triState = MangaSourceFilterGroup(
        id = "spoilers",
        title = "Spoilers",
        kind = MangaSourceFilterKind.OTHER,
        options = emptyList(),
        control = MangaSourceFilterControl.TRI_STATE,
    )
    private val sort = MangaSourceFilterGroup(
        id = "sort",
        title = "Sort",
        kind = MangaSourceFilterKind.OTHER,
        options = listOf(
            MangaSourceFilterOption("0:asc", "Title ascending"),
            MangaSourceFilterOption("0:desc", "Title descending"),
        ),
        control = MangaSourceFilterControl.SORT,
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
    fun textFiltersCanBeUpdatedAndClearedWithoutLosingOtherFilters() {
        val selected = MangaSourceFilterLogic.setValue(emptyMap(), textFilter, "Akira")
        val withCategory = MangaSourceFilterLogic.toggle(selected, categories, "action")
        assertEquals(listOf("Akira"), withCategory["author"])
        assertEquals(listOf("action"), withCategory["genre"])
        assertEquals(
            mapOf("genre" to listOf("action")),
            MangaSourceFilterLogic.setValue(withCategory, textFilter, ""),
        )
    }

    @Test
    fun checkboxAndTriStateKeepTheirNativeStateValues() {
        val enabled = MangaSourceFilterLogic.setValue(emptyMap(), checkbox, "true")
        val excluded = MangaSourceFilterLogic.setValue(enabled, triState, "2")
        assertEquals(listOf("true"), excluded["adult"])
        assertEquals(listOf("2"), excluded["spoilers"])
        val disabled = MangaSourceFilterLogic.setValue(excluded, checkbox, "false")
        assertEquals(mapOf("adult" to listOf("false"), "spoilers" to listOf("2")), disabled)
    }

    @Test
    fun sortSelectionIsSingleChoiceAndCanBeCleared() {
        val ascending = MangaSourceFilterLogic.toggle(emptyMap(), sort, "0:asc")
        val descending = MangaSourceFilterLogic.toggle(ascending, sort, "0:desc")
        assertEquals(listOf("0:desc"), descending["sort"])
        assertTrue(MangaSourceFilterLogic.toggle(descending, sort, "0:desc").isEmpty())
    }

    @Test
    fun unavailableOptionsAndGroupsAreDiscarded() {
        val saved = mapOf(
            "genre" to listOf("action", "deleted", "action"),
            "old-group" to listOf("gone"),
            "status" to listOf("ongoing", "completed"),
            "author" to listOf("Akira"),
            "adult" to listOf("false"),
            "spoilers" to listOf("7"),
            "sort" to listOf("0:asc"),
        )
        assertEquals(
            mapOf(
                "genre" to listOf("action"),
                "status" to listOf("ongoing"),
                "author" to listOf("Akira"),
                "adult" to listOf("false"),
                "sort" to listOf("0:asc"),
            ),
            MangaSourceFilterLogic.retainAvailableSelections(
                saved,
                listOf(categories, status, textFilter, checkbox, triState, sort),
            ),
        )
    }

    @Test
    fun structuralEntriesDoNotRetainSelections() {
        val header = MangaSourceFilterGroup(
            id = "heading",
            title = "Content",
            kind = MangaSourceFilterKind.OTHER,
            options = emptyList(),
            control = MangaSourceFilterControl.HEADER,
        )
        assertTrue(
            MangaSourceFilterLogic.retainAvailableSelections(
                mapOf("heading" to listOf("value")),
                listOf(header),
            ).isEmpty(),
        )
    }

    @Test
    fun validationRejectsDuplicateIdentifiersAndStructuralOptions() {
        val duplicate = categories.copy(options = categories.options + categories.options.first())
        assertTrue(
            runCatching { MangaSourceFilterLogic.validate(listOf(duplicate)) }
                .exceptionOrNull() is IllegalArgumentException,
        )

        val malformedHeader = MangaSourceFilterGroup(
            id = "header",
            title = "Header",
            kind = MangaSourceFilterKind.OTHER,
            options = listOf(MangaSourceFilterOption("x", "X")),
            control = MangaSourceFilterControl.HEADER,
        )
        assertTrue(
            runCatching { MangaSourceFilterLogic.validate(listOf(malformedHeader)) }
                .exceptionOrNull() is IllegalArgumentException,
        )
    }
}
