package tachiyomi.domain.source.manga.interactor

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.repository.SavedSearchRepository

// FOX --> ported from Anikku domain source/interactor/GetSavedSearchBySourceId.kt
class GetSavedSearchBySourceId(
    private val savedSearchRepository: SavedSearchRepository,
) {

    suspend fun await(sourceId: Long): List<SavedSearch> {
        return savedSearchRepository.getBySourceId(sourceId)
    }

    fun subscribe(sourceId: Long): Flow<List<SavedSearch>> {
        return savedSearchRepository.getBySourceIdAsFlow(sourceId)
    }
}
// FOX <--
