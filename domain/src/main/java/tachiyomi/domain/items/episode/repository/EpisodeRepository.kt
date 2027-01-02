package tachiyomi.domain.items.episode.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.model.EpisodeUpdate

interface EpisodeRepository {

    suspend fun addAllEpisodes(episodes: List<Episode>): List<Episode>

    suspend fun updateEpisode(episodeUpdate: EpisodeUpdate)

    suspend fun updateAllEpisodes(episodeUpdates: List<EpisodeUpdate>)

    suspend fun updateEpisodeProgress(
        episodeId: Long,
        seen: Boolean?,
        lastSecondSeen: Long,
        totalSeconds: Long,
    )

    suspend fun removeEpisodesWithIds(episodeIds: List<Long>)

    suspend fun getEpisodeByAnimeId(animeId: Long): List<Episode>

    suspend fun getBookmarkedEpisodesByAnimeId(animeId: Long): List<Episode>

    suspend fun getEpisodeById(id: Long): Episode?

    suspend fun getEpisodeByAnimeIdAsFlow(animeId: Long): Flow<List<Episode>>

    suspend fun getEpisodeByUrlAndAnimeId(url: String, animeId: Long): Episode?

    // FOX --> merged entries. The defaults keep test fakes of older code working.
    suspend fun getMergedEpisodeByAnimeId(animeId: Long): List<Episode> {
        return emptyList()
    }

    suspend fun getMergedEpisodeByAnimeIdAsFlow(animeId: Long): Flow<List<Episode>> {
        return flowOf(emptyList())
    }
    // FOX <--
}
