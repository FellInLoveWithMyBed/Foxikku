package mihon.domain.extensionrepo.manga.interactor

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import mihon.domain.extensionrepo.model.ExtensionRepo
import mihon.domain.extensionrepo.service.ExtensionRepoService

class UpdateMangaExtensionRepo(
    private val repository: MangaExtensionRepoRepository,
    private val service: ExtensionRepoService,
) {

    /**
     * Refreshes every repo and returns how many repos could not be reached or had a bad index.
     * A failed repo keeps its last saved details instead of being removed or half-updated.
     */
    suspend fun awaitAll(): Int = coroutineScope {
        repository.getAll()
            .map { async { await(it) } }
            .awaitAll()
            .count { !it }
    }

    suspend fun await(repo: ExtensionRepo): Boolean {
        val newRepo = service.fetchRepoDetails(repo.baseUrl) ?: return false
        if (
            repo.signingKeyFingerprint.startsWith("NOFINGERPRINT") ||
            repo.signingKeyFingerprint == newRepo.signingKeyFingerprint
        ) {
            repository.upsertRepo(newRepo)
        }
        return true
    }
}
