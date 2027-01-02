package eu.kanade.presentation.browse.anime

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import eu.kanade.presentation.browse.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.GlobalSearchResultItem
import eu.kanade.presentation.browse.anime.components.BulkFavoriteAnimeDialogs
import eu.kanade.presentation.browse.anime.components.GlobalAnimeSearchCardRow
import eu.kanade.presentation.browse.anime.components.GlobalAnimeSearchToolbar
import eu.kanade.presentation.browse.globalSearchErrorMessage
import eu.kanade.presentation.components.BulkSelectionToolbar
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.ui.browse.anime.BulkFavoriteAnimeScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSearchItemResult
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSearchScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.global_search_no_results
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalAnimeSearchScreen(
    state: AnimeSearchScreenModel.State,
    // FOX --> bulk favourite, ported from Komikku
    bulkFavoriteScreenModel: BulkFavoriteAnimeScreenModel,
    // FOX <--
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeSearchFilter: (AnimeSourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    getAnime: @Composable (Anime) -> State<Anime>,
    onClickSource: (AnimeSource) -> Unit,
    onRetrySource: (AnimeSource) -> Unit = {},
    onClickItem: (Anime) -> Unit,
    onLongClickItem: (Anime) -> Unit,
) {
    // FOX --> bulk favourite, ported from Komikku
    val bulkState by bulkFavoriteScreenModel.state.collectAsState()
    BackHandler(enabled = bulkState.selectionMode) {
        bulkFavoriteScreenModel.toggleSelectionMode(false)
    }
    BulkFavoriteAnimeDialogs(screenModel = bulkFavoriteScreenModel)
    // FOX <--

    Scaffold(
        topBar = { scrollBehavior ->
            // FOX --> bulk favourite, ported from Komikku
            if (bulkState.selectionMode) {
                BulkSelectionToolbar(
                    selectedCount = bulkState.selection.size,
                    isRunning = bulkState.isRunning,
                    onClickClearSelection = { bulkFavoriteScreenModel.toggleSelectionMode(false) },
                    onChangeCategoryClick = { bulkFavoriteScreenModel.addFavorite() },
                    // FOX --> select all and select inverse, like Komikku
                    onSelectAll = {
                        bulkFavoriteScreenModel.selectAll(state.searchResults())
                    },
                    onReverseSelection = {
                        bulkFavoriteScreenModel.reverseSelection(state.searchResults())
                    },
                    // FOX <--
                )
            } else {
                // FOX <--
                GlobalAnimeSearchToolbar(
                    searchQuery = state.searchQuery,
                    progress = state.progress,
                    total = state.total,
                    navigateUp = navigateUp,
                    onChangeSearchQuery = onChangeSearchQuery,
                    onSearch = onSearch,
                    sourceFilter = state.sourceFilter,
                    onChangeSearchFilter = onChangeSearchFilter,
                    onlyShowHasResults = state.onlyShowHasResults,
                    onToggleResults = onToggleResults,
                    scrollBehavior = scrollBehavior,
                    // FOX --> bulk favourite, ported from Komikku
                    onBulkSelectClick = { bulkFavoriteScreenModel.toggleSelectionMode(true) },
                    // FOX <--
                )
            }
        },
    ) { paddingValues ->
        GlobalSearchContent(
            items = state.filteredItems,
            contentPadding = paddingValues,
            getAnime = getAnime,
            onClickSource = onClickSource,
            onRetrySource = onRetrySource,
            onClickItem = onClickItem,
            onLongClickItem = onLongClickItem,
            // FOX --> bulk favourite, ported from Komikku
            selectionIds = bulkState.selection.map { it.id }.toSet(),
            // FOX <--
        )
    }
}

// FOX --> the anime in the search results, used by select all and select inverse
private fun AnimeSearchScreenModel.State.searchResults(): List<Anime> {
    return filteredItems.values
        .filterIsInstance<AnimeSearchItemResult.Success>()
        .flatMap { it.result }
        .distinctBy { it.id }
}
// FOX <--

@Composable
internal fun GlobalSearchContent(
    items: Map<AnimeSource, AnimeSearchItemResult>,
    contentPadding: PaddingValues,
    getAnime: @Composable (Anime) -> State<Anime>,
    onClickSource: (AnimeSource) -> Unit,
    onClickItem: (Anime) -> Unit,
    onLongClickItem: (Anime) -> Unit,
    onRetrySource: (AnimeSource) -> Unit = {},
    fromSourceId: Long? = null,
    // FOX --> bulk favourite, ported from Komikku
    selectionIds: Set<Long> = emptySet(),
    // FOX <--
) {
    LazyColumn(
        contentPadding = contentPadding,
    ) {
        items.forEach { (source, result) ->
            item(key = source.id) {
                GlobalSearchResultItem(
                    title = fromSourceId?.let {
                        "▶ ${source.name}".takeIf { source.id == fromSourceId }
                    } ?: source.name,
                    subtitle = LocaleHelper.getLocalizedDisplayName(source.lang),
                    onClick = { onClickSource(source) },
                    modifier = Modifier.animateItem(),
                ) {
                    when (result) {
                        AnimeSearchItemResult.Loading -> {
                            GlobalSearchLoadingResultItem()
                        }

                        is AnimeSearchItemResult.Success -> {
                            GlobalAnimeSearchCardRow(
                                titles = result.result,
                                getAnime = getAnime,
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                                selectionIds = selectionIds,
                            )
                        }

                        is AnimeSearchItemResult.Error -> {
                            GlobalSearchErrorResultItem(
                                message = globalSearchErrorMessage(
                                    result.throwable,
                                    stringResource(FXMR.strings.global_search_no_results),
                                ),
                                onRetry = { onRetrySource(source) },
                            )
                        }
                    }
                }
            }
        }
    }
}
