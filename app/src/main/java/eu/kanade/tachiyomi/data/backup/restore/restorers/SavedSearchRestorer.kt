package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.data.source.manga.SavedSearchMapper
import tachiyomi.domain.source.manga.model.SavedSearch
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> saved searches restore, ported from Anikku
class SavedSearchRestorer(
    private val handler: MangaDatabaseHandler = Injekt.get(),
) {

    suspend fun restoreSavedSearches(backupSavedSearches: List<BackupSavedSearch>) {
        if (backupSavedSearches.isEmpty()) return

        handler.await(true) {
            val currentSavedSearches = handler.awaitList {
                saved_searchQueries.selectAll(SavedSearchMapper::map)
            }.toMutableList()

            backupSavedSearches.forEach { backupSavedSearch ->
                val exists = currentSavedSearches.any { currentSavedSearch ->
                    currentSavedSearch.source == backupSavedSearch.source &&
                        currentSavedSearch.name == backupSavedSearch.name &&
                        currentSavedSearch.query.orEmpty() == backupSavedSearch.query &&
                        normalizeFilters(currentSavedSearch.filtersJson) ==
                        normalizeFilters(backupSavedSearch.filterList)
                }
                if (exists) return@forEach

                val query = backupSavedSearch.query.nullIfBlank()
                val filtersJson = backupSavedSearch.filterList.nullIfBlank()?.takeUnless { it == "[]" }
                saved_searchQueries.insert(
                    source = backupSavedSearch.source,
                    name = backupSavedSearch.name,
                    query = query,
                    filtersJson = filtersJson,
                )
                val id = saved_searchQueries.selectLastInsertedRowId().executeAsOne()
                currentSavedSearches += SavedSearch(
                    id = id,
                    source = backupSavedSearch.source,
                    name = backupSavedSearch.name,
                    query = query,
                    filtersJson = filtersJson,
                )
            }
        }
    }

    internal fun normalizeFilters(filtersJson: String?): String {
        return filtersJson.nullIfBlank()?.takeUnless { it == "[]" } ?: "[]"
    }

    private fun String?.nullIfBlank(): String? = this?.takeIf { it.isNotBlank() }
}
// FOX <--
