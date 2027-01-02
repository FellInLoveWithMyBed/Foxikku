package tachiyomi.domain.entries.anime.interactor

import tachiyomi.domain.entries.anime.repository.AnimeMergeRepository

// FOX --> merged entries, ported from Anikku/Komikku
class DeleteAnimeMergeById(
    private val animeMergeRepository: AnimeMergeRepository,
) {

    suspend fun await(id: Long) {
        animeMergeRepository.deleteById(id)
    }
}

class DeleteAnimeByMergeId(
    private val animeMergeRepository: AnimeMergeRepository,
) {

    suspend fun await(id: Long) {
        animeMergeRepository.deleteByMergeId(id)
    }
}
// FOX <--
