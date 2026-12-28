package tachiyomi.domain.source.manga.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.source.manga.model.SavedSearch

// FOX --> ported from Anikku domain source/repository/SavedSearchRepository.kt
interface SavedSearchRepository {

    suspend fun getById(savedSearchId: Long): SavedSearch?

    suspend fun getBySourceId(sourceId: Long): List<SavedSearch>

    fun getBySourceIdAsFlow(sourceId: Long): Flow<List<SavedSearch>>

    suspend fun delete(savedSearchId: Long)

    suspend fun insert(savedSearch: SavedSearch): Long?

    suspend fun insertAll(savedSearch: List<SavedSearch>)
}
// FOX <--
