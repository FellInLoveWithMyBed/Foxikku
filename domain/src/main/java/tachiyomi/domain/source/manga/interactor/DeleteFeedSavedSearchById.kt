package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.repository.FeedSavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/DeleteFeedSavedSearchById.kt
class DeleteFeedSavedSearchById(
    private val feedSavedSearchRepository: FeedSavedSearchRepository,
) {

    suspend fun await(feedSavedSearchId: Long) {
        return feedSavedSearchRepository.delete(feedSavedSearchId)
    }
}
// FOX <--
