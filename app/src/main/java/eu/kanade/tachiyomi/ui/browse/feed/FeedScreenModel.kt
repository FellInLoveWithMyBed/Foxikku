@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.util.fastAny
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.FeedItemUI
import eu.kanade.tachiyomi.data.source.manga.SavedSearchFilters
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.source.manga.model.FeedSavedSearch
import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.Executors
import tachiyomi.domain.entries.manga.model.Manga as DomainManga
import tachiyomi.domain.source.manga.interactor.CountFeedSavedSearchGlobal as CountFeedSavedSearchGlobalManga
import tachiyomi.domain.source.manga.interactor.DeleteFeedSavedSearchById as DeleteFeedSavedSearchByIdManga
import tachiyomi.domain.source.manga.interactor.GetFeedSavedSearchGlobal as GetFeedSavedSearchGlobalManga
import tachiyomi.domain.source.manga.interactor.GetSavedSearchBySourceId as GetSavedSearchBySourceIdManga
import tachiyomi.domain.source.manga.interactor.GetSavedSearchGlobalFeed as GetSavedSearchGlobalFeedManga
import tachiyomi.domain.source.manga.interactor.InsertFeedSavedSearch as InsertFeedSavedSearchManga
import tachiyomi.domain.source.manga.interactor.ReorderFeed as ReorderFeedManga

