package tachiyomi.data.source.manga

import tachiyomi.domain.source.manga.model.FeedSavedSearch

// FOX --> ported from Anikku data source/FeedSavedSearchMapper.kt
object FeedSavedSearchMapper {
    fun map(
        id: Long,
        source: Long,
        savedSearch: Long?,
        global: Boolean,
        feedOrder: Long,
    ): FeedSavedSearch {
        return FeedSavedSearch(
            id = id,
            source = source,
            savedSearch = savedSearch,
            global = global,
            feedOrder = feedOrder,
        )
    }
}
// FOX <--
