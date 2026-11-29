package app.kirinbok.data.manga

import android.content.Context
import app.kirinbok.engine.extensions.manga.MangaSourceFilterGroup
import app.kirinbok.engine.extensions.manga.MangaSourceFilterLogic
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object MangaSourcePreferencesStore {
    private const val PREFS = "kirinbok_manga_source_preferences"
    private const val KEY_PREFIX = "filters_"
    private val json = Json { ignoreUnknownKeys = true }

    fun load(context: Context, sourceId: Long): Map<String, List<String>> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PREFIX + sourceId, null)
            ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, List<String>>>(raw) }
            .getOrDefault(emptyMap())
    }

    fun save(context: Context, sourceId: Long, values: Map<String, List<String>>) {
        val key = KEY_PREFIX + sourceId
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sanitized = values.mapValues { (_, selected) -> selected.distinct() }
            .filterValues { it.isNotEmpty() }
        if (sanitized.isEmpty()) preferences.edit().remove(key).apply()
        else preferences.edit().putString(key, json.encodeToString(sanitized)).apply()
    }

    fun saveAvailable(
        context: Context,
        sourceId: Long,
        values: Map<String, List<String>>,
        groups: List<MangaSourceFilterGroup>,
    ): Map<String, List<String>> {
        val valid = MangaSourceFilterLogic.retainAvailableSelections(values, groups)
        save(context, sourceId, valid)
        return valid
    }
}
