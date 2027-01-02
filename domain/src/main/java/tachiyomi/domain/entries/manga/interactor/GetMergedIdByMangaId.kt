package tachiyomi.domain.entries.manga.interactor

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.repository.MangaMergeRepository

// FOX --> merged entries: find the merge that already owns a child entry
class GetMergedIdByMangaId(
    private val mangaMergeRepository: MangaMergeRepository,
) {

    suspend fun await(mangaId: Long): Long? {
        return try {
            mangaMergeRepository.getMergeIdByMangaId(mangaId)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            null
        }
    }
}
// FOX <--
