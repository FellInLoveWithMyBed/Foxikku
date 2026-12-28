// FOX --> saved-search filters: serialize the active filter sheet into saved_search.filters_json and restore it.
package eu.kanade.tachiyomi.data.source.manga

import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

object SavedSearchFilters {
    private val serializer = FilterSerializer()

    fun encode(filters: FilterList): String? {
        return runCatching {
            serializer.serialize(filters)
                .takeIf { it.isNotEmpty() }
                ?.let { Json.encodeToString(JsonArray.serializer(), it) }
        }.getOrNull()
    }

    fun decode(filtersJson: String?, getDefaultFilters: () -> FilterList): FilterList {
        val filters = getDefaultFilters()
        if (filtersJson.isNullOrBlank()) return filters
        return runCatching {
            serializer.deserialize(filters, Json.decodeFromString(JsonArray.serializer(), filtersJson))
            filters
        }.getOrElse { getDefaultFilters() }
    }
}
// FOX <--
