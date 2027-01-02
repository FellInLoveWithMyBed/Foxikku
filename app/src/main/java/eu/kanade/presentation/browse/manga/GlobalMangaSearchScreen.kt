package eu.kanade.presentation.browse.manga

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
import eu.kanade.presentation.browse.globalSearchErrorMessage
import eu.kanade.presentation.browse.manga.components.BulkFavoriteMangaDialogs
import eu.kanade.presentation.browse.manga.components.GlobalMangaSearchCardRow
import eu.kanade.presentation.browse.manga.components.GlobalMangaSearchToolbar
import eu.kanade.presentation.components.BulkSelectionToolbar
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.manga.BulkFavoriteMangaScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchItemResult
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.global_search_no_results
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalMangaSearchScreen(
    state: MangaSearchScreenModel.State,
    // FOX --> bulk favourite, ported from Komikku
    bulkFavoriteScreenModel: BulkFavoriteMangaScreenModel,
    // FOX <--
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeSearchFilter: (MangaSourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (CatalogueSource) -> Unit,
    onRetrySource: (CatalogueSource) -> Unit = {},
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
) {
    // FOX --> bulk favourite, ported from Komikku
    val bulkState by bulkFavoriteScreenModel.state.collectAsState()
    BackHandler(enabled = bulkState.selectionMode) {
        bulkFavoriteScreenModel.toggleSelectionMode(false)
    }
    BulkFavoriteMangaDialogs(screenModel = bulkFavoriteScreenModel)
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
                GlobalMangaSearchToolbar(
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
            getManga = getManga,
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

// FOX --> the manga in the search results, used by select all and select inverse
private fun MangaSearchScreenModel.State.searchResults(): List<Manga> {
    return filteredItems.values
        .filterIsInstance<MangaSearchItemResult.Success>()
        .flatMap { it.result }
        .distinctBy { it.id }
}
// FOX <--

@Composable
internal fun GlobalSearchContent(
    items: Map<CatalogueSource, MangaSearchItemResult>,
    contentPadding: PaddingValues,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (CatalogueSource) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    onRetrySource: (CatalogueSource) -> Unit = {},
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
                        MangaSearchItemResult.Loading -> {
                            GlobalSearchLoadingResultItem()
                        }

                        is MangaSearchItemResult.Success -> {
                            GlobalMangaSearchCardRow(
                                titles = result.result,
                                getManga = getManga,
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                                selectionIds = selectionIds,
                            )
                        }

                        is MangaSearchItemResult.Error -> {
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
