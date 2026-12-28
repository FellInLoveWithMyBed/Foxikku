package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.repository.SavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/GetSavedSearchById.kt
class GetSavedSearchById(
    private val savedSearchRepository: SavedSearchRepository,
) {

    suspend fun await(savedSearchId: Long): SavedSearch {
        return savedSearchRepository.getById(savedSearchId)!!
    }

    suspend fun awaitOrNull(savedSearchId: Long): SavedSearch? {
        return savedSearchRepository.getById(savedSearchId)
    }
}
// FOX <--
