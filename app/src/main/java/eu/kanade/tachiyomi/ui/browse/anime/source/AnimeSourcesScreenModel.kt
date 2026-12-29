package eu.kanade.tachiyomi.ui.browse.anime.source

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.anime.interactor.GetEnabledAnimeSources
import eu.kanade.domain.source.anime.interactor.ToggleAnimeSource
import eu.kanade.domain.source.anime.interactor.ToggleAnimeSourcePin
import eu.kanade.domain.source.interactor.GetSourceCategories
import eu.kanade.domain.source.interactor.SetSourceCategory
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import eu.kanade.tachiyomi.util.system.LAST_USED_KEY
import eu.kanade.tachiyomi.util.system.PINNED_KEY
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.anime.model.Pin
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.TreeMap

class AnimeSourcesScreenModel(
    private val preferences: BasePreferences = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    private val getEnabledAnimeSources: GetEnabledAnimeSources = Injekt.get(),
    private val toggleSource: ToggleAnimeSource = Injekt.get(),
    private val toggleSourcePin: ToggleAnimeSourcePin = Injekt.get(),
    // FOX --> source categories, ported from Anikku
    private val getSourceCategories: GetSourceCategories = Injekt.get(),
    private val setSourceCategory: SetSourceCategory = Injekt.get(),
    // FOX <--
) : StateScreenModel<AnimeSourcesScreenModel.State>(State()) {

    private val _events = Channel<Event>(Int.MAX_VALUE)
    val events = _events.receiveAsFlow()

    // FOX --> source categories
    private var allSources: List<AnimeSource> = emptyList()
    // FOX <--

    init {
        screenModelScope.launchIO {
            getEnabledAnimeSources.subscribe()
                // FOX --> source categories
                .combine(getSourceCategories.subscribe(isAnime = true)) { sources, categories ->
                    sources to categories
                }
                // FOX <--
                .catch {
                    logcat(LogPriority.ERROR, it)
                    // FOX --> leave the loading state, so an error does not show a spinner forever
                    mutableState.update { state -> state.copy(isLoading = false) }
                    // FOX <--
                    _events.send(Event.FailedFetchingSources)
                }
                .collectLatest { (sources, categories) ->
                    collectLatestAnimeSources(sources, categories)
                }
        }
    }

    private fun collectLatestAnimeSources(sources: List<AnimeSource>, categories: List<String> = emptyList()) {
        // FOX --> source categories
        allSources = sources
        // FOX <--
        mutableState.update { state ->
            // FOX --> source categories. A category renamed or deleted in the category screen must not stay
            // selected, or the list shows nothing behind the wrong tab.
            val selectedCategory = state.selectedCategory.takeIf {
                it == CATEGORY_ALL || it == CATEGORY_DEFAULT || it in categories
            } ?: CATEGORY_ALL
            val filteredSources = filterSourcesByCategory(sources, selectedCategory)
            // FOX <--
            val map = TreeMap<String, MutableList<AnimeSource>> { d1, d2 ->
                // Sources without a lang defined will be placed at the end
                when {
                    d1 == LAST_USED_KEY && d2 != LAST_USED_KEY -> -1
                    d2 == LAST_USED_KEY && d1 != LAST_USED_KEY -> 1
                    d1 == PINNED_KEY && d2 != PINNED_KEY -> -1
                    d2 == PINNED_KEY && d1 != PINNED_KEY -> 1
                    d1 == "" && d2 != "" -> 1
                    d2 == "" && d1 != "" -> -1
                    else -> d1.compareTo(d2)
                }
            }
            // FOX --> source categories
            val byLang = filteredSources.groupByTo(map) {
                when {
                    it.isUsedLast -> LAST_USED_KEY
                    Pin.Actual in it.pin -> PINNED_KEY
                    else -> it.lang
                }
            }
            // FOX <--

            state.copy(
                isLoading = false,
                // FOX --> source categories
                categories = categories.toImmutableList(),
                selectedCategory = selectedCategory,
                // FOX <--
                items = byLang
                    .flatMap {
                        listOf(
                            AnimeSourceUiModel.Header(it.key),
                            *it.value.map { source ->
                                AnimeSourceUiModel.Item(source)
                            }.toTypedArray(),
                        )
                    }
                    .toImmutableList(),
            )
        }
    }

    fun toggleSource(source: AnimeSource) {
        toggleSource.await(source)
    }

    fun togglePin(source: AnimeSource) {
        toggleSourcePin.await(source)
    }

    // FOX --> source categories, ported from Anikku
    private fun filterSourcesByCategory(
        sources: List<AnimeSource>,
        selectedCategory: String,
    ): List<AnimeSource> = when (selectedCategory) {
        CATEGORY_ALL -> sources
        CATEGORY_DEFAULT -> sources.filter { it.category == null }
        else -> sources.filter { it.category == selectedCategory }
    }

    fun selectCategory(category: String) {
        mutableState.update { state ->
            state.copy(
                selectedCategory = category,
                items = buildItems(filterSourcesByCategory(allSources, category)),
            )
        }
    }

    private fun buildItems(sources: List<AnimeSource>): ImmutableList<AnimeSourceUiModel> {
        val map = TreeMap<String, MutableList<AnimeSource>> { d1, d2 ->
            when {
                d1 == LAST_USED_KEY && d2 != LAST_USED_KEY -> -1
                d2 == LAST_USED_KEY && d1 != LAST_USED_KEY -> 1
                d1 == PINNED_KEY && d2 != PINNED_KEY -> -1
                d2 == PINNED_KEY && d1 != PINNED_KEY -> 1
                d1 == "" && d2 != "" -> 1
                d2 == "" && d1 != "" -> -1
                else -> d1.compareTo(d2)
            }
        }
        val byLang = sources.groupByTo(map) {
            when {
                it.isUsedLast -> LAST_USED_KEY
                Pin.Actual in it.pin -> PINNED_KEY
                else -> it.lang
            }
        }
        return byLang
            .flatMap {
                listOf(
                    AnimeSourceUiModel.Header(it.key),
                    *it.value.map { source -> AnimeSourceUiModel.Item(source) }.toTypedArray(),
                )
            }
            .toImmutableList()
    }

    fun updateSourceCategory(source: AnimeSource, category: String?) {
        screenModelScope.launchIO {
            setSourceCategory.await(source.id, category, isAnime = true)
        }
    }

    fun showSourceCategoryDialog(source: AnimeSource) {
        mutableState.update { it.copy(dialog = Dialog(source, showCategories = true)) }
    }
    // FOX <--

    fun showSourceDialog(source: AnimeSource) {
        mutableState.update { it.copy(dialog = Dialog(source)) }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    sealed interface Event {
        data object FailedFetchingSources : Event
    }

    data class Dialog(
        val source: AnimeSource,
        // FOX --> source categories
        val showCategories: Boolean = false,
        // FOX <--
    )

    @Immutable
    data class State(
        val dialog: Dialog? = null,
        val isLoading: Boolean = true,
        val items: ImmutableList<AnimeSourceUiModel> = persistentListOf(),
        // FOX --> source categories
        val categories: ImmutableList<String> = persistentListOf(),
        val selectedCategory: String = CATEGORY_ALL,
        // FOX <--
    ) {
        val isEmpty = items.isEmpty()
    }

    // FOX --> source categories
    companion object {
        const val CATEGORY_ALL = "\u0000all"
        const val CATEGORY_DEFAULT = "\u0000default"
    }
    // FOX <--
}
