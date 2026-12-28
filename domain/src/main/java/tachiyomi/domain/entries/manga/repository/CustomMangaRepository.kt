// FOX --> Custom manga info, ported from Komikku (tachiyomi.domain.manga.repository.CustomMangaRepository).
package tachiyomi.domain.entries.manga.repository

import tachiyomi.domain.entries.manga.model.CustomMangaInfo

interface CustomMangaRepository {

    /** All entries, from the in-memory copy. It is safe to call from any thread. */
    fun getAll(): List<CustomMangaInfo>

    /** The custom values of one manga, or null when the source values are used. */
    fun get(mangaId: Long): CustomMangaInfo?

    /** Saves the values. An entry with no values is removed. */
    suspend fun set(mangaInfo: CustomMangaInfo)

    /** Removes the custom values of one manga. */
    suspend fun delete(mangaId: Long)
}
// FOX <--
