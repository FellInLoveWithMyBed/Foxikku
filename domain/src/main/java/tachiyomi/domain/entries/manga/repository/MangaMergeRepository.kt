package tachiyomi.domain.entries.manga.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MergeMangaSettingsUpdate
import tachiyomi.domain.entries.manga.model.MergedMangaReference

// FOX --> merged entries, ported from Komikku
interface MangaMergeRepository {
    suspend fun getMergedMangaById(id: Long): List<Manga>

    suspend fun subscribeMergedMangaById(id: Long): Flow<List<Manga>>

    suspend fun getReferencesById(id: Long): List<MergedMangaReference>

    suspend fun getMergeIdByMangaId(mangaId: Long): Long?

    suspend fun subscribeReferencesById(id: Long): Flow<List<MergedMangaReference>>

    suspend fun updateSettings(update: MergeMangaSettingsUpdate): Boolean

    suspend fun updateAllSettings(values: List<MergeMangaSettingsUpdate>): Boolean

    suspend fun insert(reference: MergedMangaReference): Long?

    suspend fun insertAll(references: List<MergedMangaReference>)

    suspend fun deleteById(id: Long)

    suspend fun deleteByMergeId(mergeId: Long)

    suspend fun getMergeMangaForDownloading(mergeId: Long): List<Manga>
}
// FOX <--
