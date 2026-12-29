package eu.kanade.presentation.more.stats

import androidx.compose.runtime.Immutable
import eu.kanade.presentation.more.stats.data.StatsData

sealed interface StatsScreenState {
    @Immutable
    data object Loading : StatsScreenState

    // FOX --> show an error with a retry, not a spinner that never ends
    @Immutable
    data object Error : StatsScreenState
    // FOX <--

    @Immutable
    data class SuccessManga(
        val overview: StatsData.MangaOverview,
        val titles: StatsData.MangaTitles,
        val chapters: StatsData.Chapters,
        val trackers: StatsData.Trackers,
    ) : StatsScreenState

    @Immutable
    data class SuccessAnime(
        val overview: StatsData.AnimeOverview,
        val titles: StatsData.AnimeTitles,
        val episodes: StatsData.Episodes,
        val trackers: StatsData.Trackers,
    ) : StatsScreenState
}
