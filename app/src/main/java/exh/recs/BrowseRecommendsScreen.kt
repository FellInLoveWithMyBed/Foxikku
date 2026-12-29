// FOX -->
// Per-source recommendations list, based on Komikku exh/recs/BrowseRecommendsScreen.kt.
package exh.recs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.InLibraryBadge
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.library.components.EntryComfortableGridItem
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import exh.recs.sources.NoResultsException
import exh.recs.sources.RECOMMENDS_SOURCE
import kotlinx.collections.immutable.persistentListOf
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_retry
import tachiyomi.i18n.internal_error
import tachiyomi.i18n.no_results_found
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class BrowseRecommendsScreen(
    private val mangaId: Long,
    private val sourceId: Long,
    private val recommendationSourceName: String,
) : Screen() {

    @Composable
    override fun Content() {
        if (!ifMangaSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val screenModel = rememberScreenModel {
            BrowseRecommendsScreenModel(mangaId, sourceId, recommendationSourceName)
        }
        val state by screenModel.state.collectAsState()
        val mangaList = screenModel.mangaPagerFlowFlow.collectAsLazyPagingItems()

        val recSource = state.recSource
        val title = if (recSource != null) {
            "${recSource.name} (${stringResource(recSource.category)})"
        } else {
            ""
        }

        val onClickItem = { manga: Manga ->
            if (manga.source == RECOMMENDS_SOURCE) {
                WebViewActivity.newIntent(context, manga.url, title = manga.title)
                    .let(context::startActivity)
            } else {
                navigator.push(MangaScreen(manga.id))
            }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = title,
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            // FOX --> a missing source or manga gets a message instead of a spinner that never stops
            if (recSource == null) {
                if (state.notFound) {
                    EmptyScreen(
                        stringRes = MR.strings.no_results_found,
                        modifier = Modifier.padding(paddingValues),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                }
            } else {
                // FOX --> zero results from the recommendation source arrive as LoadState.Error with
                // NoResultsException. Show the empty message for that case and a real error with a
                // retry for every other failure, instead of a title bar with an empty box.
                val refreshState = mangaList.loadState.refresh
                val noResults = refreshState is LoadState.Error && refreshState.error is NoResultsException
                if (mangaList.itemCount == 0 && (refreshState is LoadState.NotLoading || noResults)) {
                    EmptyScreen(
                        stringRes = MR.strings.no_results_found,
                        modifier = Modifier.padding(paddingValues),
                    )
                } else if (mangaList.itemCount == 0 && refreshState is LoadState.Error) {
                    EmptyScreen(
                        message = refreshState.error.message
                            ?: stringResource(MR.strings.internal_error),
                        modifier = Modifier.padding(paddingValues),
                        actions = persistentListOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.action_retry,
                                icon = Icons.Outlined.Refresh,
                                onClick = mangaList::refresh,
                            ),
                        ),
                    )
                } else {
                    // FOX <--
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(128.dp),
                        contentPadding = PaddingValues(MaterialTheme.padding.small),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                    ) {
                        items(count = mangaList.itemCount) { index ->
                            val item = mangaList[index]
                            if (item == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .align(Alignment.Center),
                                        strokeWidth = 2.dp,
                                    )
                                }
                            } else {
                                RecommendationGridItem(
                                    manga = item,
                                    onClick = { onClickItem(item) },
                                    onLongClick = { onClickItem(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationGridItem(
    manga: Manga,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    // FOX --> panorama cover, ported from Komikku/Anikku
    val usePanoramaCover by remember { Injekt.get<UiPreferences>().usePanoramaCoverFlow() }.collectAsState()
    // FOX <--
    EntryComfortableGridItem(
        isSelected = false,
        // FOX --> follow the panorama cover flow switch, not a fixed false
        usePanoramaCover = usePanoramaCover,
        // FOX <--
        coverRatio = remember { mutableFloatStateOf(1f) },
        title = manga.title,
        titleMaxLines = 3,
        coverData = manga.asMangaCover(),
        coverBadgeStart = {
            InLibraryBadge(enabled = manga.favorite)
        },
        coverAlpha = if (manga.favorite) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}
// FOX <--
