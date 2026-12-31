package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import mihon.core.migration.migrations.DefaultExtensionReposMigration
import mihon.domain.extension.anime.repository.AnimeExtensionStoreRepository
import tachiyomi.mi.data.AnimeDatabase
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class AnimeExtensionStoreRestorer(
    private val database: AnimeDatabase = Injekt.get(),
    private val animeExtensionStoreRepository: AnimeExtensionStoreRepository = Injekt.get(),
) {
    suspend operator fun invoke(
        backupStore: BackupExtensionStore,
    ) {
        // The store table is keyed by index URL, so a second upsert of the same store only
        // writes the same row again and does not fail on the signing key.
        database.extension_storeQueries.upsert(
            indexUrl = backupStore.indexUrl,
            name = backupStore.name,
            badgeLabel = backupStore.badgeLabel ?: backupStore.name,
            signingKey = backupStore.signingKey,
            contactWebsite = backupStore.contactWebsite,
            contactDiscord = backupStore.contactDiscord,
            isLegacy = backupStore.isLegacy ?: true,
            extensionListUrl = backupStore.extensionListUrl,
        )
    }

    // FOX --> after a restore, drop a seeded default store that the restored backup does not have.
    // A backup with any form of the default store keeps it, so a differing URL form cannot lose it.
    // An empty list means the backup has no extension-store section (old backup or option unchecked),
    // so keep the seeded default too.
    suspend fun removeDefaultStoresMissingFrom(backupIndexUrls: Collection<String>) {
        if (backupIndexUrls.isEmpty()) return
        if (backupIndexUrls.any(DefaultExtensionReposMigration::isDefaultAnimeRepo)) return
        animeExtensionStoreRepository.getAll()
            .filter { DefaultExtensionReposMigration.isDefaultAnimeRepo(it.indexUrl) }
            .forEach { animeExtensionStoreRepository.remove(it.indexUrl) }
    }
    // FOX <--
}
