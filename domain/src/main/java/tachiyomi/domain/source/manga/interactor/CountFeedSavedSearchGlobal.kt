package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.repository.FeedSavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/CountFeedSavedSearchGlobal.kt
class CountFeedSavedSearchGlobal(
    private val feedSavedSearchRepository: FeedSavedSearchRepository,
) {

    suspend fun await(): Long {
        return feedSavedSearchRepository.countGlobal()
    }
}
// FOX <--
