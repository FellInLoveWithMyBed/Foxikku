package tachiyomi.data.source.manga

import tachiyomi.domain.source.manga.model.SavedSearch

// FOX --> ported from Anikku data source/SavedSearchMapper.kt
object SavedSearchMapper {
    fun map(
        id: Long,
        source: Long,
        name: String,
        query: String?,
        filtersJson: String?,
    ): SavedSearch {
        return SavedSearch(
            id = id,
            source = source,
            name = name,
            query = query,
            filtersJson = filtersJson,
        )
    }
}
// FOX <--
