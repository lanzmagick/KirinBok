package app.kirinbok.engine.extensions.manga

object MangaSourceFilterLogic {
    private val triStateValues = setOf("0", "1", "2")

    fun validate(groups: List<MangaSourceFilterGroup>) {
        require(groups.all { it.id.isNotBlank() && it.title.isNotBlank() }) {
            "Manga filter groups must have an ID and title."
        }
        require(groups.map { it.id }.distinct().size == groups.size) {
            "A Manga source returned duplicate filter group IDs."
        }
        groups.forEach { group ->
            require(group.options.all { it.id.isNotBlank() && it.label.isNotBlank() }) {
                "Manga filter options must have an ID and label."
            }
            require(group.options.map { it.id }.distinct().size == group.options.size) {
                "A Manga source returned duplicate filter option IDs."
            }
            if (group.control == MangaSourceFilterControl.HEADER ||
                group.control == MangaSourceFilterControl.SEPARATOR
            ) {
                require(group.options.isEmpty()) {
                    "Structural Manga filter entries cannot contain selectable options."
                }
            }
        }
    }

    fun toggle(
        current: Map<String, List<String>>,
        group: MangaSourceFilterGroup,
        optionId: String,
    ): Map<String, List<String>> {
        require(
            group.control == MangaSourceFilterControl.MULTI_SELECT ||
                group.control == MangaSourceFilterControl.SINGLE_SELECT ||
                group.control == MangaSourceFilterControl.SORT ||
                group.control == MangaSourceFilterControl.TRI_STATE,
        ) { "This Manga filter control does not support option toggling." }
        require(
            group.options.any { it.id == optionId } ||
                (group.control == MangaSourceFilterControl.TRI_STATE && optionId in triStateValues),
        ) { "Unknown Manga filter option." }

        val selected = current[group.id].orEmpty()
        val next = if (group.control == MangaSourceFilterControl.MULTI_SELECT) {
            if (optionId in selected) selected.filterNot { it == optionId } else selected + optionId
        } else {
            if (selected.singleOrNull() == optionId) emptyList() else listOf(optionId)
        }
        return current.withSelection(group.id, next)
    }

    /** Sets one native filter value without changing any other source filter. */
    fun setValue(
        current: Map<String, List<String>>,
        group: MangaSourceFilterGroup,
        value: String,
    ): Map<String, List<String>> {
        val next = when (group.control) {
            MangaSourceFilterControl.TEXT ->
                if (value.isEmpty()) emptyList() else listOf(value)
            MangaSourceFilterControl.CHECKBOX -> {
                require(value == "true" || value == "false") {
                    "Checkbox filters must be true or false."
                }
                listOf(value)
            }
            MangaSourceFilterControl.TRI_STATE -> {
                require(value in triStateValues) { "Tri-state filters must be 0, 1, or 2." }
                listOf(value)
            }
            MangaSourceFilterControl.SINGLE_SELECT,
            MangaSourceFilterControl.SORT -> {
                require(group.options.any { it.id == value }) { "Unknown Manga filter option." }
                listOf(value)
            }
            MangaSourceFilterControl.MULTI_SELECT ->
                throw IllegalArgumentException("Use toggle() to update a multi-select Manga filter.")
            MangaSourceFilterControl.HEADER,
            MangaSourceFilterControl.SEPARATOR ->
                throw IllegalArgumentException("Structural Manga filter entries cannot store values.")
        }
        return current.withSelection(group.id, next)
    }

    fun retainAvailableSelections(
        current: Map<String, List<String>>,
        groups: List<MangaSourceFilterGroup>,
    ): Map<String, List<String>> {
        val available = groups.associateBy { it.id }
        return current.mapNotNull { (groupId, values) ->
            val group = available[groupId] ?: return@mapNotNull null
            val retained = when (group.control) {
                MangaSourceFilterControl.TEXT ->
                    values.firstOrNull()?.takeIf { it.isNotEmpty() }?.let(::listOf).orEmpty()
                MangaSourceFilterControl.CHECKBOX ->
                    values.firstOrNull()?.takeIf { it == "true" || it == "false" }?.let(::listOf).orEmpty()
                MangaSourceFilterControl.TRI_STATE ->
                    values.firstOrNull()?.takeIf { it in triStateValues }?.let(::listOf).orEmpty()
                MangaSourceFilterControl.MULTI_SELECT ->
                    values.distinct().filter { value -> group.options.any { it.id == value } }
                MangaSourceFilterControl.SINGLE_SELECT,
                MangaSourceFilterControl.SORT ->
                    values.firstOrNull()?.takeIf { value -> group.options.any { it.id == value } }
                        ?.let(::listOf).orEmpty()
                MangaSourceFilterControl.HEADER,
                MangaSourceFilterControl.SEPARATOR -> emptyList()
            }
            retained.takeIf { it.isNotEmpty() }?.let { groupId to it }
        }.toMap()
    }

    private fun Map<String, List<String>>.withSelection(
        groupId: String,
        values: List<String>,
    ): Map<String, List<String>> = toMutableMap().apply {
        if (values.isEmpty()) remove(groupId) else put(groupId, values)
    }
}
