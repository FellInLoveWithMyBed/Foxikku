package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.models.Backup

/**
 * Checks that a decoded backup contains at least one section this app knows how to restore.
 *
 * A backup made by an unsupported newer schema can decode successfully through protobuf while
 * only containing unknown field numbers, which leaves every known list empty.
 */
internal object BackupFormat {
    fun isSupported(backup: Backup): Boolean = !backup.isLegacy || hasSupportedContent(backup)

    fun hasSupportedContent(backup: Backup): Boolean = with(backup) {
        backupManga.isNotEmpty() ||
            backupCategories.isNotEmpty() ||
            backupSources.isNotEmpty() ||
            backupPreferences.isNotEmpty() ||
            backupSourcePreferences.isNotEmpty() ||
            backupMangaExtensionRepo.isNotEmpty() ||
            backupAnime.isNotEmpty() ||
            backupAnimeCategories.isNotEmpty() ||
            backupAnimeSources.isNotEmpty() ||
            backupExtensions.isNotEmpty() ||
            backupAnimeExtensionStores.isNotEmpty() ||
            backupCustomButton.isNotEmpty() ||
            backupSavedSearches.isNotEmpty() ||
            backupFeeds.isNotEmpty()
    }
}
