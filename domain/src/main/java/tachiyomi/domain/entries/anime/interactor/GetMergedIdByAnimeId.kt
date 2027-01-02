package tachiyomi.domain.entries.anime.interactor

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.repository.AnimeMergeRepository

// FOX --> merged entries: find the merge that already owns a child entry
class GetMergedIdByAnimeId(
    private val animeMergeRepository: AnimeMergeRepository,
) {

    suspend fun await(animeId: Long): Long? {
        return try {
            animeMergeRepository.getMergeIdByAnimeId(animeId)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            null
        }
    }
}
// FOX <--
