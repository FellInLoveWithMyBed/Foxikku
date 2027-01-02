package tachiyomi.domain.entries.manga.interactor

import tachiyomi.domain.entries.manga.repository.MangaMergeRepository

// FOX --> merged entries, ported from Komikku
class DeleteMergeById(
    private val mangaMergeRepository: MangaMergeRepository,
) {

    suspend fun await(id: Long) {
        mangaMergeRepository.deleteById(id)
    }
}

class DeleteByMergeId(
    private val mangaMergeRepository: MangaMergeRepository,
) {

    suspend fun await(id: Long) {
        mangaMergeRepository.deleteByMergeId(id)
    }
}
// FOX <--
