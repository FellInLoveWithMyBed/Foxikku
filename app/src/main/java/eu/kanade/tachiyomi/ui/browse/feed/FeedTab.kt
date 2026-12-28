package eu.kanade.tachiyomi.ui.browse.feed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalHapticFeedback
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.stack.StackEvent
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.FeedAddDialog
import eu.kanade.presentation.browse.FeedAddSearchDialog
import eu.kanade.presentation.browse.FeedOrderScreen
import eu.kanade.presentation.browse.FeedScreen
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import tachiyomi.domain.source.manga.interactor.DeleteFeedSavedSearchById
import tachiyomi.domain.source.manga.interactor.GetRemoteManga
import tachiyomi.domain.source.manga.model.FeedSavedSearch
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_add
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.action_delete
import tachiyomi.i18n.action_ok
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.action_sort_feed
import tachiyomi.i18n.fox.feed
import tachiyomi.i18n.fox.feed_add
import tachiyomi.i18n.fox.feed_delete
import tachiyomi.i18n.fox.too_many_in_feed
import tachiyomi.i18n.internal_error
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun Screen.feedTab(
    screenModel: FeedScreenModel,
): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val state by screenModel.state.collectAsState()

    val showingFeedOrderScreen = rememberSaveable { mutableStateOf(false) }

    DisposableEffect(navigator.lastEvent) {
        if (navigator.lastEvent == StackEvent.Push) {
            screenModel.pushed = true
        } else if (!screenModel.pushed) {
            screenModel.init()
        }

        onDispose {
            if (navigator.lastEvent == StackEvent.Idle && screenModel.pushed) {
                screenModel.pushed = false
            }
        }
    }

    return TabContent(
        titleRes = FXMR.strings.feed,
        actions =
        if (showingFeedOrderScreen.value) {
            persistentListOf(
                AppBar.Action(
                    title = stringResource(FXMR.strings.action_sort_feed),
                    icon = Icons.Outlined.Close,
                    onClick = { showingFeedOrderScreen.value = false },
                ),
            )
        } else {
            persistentListOf(
                AppBar.Action(
                    title = stringResource(MR.strings.action_add),
                    icon = Icons.Outlined.Add,
                    onClick = {
                        screenModel.openAddDialog()
                    },
                ),
                AppBar.Action(
                    title = stringResource(FXMR.strings.action_sort_feed),
                    icon = Icons.Outlined.SwapVert,
                    onClick = { showingFeedOrderScreen.value = true },
                ),
            )
        },
        content = { contentPadding, snackbarHostState ->
            BackHandler(enabled = showingFeedOrderScreen.value) {
                if (showingFeedOrderScreen.value) showingFeedOrderScreen.value = false
            }
            Crossfade(
                targetState = showingFeedOrderScreen.value,
                label = "feed_order_crossfade",
            ) { showing ->
                if (showing) {
                    FeedOrderScreen(
                        state = state,
                        onClickDelete = screenModel::openDeleteDialog,
                        onChangeOrder = screenModel::changeOrder,
                    )
                } else {
                    FeedScreen(
                        state = state,
                        contentPadding = contentPadding,
                        onClickSavedSearch = { savedSearch, source ->
                            navigator.push(
                                BrowseMangaSourceScreen(
                                    source.id,
                                    listingQuery = null,
                                    // FOX --> open the source with this saved search applied
                                    savedSearchId = savedSearch.id,
                                    // FOX <--
                                ),
                            )
                        },
                        onClickSource = { source ->
                            navigator.push(
                                BrowseMangaSourceScreen(
                                    source.id,
                                    listingQuery = if (!source.supportsLatest) {
                                        GetRemoteManga.QUERY_POPULAR
                                    } else {
                                        GetRemoteManga.QUERY_LATEST
                                    },
                                ),
                            )
                        },
                        onLongClickFeed = screenModel::openActionsDialog,
                        onClickManga = { manga ->
                            navigator.push(MangaScreen(manga.id, true))
                        },
                        onLongClickManga = { },
                        selection = emptyList(),
                        onRefresh = screenModel::init,
                        getMangaState = { manga -> screenModel.getManga(initialManga = manga) },
                    )
                }
            }

            state.dialog?.let { dialog ->
                val onDismissRequest = screenModel::dismissDialog
                when (dialog) {
                    is FeedScreenModel.Dialog.AddFeed -> {
                        FeedAddDialog(
                            sources = dialog.options,
                            onDismiss = onDismissRequest,
                            onClickAdd = {
                                if (it != null) {
                                    screenModel.openAddSearchDialog(it)
                                }
                                onDismissRequest()
                            },
                        )
                    }

                    is FeedScreenModel.Dialog.AddFeedSearch -> {
                        FeedAddSearchDialog(
                            source = dialog.source,
                            savedSearches = dialog.options,
                            onDismiss = onDismissRequest,
                            onClickAdd = { source, savedSearch ->
                                screenModel.createFeed(source, savedSearch)
                                onDismissRequest()
                            },
                        )
                    }

                    is FeedScreenModel.Dialog.DeleteFeed -> {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = onDismissRequest,
                            title = { androidx.compose.material3.Text(stringResource(FXMR.strings.feed_delete)) },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    screenModel.deleteFeed(dialog.feed)
                                    onDismissRequest()
                                }) { androidx.compose.material3.Text(stringResource(MR.strings.action_ok)) }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = onDismissRequest) {
                                    androidx.compose.material3.Text(stringResource(MR.strings.action_cancel))
                                }
                            },
                        )
                    }

                    is FeedScreenModel.Dialog.FeedActions -> {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = onDismissRequest,
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    screenModel.openDeleteDialog(dialog.feedItem.feed)
                                    onDismissRequest()
                                }) {
                                    androidx.compose.material3.Text(stringResource(MR.strings.action_delete))
                                }
                            },
                            title = { androidx.compose.material3.Text(dialog.feedItem.title) },
                            text = { androidx.compose.material3.Text(stringResource(FXMR.strings.feed_delete)) },
                        )
                    }
                }
            }

            val internalErrString = stringResource(MR.strings.internal_error)
            val tooManyFeedsString = stringResource(FXMR.strings.too_many_in_feed)
            LaunchedEffect(Unit) {
                screenModel.events.collectLatest { event ->
                    when (event) {
                        FeedScreenModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }

                        FeedScreenModel.Event.TooManyFeeds -> {
                            launch { snackbarHostState.showSnackbar(tooManyFeedsString) }
                        }
                    }
                }
            }
        },
    )
}
