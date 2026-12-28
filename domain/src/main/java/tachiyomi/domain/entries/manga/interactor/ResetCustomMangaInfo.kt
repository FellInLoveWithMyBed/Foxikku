// FOX --> Custom manga info reset use case (Foxikku addition, Komikku has no reset).
package tachiyomi.domain.entries.manga.interactor

import tachiyomi.domain.entries.manga.repository.CustomMangaRepository

class ResetCustomMangaInfo(
    private val customMangaRepository: CustomMangaRepository,
) {

    suspend fun reset(mangaId: Long) = customMangaRepository.delete(mangaId)
}
// FOX <--
