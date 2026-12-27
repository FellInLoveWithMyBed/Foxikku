package eu.kanade.domain.track.anime.interactor

import eu.kanade.domain.track.anime.model.toDbTrack
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.toEpisodeUpdate
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.domain.track.anime.model.AnimeTrack
import kotlin.math.max

// FOX --> two-way tracker sync, ported from Komikku
class SyncEpisodeProgressWithTrack(
    private val updateEpisode: UpdateEpisode,
    private val insertTrack: InsertAnimeTrack,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
) {

    suspend fun await(
        animeId: Long,
        remoteTrack: AnimeTrack,
        service: AnimeTracker,
        enhancedTrackersOnly: Boolean = true,
    ): Int? {
        if (enhancedTrackersOnly && service !is EnhancedAnimeTracker) {
            return null
        }

        // Current episodes in database, sort by source's order because database's order is a mess
        val dbEpisodes = getEpisodesByAnimeId.await(animeId)
            .sortedByDescending { it.sourceOrder }
            .filter { it.isRecognizedNumber }

        val sortedEpisodes = dbEpisodes
            .sortedBy { it.episodeNumber }

        var lastCheckEpisode: Double
        var checkingEpisode = 0.0

        /**
         * Episodes to update to follow tracker: only continuous incremental episodes
         * any abnormal episode number will stop it from updating seen status further.
         */
        val episodeUpdates = dbEpisodes
            .takeWhile { episode ->
                lastCheckEpisode = checkingEpisode
                checkingEpisode = episode.episodeNumber
                episode.episodeNumber >= lastCheckEpisode && episode.episodeNumber <= remoteTrack.lastEpisodeSeen
            }
            .filter { episode -> !episode.seen }
            .map { it.copy(seen = true).toEpisodeUpdate() }

        // only take into account continuous watching
        val localLastSeen = sortedEpisodes.takeWhile { it.seen }.lastOrNull()?.episodeNumber ?: 0F
        // Tracker will update to latest seen episode
        val lastSeen = max(remoteTrack.lastEpisodeSeen, localLastSeen.toDouble())
        val updatedTrack = remoteTrack.copy(lastEpisodeSeen = lastSeen)

        try {
            // Update Tracker to localLastSeen if needed
            if (lastSeen > remoteTrack.lastEpisodeSeen) {
                service.update(updatedTrack.toDbTrack())
                // update Track in database
                insertTrack.await(updatedTrack)
            }
            // Always update local episodes following Tracker even past episodes
            if (episodeUpdates.isNotEmpty() &&
                !service.hasNotStartedReading(remoteTrack.status)
            ) {
                updateEpisode.awaitAll(episodeUpdates)
                return lastSeen.toInt()
            }
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e)
        }
        return null
    }
}
// FOX <--
