package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.repository.FeedSavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/GetSavedSearchBySourceIdFeed.kt
class GetSavedSearchBySourceIdFeed(
    private val feedSavedSearchRepository: FeedSavedSearchRepository,
) {

    suspend fun await(sourceId: Long): List<SavedSearch> {
        return feedSavedSearchRepository.getBySourceIdFeedSavedSearch(sourceId)
    }
}
// FOX <--
