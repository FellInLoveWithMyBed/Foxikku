package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.backupFeedMapper
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.data.source.manga.SavedSearchMapper
import tachiyomi.domain.source.manga.model.SavedSearch
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> feed restore, ported from Anikku
class FeedRestorer(
    private val handler: MangaDatabaseHandler = Injekt.get(),
) {

    suspend fun restoreFeeds(backupFeeds: List<BackupFeed>) {
        if (backupFeeds.isEmpty()) return

        handler.await(true) {
            val currentFeeds = handler.awaitList {
                feed_saved_searchQueries.selectAllFeedWithSavedSearch(backupFeedMapper)
            }.toMutableList()
            val currentSavedSearches = handler.awaitList {
                saved_searchQueries.selectAll(SavedSearchMapper::map)
            }.toMutableList()

            backupFeeds.forEach { backupFeed ->
                val exists = currentFeeds.any { currentFeed ->
                    currentFeed.source == backupFeed.source &&
                        currentFeed.global == backupFeed.global &&
                        sameSavedSearch(currentFeed.savedSearch, backupFeed.savedSearch)
                }
                if (exists) return@forEach

                val savedSearchId = backupFeed.savedSearch?.let { backupSavedSearch ->
                    val existingSavedSearch = currentSavedSearches.find { currentSavedSearch ->
                        currentSavedSearch.source == backupFeed.source &&
                            currentSavedSearch.name == backupSavedSearch.name &&
                            currentSavedSearch.query.orEmpty() == backupSavedSearch.query &&
                            normalizeFilters(currentSavedSearch.filtersJson) ==
                            normalizeFilters(backupSavedSearch.filterList)
                    }
                    existingSavedSearch?.id ?: run {
                        val query = backupSavedSearch.query.nullIfBlank()
                        val filtersJson = backupSavedSearch.filterList.nullIfBlank()
                            ?.takeUnless { it == "[]" }
                        saved_searchQueries.insert(
                            source = backupFeed.source,
                            name = backupSavedSearch.name,
                            query = query,
                            filtersJson = filtersJson,
                        )
                        val id = saved_searchQueries.selectLastInsertedRowId().executeAsOne()
                        currentSavedSearches += SavedSearch(
                            id = id,
                            source = backupFeed.source,
                            name = backupSavedSearch.name,
                            query = query,
                            filtersJson = filtersJson,
                        )
                        id
                    }
                }

                feed_saved_searchQueries.insert(
                    sourceId = backupFeed.source,
                    savedSearch = savedSearchId,
                    global = backupFeed.global,
                )
                currentFeeds += backupFeed
            }
        }
    }

    private fun sameSavedSearch(current: BackupSavedSearch?, backup: BackupSavedSearch?): Boolean {
        if (current == null || backup == null) return current == null && backup == null
        return current.name == backup.name &&
            current.query == backup.query &&
            normalizeFilters(current.filterList) == normalizeFilters(backup.filterList)
    }

    private fun normalizeFilters(filtersJson: String?): String {
        return filtersJson.nullIfBlank()?.takeUnless { it == "[]" } ?: "[]"
    }

    private fun String?.nullIfBlank(): String? = this?.takeIf { it.isNotBlank() }
}
// FOX <--
