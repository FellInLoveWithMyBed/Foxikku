package mihon.feature.upcoming.manga

import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMapIndexedNotNull
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.core.util.insertSeparatorsReversed
import eu.kanade.tachiyomi.util.lang.toLocalDate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.domain.upcoming.manga.interactor.GetUpcomingManga
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class UpcomingMangaScreenModel(
    private val getUpcomingManga: GetUpcomingManga = Injekt.get(),
) : StateScreenModel<UpcomingMangaScreenModel.State>(State()) {

    init {
        screenModelScope.launch {
            getUpcomingManga.subscribe().collectLatest {
                mutableState.update { state ->
                    val upcomingItems = it.toUpcomingMangaUIModels()
                    state.copy(
                        items = upcomingItems,
                        events = upcomingItems.toEvents(),
                        headerIndexes = upcomingItems.getHeaderIndexes(),
                    )
                }
            }
        }
    }

    private fun List<Manga>.toUpcomingMangaUIModels(
        // FOX --> the updating list can hold completed entries, and their expectedNextUpdate is null
        dateOf: (Manga) -> LocalDate? = { it.expectedNextUpdate?.toLocalDate() },
        // FOX <--
    ): ImmutableList<UpcomingMangaUIModel> {
        var mangaCount = 0
        return fastMap { UpcomingMangaUIModel.Item(it) }
            .insertSeparatorsReversed { before, after ->
                if (after != null) mangaCount++

                // FOX -->
                val beforeDate = before?.manga?.let(dateOf)
                val afterDate = after?.manga?.let(dateOf)
                // FOX <--

                if (beforeDate != afterDate && afterDate != null) {
                    UpcomingMangaUIModel.Header(afterDate, mangaCount).also { mangaCount = 0 }
                } else {
                    null
                }
            }
            .toImmutableList()
    }

    private fun List<UpcomingMangaUIModel>.toEvents(): ImmutableMap<LocalDate, Int> {
        return filterIsInstance<UpcomingMangaUIModel.Header>()
            .associate { it.date to it.mangaCount }
            .toImmutableMap()
    }

    private fun List<UpcomingMangaUIModel>.getHeaderIndexes(): ImmutableMap<LocalDate, Int> {
        return fastMapIndexedNotNull { index, upcomingUIModel ->
            if (upcomingUIModel is UpcomingMangaUIModel.Header) {
                upcomingUIModel.date to index
            } else {
                null
            }
        }
            .toMap()
            .toImmutableMap()
    }

    fun setSelectedYearMonth(yearMonth: YearMonth) {
        mutableState.update { it.copy(selectedYearMonth = yearMonth) }
    }

    // FOX --> second mode "To be updated", ported from Komikku/Anikku
    fun toggleUpdatingMangas() {
        if (state.value.isShowingUpdatingMangas) {
            mutableState.update { it.copy(isShowingUpdatingMangas = false, isLoadingUpdating = false) }
            return
        }
        mutableState.update {
            it.copy(isShowingUpdatingMangas = true, isLoadingUpdating = true, updatingItems = persistentListOf())
        }
        screenModelScope.launchIO {
            // FOX --> a completed entry has no expected update, but the update job still checks it at
            // nextUpdate, so the updating list groups it by that date instead of null
            val dateOf: (Manga) -> LocalDate? = { manga ->
                (
                    manga.expectedNextUpdate
                        ?: manga.nextUpdate.takeIf { it > 0 }?.let(Instant::ofEpochMilli)
                    )
                    ?.toLocalDate()
            }
            // FOX <--
            val updatingItems = try {
                getUpcomingManga.updatingMangas().toUpcomingMangaUIModels(dateOf)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not leave the loading screen on when the query fails
                logcat(LogPriority.ERROR, e) { "Failed to load the entries to be updated" }
                persistentListOf<UpcomingMangaUIModel>()
            }
            mutableState.update { state ->
                if (state.isShowingUpdatingMangas) {
                    state.copy(
                        updatingItems = updatingItems,
                        updatingEvents = updatingItems.toEvents(),
                        updatingHeaderIndexes = updatingItems.getHeaderIndexes(),
                        isLoadingUpdating = false,
                    )
                } else {
                    state
                }
            }
        }
    }
    // FOX <--

    data class State(
        val selectedYearMonth: YearMonth = YearMonth.now(),
        val items: ImmutableList<UpcomingMangaUIModel> = persistentListOf(),
        val events: ImmutableMap<LocalDate, Int> = persistentMapOf(),
        val headerIndexes: ImmutableMap<LocalDate, Int> = persistentMapOf(),
        // FOX --> second mode "To be updated"
        val isShowingUpdatingMangas: Boolean = false,
        val isLoadingUpdating: Boolean = true,
        val updatingItems: ImmutableList<UpcomingMangaUIModel> = persistentListOf(),
        val updatingEvents: ImmutableMap<LocalDate, Int> = persistentMapOf(),
        val updatingHeaderIndexes: ImmutableMap<LocalDate, Int> = persistentMapOf(),
        // FOX <--
    )
}
