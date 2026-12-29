package eu.kanade.tachiyomi.ui.stats.anime

import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMapNotNull
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.core.util.fastCountNot
import eu.kanade.core.util.fastFilterNot
import eu.kanade.presentation.more.stats.StatsScreenState
import eu.kanade.presentation.more.stats.data.StatsData
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.season.interactor.GetAnimeSeasonsByParentId
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_HAS_UNVIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_VIEWED
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.source.local.entries.anime.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class AnimeStatsScreenModel(
    private val downloadManager: AnimeDownloadManager = Injekt.get(),
    private val getAnimelibAnime: GetLibraryAnime = Injekt.get(),
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId = Injekt.get(),
    private val getSeasons: GetAnimeSeasonsByParentId = Injekt.get(),
    private val getTracks: GetAnimeTracks = Injekt.get(),
    private val preferences: LibraryPreferences = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
) : StateScreenModel<StatsScreenState>(StatsScreenState.Loading) {

    private val loggedInTrackers by lazy { trackerManager.loggedInTrackers().filter { it is AnimeTracker } }

    // FOX --> retry and error state, so a failed load does not show a spinner forever
    private var loadJob: Job? = null

    init {
        load()
    }

    fun retry() {
        mutableState.update { StatsScreenState.Loading }
        load()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = screenModelScope.launchIO {
            try {
                // FOX --> watch the library flow, so the numbers update after watching an episode
                getAnimelibAnime.subscribe().collectLatest { animelibAnime ->
                    loadState(animelibAnime)
                }
                // The flow catches database errors and ends. Show the retry screen then.
                if (state.value is StatsScreenState.Loading) {
                    mutableState.update { StatsScreenState.Error }
                }
                // FOX <--
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                mutableState.update { StatsScreenState.Error }
            }
        }
    }
    // FOX <--

    private suspend fun loadState(animelibAnime: List<LibraryAnime>) {
        val distinctLibraryAnime = animelibAnime.fastDistinctBy { it.id }

        val animeTrackMap = getAnimeTrackMap(distinctLibraryAnime)
        val scoredAnimeTrackerMap = getScoredAnimeTrackMap(animeTrackMap)

        val meanScore = getTrackMeanScore(scoredAnimeTrackerMap)

        // FOX --> count the episodes of every season for season-type anime
        val episodeIds = distinctLibraryAnime.flatMap { libraryAnime ->
            if (libraryAnime.anime.fetchType == FetchType.Seasons) {
                getSeasons.await(libraryAnime.anime.id).map { it.anime.id }
            } else {
                listOf(libraryAnime.anime.id)
            }
        }.distinct()
        val episodes = episodeIds.flatMap { getEpisodesByAnimeId.await(it) }
        val totalSeenDuration = episodes.sumOf { episode ->
            if (episode.seen) episode.totalSeconds else episode.lastSecondSeen
        }
        // FOX <--

        val overviewStatData = StatsData.AnimeOverview(
            libraryAnimeCount = distinctLibraryAnime.size,
            completedAnimeCount = distinctLibraryAnime.count {
                it.anime.status.toInt() == SAnime.COMPLETED && it.unseenCount == 0L
            },
            totalSeenDuration = totalSeenDuration,
        )

        val titlesStatData = StatsData.AnimeTitles(
            globalUpdateItemCount = getGlobalUpdateItemCount(animelibAnime),
            startedAnimeCount = distinctLibraryAnime.count { it.hasStarted },
            localAnimeCount = distinctLibraryAnime.count { it.anime.isLocal() },
        )

        val chaptersStatData = StatsData.Episodes(
            totalEpisodeCount = episodes.size,
            readEpisodeCount = episodes.count { it.seen },
            downloadCount = downloadManager.getDownloadCount(),
        )

        val trackersStatData = StatsData.Trackers(
            trackedTitleCount = animeTrackMap.count { it.value.isNotEmpty() },
            meanScore = meanScore,
            trackerCount = loggedInTrackers.size,
        )

        mutableState.update {
            StatsScreenState.SuccessAnime(
                overview = overviewStatData,
                titles = titlesStatData,
                episodes = chaptersStatData,
                trackers = trackersStatData,
            )
        }
    }

    private fun getGlobalUpdateItemCount(libraryAnime: List<LibraryAnime>): Int {
        val includedCategories = preferences.animeUpdateCategories().get().map { it.toLong() }
        val includedAnime = if (includedCategories.isNotEmpty()) {
            libraryAnime.filter { it.category in includedCategories }
        } else {
            libraryAnime
        }

        val excludedCategories = preferences.animeUpdateCategoriesExclude().get().map { it.toLong() }
        val excludedMangaIds = if (excludedCategories.isNotEmpty()) {
            libraryAnime.fastMapNotNull { anime ->
                anime.id.takeIf { anime.category in excludedCategories }
            }
        } else {
            emptyList()
        }

        val updateRestrictions = preferences.autoUpdateItemRestrictions().get()
        return includedAnime
            .fastFilterNot { it.anime.id in excludedMangaIds }
            .fastDistinctBy { it.anime.id }
            .fastCountNot {
                (ENTRY_NON_COMPLETED in updateRestrictions && it.anime.status.toInt() == SAnime.COMPLETED) ||
                    (ENTRY_HAS_UNVIEWED in updateRestrictions && it.unseenCount != 0L) ||
                    (ENTRY_NON_VIEWED in updateRestrictions && it.totalCount > 0 && !it.hasStarted)
            }
    }

    private suspend fun getAnimeTrackMap(libraryAnime: List<LibraryAnime>): Map<Long, List<AnimeTrack>> {
        val loggedInTrackerIds = loggedInTrackers.map { it.id }.toHashSet()
        return libraryAnime.associate { anime ->
            val tracks = getTracks.await(anime.id)
                .fastFilter { it.trackerId in loggedInTrackerIds }

            anime.id to tracks
        }
    }

    private fun getScoredAnimeTrackMap(animeTrackMap: Map<Long, List<AnimeTrack>>): Map<Long, List<AnimeTrack>> {
        return animeTrackMap.mapNotNull { (animeId, tracks) ->
            val trackList = tracks.mapNotNull { track ->
                track.takeIf { it.score > 0.0 }
            }
            if (trackList.isEmpty()) return@mapNotNull null
            animeId to trackList
        }.toMap()
    }

    private fun getTrackMeanScore(scoredAnimeTrackMap: Map<Long, List<AnimeTrack>>): Double {
        return scoredAnimeTrackMap
            .map { (_, tracks) ->
                tracks.map(::get10PointScore).average()
            }
            .fastFilter { !it.isNaN() }
            .average()
    }

    private fun get10PointScore(track: AnimeTrack): Double {
        val service = trackerManager.get(track.trackerId)!!
        return service.animeService.get10PointScore(track)
    }
}
