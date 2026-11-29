package app.kirinbok.engine.extensions.manga

object MangaSourceFilterLogic {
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
        }
    }

    fun toggle(
        current: Map<String, List<String>>,
        group: MangaSourceFilterGroup,
        optionId: String,
    ): Map<String, List<String>> {
        require(group.options.any { it.id == optionId }) { "Unknown Manga filter option." }
        val selected = current[group.id].orEmpty()
        val next = if (group.multiple) {
            if (optionId in selected) selected.filterNot { it == optionId }
            else selected + optionId
        } else {
            if (selected.singleOrNull() == optionId) emptyList() else listOf(optionId)
        }
        return current.toMutableMap().apply {
            if (next.isEmpty()) remove(group.id) else put(group.id, next)
        }
    }

    fun retainAvailableSelections(
        current: Map<String, List<String>>,
        groups: List<MangaSourceFilterGroup>,
    ): Map<String, List<String>> {
        val available = groups.associateBy { it.id }
        return current.mapNotNull { (groupId, values) ->
            val group = available[groupId] ?: return@mapNotNull null
            val valid = values.distinct().filter { value -> group.options.any { it.id == value } }
            val retained = if (group.multiple) valid else valid.take(1)
            retained.takeIf { it.isNotEmpty() }?.let { groupId to it }
        }.toMap()
    }
}
