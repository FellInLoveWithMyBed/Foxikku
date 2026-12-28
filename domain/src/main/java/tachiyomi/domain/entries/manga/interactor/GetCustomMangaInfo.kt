// FOX --> Custom manga info, ported from Komikku (tachiyomi.domain.manga.interactor.GetCustomMangaInfo).
package tachiyomi.domain.entries.manga.interactor

import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository

class GetCustomMangaInfo(
    private val customMangaRepository: CustomMangaRepository,
) {

    fun get(mangaId: Long): CustomMangaInfo? = customMangaRepository.get(mangaId)

    fun getAll(): List<CustomMangaInfo> = customMangaRepository.getAll()
}
// FOX <--
