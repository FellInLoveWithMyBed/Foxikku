package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.repository.FeedSavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/CountFeedSavedSearchBySourceId.kt
class CountFeedSavedSearchBySourceId(
    private val feedSavedSearchRepository: FeedSavedSearchRepository,
) {

    suspend fun await(sourceId: Long): Long {
        return feedSavedSearchRepository.countBySourceId(sourceId)
    }
}
// FOX <--
