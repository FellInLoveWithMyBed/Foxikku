package tachiyomi.domain.entries.manga.interactor

import tachiyomi.domain.entries.manga.model.MergedMangaReference
import tachiyomi.domain.entries.manga.repository.MangaMergeRepository

// FOX --> merged entries, ported from Komikku
class InsertMergedReference(
    private val mangaMergeRepository: MangaMergeRepository,
) {

    suspend fun await(reference: MergedMangaReference): Long? {
        return mangaMergeRepository.insert(reference)
    }

    suspend fun awaitAll(references: List<MergedMangaReference>) {
        mangaMergeRepository.insertAll(references)
    }
}
// FOX <--
