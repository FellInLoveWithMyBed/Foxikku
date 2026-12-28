package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.repository.FeedSavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/GetSavedSearchGlobalFeed.kt
class GetSavedSearchGlobalFeed(
    private val feedSavedSearchRepository: FeedSavedSearchRepository,
) {

    suspend fun await(): List<SavedSearch> {
        return feedSavedSearchRepository.getGlobalFeedSavedSearch()
    }
}
// FOX <--
