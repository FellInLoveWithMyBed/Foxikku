package tachiyomi.domain.entries.anime.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.MergeAnimeSettingsUpdate
import tachiyomi.domain.entries.anime.model.MergedAnimeReference

// FOX --> merged entries, ported from Anikku/Komikku
interface AnimeMergeRepository {
    suspend fun getMergedAnimeById(id: Long): List<Anime>

    suspend fun subscribeMergedAnimeById(id: Long): Flow<List<Anime>>

    suspend fun getReferencesById(id: Long): List<MergedAnimeReference>

    suspend fun getMergeIdByAnimeId(animeId: Long): Long?

    suspend fun subscribeReferencesById(id: Long): Flow<List<MergedAnimeReference>>

    suspend fun updateSettings(update: MergeAnimeSettingsUpdate): Boolean

    suspend fun updateAllSettings(values: List<MergeAnimeSettingsUpdate>): Boolean

    suspend fun insert(reference: MergedAnimeReference): Long?

    suspend fun insertAll(references: List<MergedAnimeReference>)

    suspend fun deleteById(id: Long)

    suspend fun deleteByMergeId(mergeId: Long)

    suspend fun getMergeAnimeForDownloading(mergeId: Long): List<Anime>
}
// FOX <--
