package tachiyomi.domain.entries.anime.interactor

import tachiyomi.domain.entries.anime.model.MergedAnimeReference
import tachiyomi.domain.entries.anime.repository.AnimeMergeRepository

// FOX --> merged entries, ported from Anikku/Komikku
class InsertMergedAnimeReference(
    private val animeMergeRepository: AnimeMergeRepository,
) {

    suspend fun await(reference: MergedAnimeReference): Long? {
        return animeMergeRepository.insert(reference)
    }

    suspend fun awaitAll(references: List<MergedAnimeReference>) {
        animeMergeRepository.insertAll(references)
    }
}
// FOX <--