open class FeedScreenModel(
    val sourceManager: MangaSourceManager = Injekt.get(),
    val sourcePreferences: SourcePreferences = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    getFeedSavedSearchGlobal: GetFeedSavedSearchGlobalManga = Injekt.get(),
    private val getSavedSearchGlobalFeed: GetSavedSearchGlobalFeedManga = Injekt.get(),
    private val countFeedSavedSearchGlobal: CountFeedSavedSearchGlobalManga = Injekt.get(),
    private val getSavedSearchBySourceId: GetSavedSearchBySourceIdManga = Injekt.get(),
    private val insertFeedSavedSearch: InsertFeedSavedSearchManga = Injekt.get(),
    private val deleteFeedSavedSearchById: DeleteFeedSavedSearchByIdManga = Injekt.get(),
    private val reorderFeed: ReorderFeedManga = Injekt.get(),
) : StateScreenModel<FeedScreenState>(FeedScreenState()) {

    private val _events = Channel<Event>(Int.MAX_VALUE)
    val events = _events.receiveAsFlow()

    private val coroutineDispatcher = Executors.newFixedThreadPool(1).asCoroutineDispatcher()
    var pushed: Boolean = false

    init {
        getFeedSavedSearchGlobal.subscribe()
            .distinctUntilChanged()
            .onEach {
                sourceManager.isInitialized.first { it }
                val items = getSourcesToGetFeed(it).map { (feed, savedSearch) ->
                    createCatalogueSearchItem(
                        feed = feed,
                        savedSearch = savedSearch,
                        source = sourceManager.get(feed.source) as? CatalogueSource,
                        results = null,
                    )
                }
                mutableState.update { state ->
                    state.copy(
                        items = items.toImmutableList(),
                    )
                }
                getFeed(items)
            }
            .catch {
                // FOX --> leave the loading state, so an error does not show a spinner forever
                mutableState.update { state -> state.copy(items = state.items ?: persistentListOf()) }
                // FOX <--
                _events.send(Event.FailedFetchingSources)
            }
            .launchIn(screenModelScope)
    }

    fun init() {
        pushed = false
        screenModelScope.launchIO {
            val newItems = state.value.items?.map { it.copy(results = null, error = null) } ?: return@launchIO
            mutableState.update { state ->
                state.copy(
                    items = newItems.toImmutableList(),
                )
            }
            getFeed(newItems)
        }
    }

    fun openAddDialog() {
        screenModelScope.launchIO {
            if (hasTooManyFeeds()) {
                _events.send(Event.TooManyFeeds)
                return@launchIO
            }
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.AddFeed(getEnabledSources()),
                )
            }
        }
    }

    fun openAddSearchDialog(source: CatalogueSource) {
        screenModelScope.launchIO {
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.AddFeedSearch(
                        source,
                        (
                            persistentListOf(null) +
                                getSourceSavedSearches(source.id)
                            ).toImmutableList(),
                    ),
                )
            }
        }
    }

    fun openDeleteDialog(feed: FeedSavedSearch) {
        screenModelScope.launchIO {
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.DeleteFeed(feed),
                )
            }
        }
    }

    fun openActionsDialog(
        feed: FeedItemUI,
    ) {
        screenModelScope.launchIO {
            mutableState.update { state ->
                state.copy(
                    dialog = Dialog.FeedActions(
                        feedItem = feed,
                    ),
                )
            }
        }
    }

    private suspend fun hasTooManyFeeds(): Boolean {
        // FOX --> MaxFeedItems feeds are allowed, block only the next one
        return isFeedLimitReached(countFeedSavedSearchGlobal.await())
        // FOX <--
    }

    private fun getEnabledSources(): ImmutableList<CatalogueSource> {
        val languages = sourcePreferences.enabledLanguages().get()
        val pinnedSources = sourcePreferences.pinnedMangaSources().get()
        val disabledSources = sourcePreferences.disabledMangaSources().get()
            .mapNotNull { it.toLongOrNull() }

        val list = sourceManager.getCatalogueSources()
            .filter { it.lang in languages }
            .filterNot { it.id in disabledSources }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { "(${it.lang}) ${it.name}" })

        return list.sortedBy { it.id.toString() !in pinnedSources }.toImmutableList()
    }

    private suspend fun getSourceSavedSearches(sourceId: Long): ImmutableList<SavedSearch> {
        return getSavedSearchBySourceId.await(sourceId).toImmutableList()
    }

    fun createFeed(source: CatalogueSource, savedSearch: SavedSearch?) {
        screenModelScope.launchNonCancellable {
            insertFeedSavedSearch.await(
                FeedSavedSearch(
                    id = -1,
                    source = source.id,
                    savedSearch = savedSearch?.id,
                    global = true,
                    feedOrder = 0,
                ),
            )
        }
    }

    fun deleteFeed(feed: FeedSavedSearch) {
        screenModelScope.launchNonCancellable {
            deleteFeedSavedSearchById.await(feed.id)
        }
    }

    fun changeOrder(feed: FeedSavedSearch, newIndex: Int) {
        screenModelScope.launch {
            reorderFeed.changeOrder(feed, newIndex)
        }
    }

    private suspend fun getSourcesToGetFeed(
        feedSavedSearch: List<FeedSavedSearch>,
    ): List<Pair<FeedSavedSearch, SavedSearch?>> {
        val savedSearches = getSavedSearchGlobalFeed.await()
            .associateBy { it.id }
        return feedSavedSearch
            .map { it to savedSearches[it.savedSearch] }
    }

    private fun createCatalogueSearchItem(
        feed: FeedSavedSearch,
        savedSearch: SavedSearch?,
        source: CatalogueSource?,
        @Suppress("SameParameterValue") results: List<DomainManga>?,
    ): FeedItemUI {
        return FeedItemUI(
            feed,
            savedSearch,
            source,
            savedSearch?.name ?: (source?.name ?: feed.source.toString()),
            if (savedSearch != null) {
                source?.name ?: feed.source.toString()
            } else {
                LocaleHelper.getLocalizedDisplayName(source?.lang)
            },
            results,
        )
    }

    private fun getFeed(feedSavedSearch: List<FeedItemUI>) {
        screenModelScope.launch {
            feedSavedSearch.map { itemUI ->
                async {
                    // FOX --> keep a real error apart from an empty or "no results" feed
                    val fetch = withContext(coroutineDispatcher) {
                        fetchFeed {
                            val source = itemUI.source ?: return@fetchFeed emptyList()
                            val page = if (itemUI.savedSearch == null) {
                                if (source.supportsLatest) {
                                    source.getLatestUpdates(1)
                                } else {
                                    source.getPopularManga(1)
                                }
                            } else {
                                source.getSearchManga(
                                    1,
                                    itemUI.savedSearch.query.orEmpty(),
                                    getFilterList(itemUI.savedSearch, source),
                                )
                            }
                            page.mangas
                        }
                    }

                    val result = withIOContext {
                        itemUI.copy(
                            results = fetch.mangas
                                .map { it.toDomainManga(itemUI.source!!.id) }
                                .distinctBy { it.url },
                            error = fetch.error,
                        )
                    }
                    // FOX <--

                    mutableState.update { state ->
                        state.copy(
                            items = state.items?.map { if (it.feed.id == result.feed.id) result else it }
                                ?.toImmutableList(),
                        )
                    }
                }
            }.awaitAll()
        }
    }

    // FOX --> restore the filters saved with the search
    private fun getFilterList(savedSearch: SavedSearch, source: CatalogueSource): FilterList {
        return SavedSearchFilters.decode(savedSearch.filtersJson) { source.getFilterList() }
    }
    // FOX <--

    @Composable
    fun getManga(initialManga: DomainManga): State<DomainManga> {
        return produceState(initialValue = initialManga) {
            getManga.subscribe(initialManga.url, initialManga.source)
                .collectLatest { manga ->
                    if (manga == null) return@collectLatest
                    value = manga
                }
        }
    }
    override fun onDispose() {
        super.onDispose()
        coroutineDispatcher.close()
    }

    fun showDialog(dialog: Dialog) {
        if (!state.value.isLoading) {
            mutableState.update {
                it.copy(dialog = dialog)
            }
        }
    }

    fun dismissDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    sealed class Dialog {
        data class AddFeed(val options: ImmutableList<CatalogueSource>) : Dialog()
        data class AddFeedSearch(val source: CatalogueSource, val options: ImmutableList<SavedSearch?>) : Dialog()
        data class DeleteFeed(val feed: FeedSavedSearch) : Dialog()

        data class FeedActions(
            val feedItem: FeedItemUI,
        ) : Dialog()
    }

    sealed class Event {
        data object FailedFetchingSources : Event()
        data object TooManyFeeds : Event()
    }
}

data class FeedScreenState(
    val dialog: FeedScreenModel.Dialog? = null,
    val items: ImmutableList<FeedItemUI>? = null,
) {
    val isLoading
        get() = items == null

    val isEmpty
        get() = items.isNullOrEmpty()

    val isLoadingItems
        get() = items?.fastAny { it.results == null } != false
}

const val MaxFeedItems = 20

// FOX --> the limit is reached at 20 feeds, not above it
internal fun isFeedLimitReached(count: Long): Boolean = count >= MaxFeedItems
// FOX <--
