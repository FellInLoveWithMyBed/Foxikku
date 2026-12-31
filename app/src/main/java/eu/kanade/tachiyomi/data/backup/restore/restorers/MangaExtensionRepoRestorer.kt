package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import mihon.core.migration.migrations.DefaultExtensionReposMigration
import mihon.domain.extensionrepo.manga.interactor.GetMangaExtensionRepo
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MangaExtensionRepoRestorer(
    private val mangaHandler: MangaDatabaseHandler = Injekt.get(),
    private val getExtensionRepos: GetMangaExtensionRepo = Injekt.get(),
    private val mangaExtensionRepoRepository: MangaExtensionRepoRepository = Injekt.get(),
) {

    suspend operator fun invoke(
        backupRepo: BackupExtensionRepos,
    ) {
        val dbRepos = getExtensionRepos.getAll()
        val existingReposBySHA = dbRepos.associateBy { it.signingKeyFingerprint }
        val existingReposByUrl = dbRepos.associateBy { it.baseUrl }
        val urlExists = existingReposByUrl[backupRepo.baseUrl]
        val shaExists = existingReposBySHA[backupRepo.signingKeyFingerprint]
        if (urlExists != null) {
            if (urlExists.signingKeyFingerprint != backupRepo.signingKeyFingerprint) {
                error("Already Exists with different signing key fingerprint")
            }
            // FOX --> same URL and same key: the repo is already there, nothing to restore
            return
            // FOX <--
        }
        if (shaExists != null) {
            error("${shaExists.name} has the same signing key fingerprint")
        }
        mangaHandler.await {
            extension_reposQueries.insert(
                backupRepo.baseUrl,
                backupRepo.name,
                backupRepo.shortName,
                backupRepo.website,
                backupRepo.signingKeyFingerprint,
            )
        }
    }

    // FOX --> after a restore, drop a seeded default repo that the restored backup does not have.
    // A backup with any form of the default repo keeps it, so a differing URL form cannot lose it.
    // An empty list means the backup has no extension-store section (old backup or option unchecked),
    // so keep the seeded default too.
    suspend fun removeDefaultReposMissingFrom(backupBaseUrls: Collection<String>) {
        if (backupBaseUrls.isEmpty()) return
        if (backupBaseUrls.any(DefaultExtensionReposMigration::isDefaultMangaRepo)) return
        mangaExtensionRepoRepository.getAll()
            .filter { DefaultExtensionReposMigration.isDefaultMangaRepo(it.baseUrl) }
            .forEach { mangaExtensionRepoRepository.deleteRepo(it.baseUrl) }
    }
    // FOX <--
}
