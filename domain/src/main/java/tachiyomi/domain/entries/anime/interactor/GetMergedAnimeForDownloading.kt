package tachiyomi.domain.entries.anime.interactor

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.repository.AnimeMergeRepository

// FOX --> merged entries, ported from Anikku/Komikku
class GetMergedAnimeForDownloading(
    private val animeMergeRepository: AnimeMergeRepository,
) {

    suspend fun await(id: Long): List<Anime> {
        return try {
            animeMergeRepository.getMergeAnimeForDownloading(id)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            emptyList()
        }
    }
}
// FOX <--
