package tachiyomi.data.source.manga

import kotlinx.coroutines.flow.Flow
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.repository.SavedSearchRepository

// FOX --> ported from Anikku data source/SavedSearchRepositoryImpl.kt
class SavedSearchRepositoryImpl(
    private val handler: MangaDatabaseHandler,
) : SavedSearchRepository {

    override suspend fun getById(savedSearchId: Long): SavedSearch? {
        return handler.awaitOneOrNull { saved_searchQueries.selectById(savedSearchId, SavedSearchMapper::map) }
    }

    override suspend fun getBySourceId(sourceId: Long): List<SavedSearch> {
        return handler.awaitList { saved_searchQueries.selectBySource(sourceId, SavedSearchMapper::map) }
    }

    override fun getBySourceIdAsFlow(sourceId: Long): Flow<List<SavedSearch>> {
        return handler.subscribeToList { saved_searchQueries.selectBySource(sourceId, SavedSearchMapper::map) }
    }

    override suspend fun delete(savedSearchId: Long) {
        handler.await { saved_searchQueries.deleteById(savedSearchId) }
    }

    override suspend fun insert(savedSearch: SavedSearch): Long {
        return handler.await(true) {
            val currentSavedSearches = handler.awaitList {
                saved_searchQueries.selectAll(SavedSearchMapper::map)
            }
            val existedSavedSearchId = currentSavedSearches.find { currentSavedSearch ->
                currentSavedSearch.source == savedSearch.source &&
                    currentSavedSearch.name == savedSearch.name &&
                    currentSavedSearch.query == savedSearch.query &&
                    currentSavedSearch.filtersJson == savedSearch.filtersJson
            }?.id

            // FOX--> insert in the one open transaction. A nested transaction told the
            // saved_search listeners about the row before the real commit, so the chip flow
            // read the old list on another connection and never refreshed.
            existedSavedSearchId
                ?: run {
                    saved_searchQueries.insert(
                        savedSearch.source,
                        savedSearch.name,
                        savedSearch.query,
                        savedSearch.filtersJson,
                    )
                    saved_searchQueries.selectLastInsertedRowId().executeAsOne()
                }
            // FOX<--
        }
    }

    override suspend fun insertAll(savedSearch: List<SavedSearch>) {
        handler.await(true) {
            savedSearch.forEach {
                saved_searchQueries.insert(
                    it.source,
                    it.name,
                    it.query,
                    it.filtersJson,
                )
            }
        }
    }
}
// FOX <--
