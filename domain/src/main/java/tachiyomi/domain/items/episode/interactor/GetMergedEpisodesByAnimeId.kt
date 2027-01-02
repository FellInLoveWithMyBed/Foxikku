package tachiyomi.domain.items.episode.interactor

import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetMergedAnimeReferencesById
import tachiyomi.domain.entries.anime.model.MergedAnimeReference
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.repository.EpisodeRepository

// FOX --> merged entries, ported from Anikku/Komikku
class GetMergedEpisodesByAnimeId(
    private val episodeRepository: EpisodeRepository,
    private val getMergedAnimeReferencesById: GetMergedAnimeReferencesById,
) {

    suspend fun await(
        animeId: Long,
        dedupe: Boolean = true,
    ): List<Episode> {
        return transformMergedEpisodes(
            getMergedAnimeReferencesById.await(animeId),
            getFromDatabase(animeId),
            dedupe,
        )
    }

    suspend fun subscribe(
        animeId: Long,
        dedupe: Boolean = true,
    ): Flow<List<Episode>> {
        return try {
            episodeRepository.getMergedEpisodeByAnimeIdAsFlow(animeId)
                .combine(getMergedAnimeReferencesById.subscribe(animeId)) { episodes, references ->
                    transformMergedEpisodes(references, episodes, dedupe)
                }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            flowOf(emptyList())
        }
    }

    private suspend fun getFromDatabase(animeId: Long): List<Episode> {
        return try {
            episodeRepository.getMergedEpisodeByAnimeId(animeId)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            emptyList()
        }
    }

    private fun transformMergedEpisodes(
        animeReferences: List<MergedAnimeReference>,
        episodeList: List<Episode>,
        dedupe: Boolean,
    ): List<Episode> {
        if (!dedupe) return episodeList
        val sortMode = animeReferences
            .firstOrNull { it.animeSourceId == MERGED_SOURCE_ID }
            ?.episodeSortMode
            ?: MergedAnimeReference.EPISODE_SORT_NONE
        return dedupeEpisodes(sortMode, animeReferences, episodeList)
    }
}
// FOX <--

// FOX --> pure dedupe helpers, ported from Anikku/Komikku
internal fun findSourceWithMostEpisodes(episodeList: List<Episode>): Long? {
    return episodeList.groupBy { it.animeId }.maxByOrNull { it.value.size }?.key
}

internal fun findSourceWithHighestEpisodeNumber(episodeList: List<Episode>): Long? {
    return episodeList.maxByOrNull { it.episodeNumber }?.animeId
}

internal fun dedupeEpisodesByPriority(
    animeReferences: List<MergedAnimeReference>,
    episodeList: List<Episode>,
): List<Episode> {
    val sortedEpisodeList = mutableListOf<Episode>()

    var existingEpisodeIndex: Int
    episodeList.groupBy { it.animeId }
        .entries
        .sortedBy { (animeId) ->
            animeReferences.find { it.animeId == animeId }?.episodePriority ?: Int.MAX_VALUE
        }
        .forEach { (_, episodes) ->
            existingEpisodeIndex = -1
            episodes.forEach { episode ->
                val oldEpisodeIndex = existingEpisodeIndex
                if (episode.isRecognizedNumber) {
                    existingEpisodeIndex = sortedEpisodeList.indexOfFirst {
                        it.isRecognizedNumber &&
                            it.episodeNumber == episode.episodeNumber &&
                            it.animeId != episode.animeId
                    }
                    if (existingEpisodeIndex == -1) {
                        sortedEpisodeList.add(oldEpisodeIndex + 1, episode)
                        existingEpisodeIndex = oldEpisodeIndex + 1
                    }
                } else {
                    sortedEpisodeList.add(oldEpisodeIndex + 1, episode)
                    existingEpisodeIndex = oldEpisodeIndex + 1
                }
            }
        }

    return sortedEpisodeList.mapIndexed { index, episode ->
        episode.copy(sourceOrder = index.toLong())
    }
}

/**
 * Applies [mode] (an *EPISODE_SORT constant of [MergedAnimeReference]) to [episodeList].
 */
internal fun dedupeEpisodes(
    mode: Int,
    animeReferences: List<MergedAnimeReference>,
    episodeList: List<Episode>,
): List<Episode> {
    return when (mode) {
        MergedAnimeReference.EPISODE_SORT_PRIORITY -> dedupeEpisodesByPriority(animeReferences, episodeList)

        MergedAnimeReference.EPISODE_SORT_MOST_EPISODES -> {
            findSourceWithMostEpisodes(episodeList)?.let { animeId ->
                episodeList.filter { it.animeId == animeId }
            } ?: episodeList
        }

        MergedAnimeReference.EPISODE_SORT_HIGHEST_EPISODE_NUMBER -> {
            findSourceWithHighestEpisodeNumber(episodeList)?.let { animeId ->
                episodeList.filter { it.animeId == animeId }
            } ?: episodeList
        }

        else -> episodeList
    }
}
// FOX <--
