package eu.kanade.tachiyomi.data.backup.create.creators

import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.backupSavedSearchMapper
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> saved searches backup, ported from Anikku
class SavedSearchBackupCreator(
    private val handler: MangaDatabaseHandler = Injekt.get(),
) {

    suspend operator fun invoke(): List<BackupSavedSearch> {
        return handler.awaitList {
            saved_searchQueries.selectAll(backupSavedSearchMapper)
        }
    }
}
// FOX <--
