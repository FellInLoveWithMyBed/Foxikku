package tachiyomi.domain.source.manga.interactor

import tachiyomi.domain.source.manga.repository.SavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/DeleteSavedSearchById.kt
class DeleteSavedSearchById(
    private val savedSearchRepository: SavedSearchRepository,
) {

    suspend fun await(savedSearchId: Long) {
        return savedSearchRepository.delete(savedSearchId)
    }
}
// FOX <--
