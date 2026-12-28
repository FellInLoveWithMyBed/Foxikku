// FOX --> Custom manga info, ported from Komikku (tachiyomi.domain.manga.interactor.SetCustomMangaInfo).
package tachiyomi.domain.entries.manga.interactor

import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository

class SetCustomMangaInfo(
    private val customMangaRepository: CustomMangaRepository,
) {

    suspend fun set(mangaInfo: CustomMangaInfo) = customMangaRepository.set(mangaInfo)
}
// FOX <--
