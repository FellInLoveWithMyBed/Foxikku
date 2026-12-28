package eu.kanade.tachiyomi.ui.browse.manga.source.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.presentation.browse.RemoveEntryDialog
import eu.kanade.presentation.browse.SavedSearchCreateDialog
import eu.kanade.presentation.browse.SavedSearchDeleteDialog
import eu.kanade.presentation.browse.manga.BrowseSourceContent
import eu.kanade.presentation.browse.manga.MissingSourceScreen
import eu.kanade.presentation.browse.manga.components.BrowseMangaSourceToolbar
import eu.kanade.presentation.browse.manga.components.BulkFavoriteMangaDialogs
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.BulkSelectionToolbar
import eu.kanade.presentation.entries.manga.DuplicateMangaDialog
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.core.common.Constants
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.manga.BulkFavoriteMangaScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaSourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreenModel.Listing
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_filter
import tachiyomi.i18n.latest
import tachiyomi.i18n.popular
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.entries.manga.LocalMangaSource

data class BrowseMangaSourceScreen(
    val sourceId: Long,
    private val listingQuery: String?,
    // FOX --> saved search to apply when the screen opens (Feed saved search click)
    private val savedSearchId: Long? = null,
    // FOX <--
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifMangaSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val screenModel = rememberScreenModel {
            BrowseMangaSourceScreenModel(sourceId, listingQuery, savedSearchId = savedSearchId)
        }
        val state by screenModel.state.collectAsState()
        // FOX --> bulk favourite, ported from Komikku
        val bulkFavoriteScreenModel = rememberScreenModel { BulkFavoriteMangaScreenModel() }
        val bulkFavoriteState by bulkFavoriteScreenModel.state.collectAsState()
        // FOX <--

        val navigator = LocalNavigator.currentOrThrow
        val navigateUp: () -> Unit = {
            when {
                !state.isUserQuery && state.toolbarQuery != null -> screenModel.setToolbarQuery(
                    null,
                )

                else -> navigator.pop()
            }
        }

        if (screenModel.source is StubMangaSource) {
            MissingSourceScreen(
                source = screenModel.source,
                navigateUp = navigateUp,
            )
            return
        }

        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val uriHandler = LocalUriHandler.current
        val snackbarHostState = remember { SnackbarHostState() }

        val onHelpClick = { uriHandler.openUri(LocalMangaSource.HELP_URL) }
        val onWebViewClick = f@{
            val source = screenModel.source as? HttpSource ?: return@f
            navigator.push(
                WebViewScreen(
                    url = source.baseUrl,
                    initialTitle = source.name,
                    sourceId = source.id,
                ),
            )
        }

        LaunchedEffect(screenModel.source) {
            assistUrl = (screenModel.source as? HttpSource)?.baseUrl
        }

        var topBarHeight by remember { mutableIntStateOf(0) }
        // FOX --> bulk favourite, ported from Komikku
        val mangaList = screenModel.mangaPagerFlowFlow.collectAsLazyPagingItems()
        // The screen model records the loaded manga, so select all does not read the list snapshot.
        val loadedManga by screenModel.loadedManga.collectAsState()
        // FOX <--
        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .onSizeChanged { topBarHeight = it.height },
                ) {
                    // FOX --> bulk favourite, ported from Komikku
                    if (bulkFavoriteState.selectionMode) {
                        BulkSelectionToolbar(
                            selectedCount = bulkFavoriteState.selection.size,
                            isRunning = bulkFavoriteState.isRunning,
                            onClickClearSelection = { bulkFavoriteScreenModel.toggleSelectionMode(false) },
                            onChangeCategoryClick = { bulkFavoriteScreenModel.addFavorite() },
                            // FOX --> select all and select inverse, like Komikku
                            onSelectAll = { bulkFavoriteScreenModel.selectAll(loadedManga) },
                            onReverseSelection = { bulkFavoriteScreenModel.reverseSelection(loadedManga) },
                            // FOX <--
                        )
                    } else {
                        // FOX <--
                        BrowseMangaSourceToolbar(
                            searchQuery = state.toolbarQuery,
                            onSearchQueryChange = screenModel::setToolbarQuery,
                            source = screenModel.source,
                            displayMode = screenModel.displayMode,
                            onDisplayModeChange = { screenModel.displayMode = it },
                            navigateUp = navigateUp,
                            onWebViewClick = onWebViewClick,
                            onHelpClick = onHelpClick,
                            onSettingsClick = { navigator.push(MangaSourcePreferencesScreen(sourceId)) },
                            onSearch = screenModel::search,
                            // FOX --> bulk favourite, ported from Komikku
                            onBulkSelectClick = { bulkFavoriteScreenModel.toggleSelectionMode(true) },
                            // FOX <--
                        )
                    }

                    // FOX --> hide the filter chips while the user picks manga
                    if (!bulkFavoriteState.selectionMode) {
                        // FOX <--
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = MaterialTheme.padding.small),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        ) {
                            FilterChip(
                                selected = state.listing == Listing.Popular,
                                onClick = {
                                    screenModel.resetFilters()
                                    screenModel.setListing(Listing.Popular)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Favorite,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(FilterChipDefaults.IconSize),
                                    )
                                },
                                label = {
                                    Text(text = stringResource(MR.strings.popular))
                                },
                            )
                            if ((screenModel.source as CatalogueSource).supportsLatest) {
                                FilterChip(
                                    selected = state.listing == Listing.Latest,
                                    onClick = {
                                        screenModel.resetFilters()
                                        screenModel.setListing(Listing.Latest)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.NewReleases,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(FilterChipDefaults.IconSize),
                                        )
                                    },
                                    label = {
                                        Text(text = stringResource(MR.strings.latest))
                                    },
                                )
                            }
                            if (state.filters.isNotEmpty()) {
                                FilterChip(
                                    selected = state.listing is Listing.Search,
                                    onClick = screenModel::openFilterSheet,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.FilterList,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(FilterChipDefaults.IconSize),
                                        )
                                    },
                                    label = {
                                        Text(text = stringResource(MR.strings.action_filter))
                                    },
                                )
                            }
                            // FOX --> saved searches, ported from Anikku
                            state.savedSearches.forEach { savedSearch ->
                                val onClickSavedSearch = { screenModel.onSavedSearch(savedSearch) { _ -> } }
                                Box {
                                    FilterChip(
                                        selected = state.listing is Listing.Search &&
                                            (state.listing as Listing.Search).savedSearchId == savedSearch.id,
                                        onClick = onClickSavedSearch,
                                        label = { Text(text = savedSearch.name) },
                                    )
                                    // FOX --> the chip's own clickable eats the press before a long-press
                                    // detector on the chip starts, so a clear box over the chip takes both
                                    // the tap and the long press (delete dialog). Its own semantics are
                                    // cleared, so screen readers use the chip node and not a second
                                    // unlabeled clickable
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(FilterChipDefaults.shape)
                                            .clearAndSetSemantics {}
                                            .combinedClickable(
                                                onClick = onClickSavedSearch,
                                                onLongClick = { screenModel.onSavedSearchPress(savedSearch) },
                                            ),
                                    )
                                    // FOX <--
                                }
                            }
                            // FOX <--
                        }
                    }
                    // FOX <--

                    HorizontalDivider()
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { paddingValues ->
            BrowseSourceContent(
                source = screenModel.source,
                mangaList = mangaList,
                columns = screenModel.getColumnsPreference(LocalConfiguration.current.orientation),
                entries = screenModel.getColumnsPreferenceForCurrentOrientation(LocalConfiguration.current.orientation),
                topBarHeight = topBarHeight,
                displayMode = screenModel.displayMode,
                snackbarHostState = snackbarHostState,
                contentPadding = paddingValues,
                onWebViewClick = onWebViewClick,
                onHelpClick = { uriHandler.openUri(Constants.URL_HELP) },
                onLocalSourceHelpClick = onHelpClick,
                // FOX --> bulk favourite, ported from Komikku
                selectionIds = bulkFavoriteState.selection.map { it.id }.toSet(),
                // FOX <--
                onMangaClick = { manga ->
                    // FOX --> bulk favourite, ported from Komikku
                    if (bulkFavoriteState.selectionMode) {
                        bulkFavoriteScreenModel.toggleSelection(manga)
                    } else {
                        navigator.push((MangaScreen(manga.id, true)))
                    }
                    // FOX <--
                },
                onMangaLongClick = { manga ->
                    // FOX --> bulk favourite, ported from Komikku
                    if (bulkFavoriteState.selectionMode) {
                        bulkFavoriteScreenModel.toggleSelection(manga)
                    } else {
                        scope.launchIO {
                            val duplicateManga = screenModel.getDuplicateLibraryManga(manga)
                            when {
                                manga.favorite -> screenModel.setDialog(
                                    BrowseMangaSourceScreenModel.Dialog.RemoveManga(manga),
                                )

                                duplicateManga != null -> screenModel.setDialog(
                                    BrowseMangaSourceScreenModel.Dialog.AddDuplicateManga(
                                        manga,
                                        duplicateManga,
                                    ),
                                )

                                else -> screenModel.addFavorite(manga)
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    // FOX <--
                },
            )
        }

        // FOX --> bulk favourite, ported from Komikku
        BackHandler(enabled = bulkFavoriteState.selectionMode) {
            bulkFavoriteScreenModel.toggleSelectionMode(false)
        }
        BulkFavoriteMangaDialogs(screenModel = bulkFavoriteScreenModel)
        // FOX <--

        val onDismissRequest = { screenModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is BrowseMangaSourceScreenModel.Dialog.Filter -> {
                SourceFilterMangaDialog(
                    onDismissRequest = onDismissRequest,
                    filters = state.filters,
                    onReset = screenModel::resetFilters,
                    onFilter = { screenModel.search(filters = state.filters) },
                    onUpdate = screenModel::setFilters,
                    // FOX --> saved searches, ported from Anikku
                    onSave = screenModel::onSaveSearch,
                    // FOX <--
                )
            }

            is BrowseMangaSourceScreenModel.Dialog.AddDuplicateManga -> {
                DuplicateMangaDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.addFavorite(dialog.manga) },
                    onOpenManga = { navigator.push(MangaScreen(dialog.duplicate.id)) },
                    onMigrate = {
                        screenModel.setDialog(
                            BrowseMangaSourceScreenModel.Dialog.Migrate(dialog.manga, dialog.duplicate),
                        )
                    },
                )
            }

            is BrowseMangaSourceScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    oldManga = dialog.oldManga,
                    newManga = dialog.newManga,
                    screenModel = MigrateMangaDialogScreenModel(),
                    onDismissRequest = onDismissRequest,
                    onClickTitle = { navigator.push(MangaScreen(dialog.oldManga.id)) },
                    onPopScreen = {
                        onDismissRequest()
                    },
                )
            }

            is BrowseMangaSourceScreenModel.Dialog.RemoveManga -> {
                RemoveEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.changeMangaFavorite(dialog.manga)
                    },
                    entryToRemove = dialog.manga.title,
                )
            }

            // FOX --> saved searches, ported from Anikku
            is BrowseMangaSourceScreenModel.Dialog.CreateSavedSearch -> {
                SavedSearchCreateDialog(
                    onDismissRequest = onDismissRequest,
                    currentSavedSearches = dialog.currentSavedSearches,
                    saveSearch = screenModel::saveSearch,
                )
            }

            is BrowseMangaSourceScreenModel.Dialog.DeleteSavedSearch -> {
                SavedSearchDeleteDialog(
                    onDismissRequest = onDismissRequest,
                    name = dialog.name,
                    deleteSavedSearch = { screenModel.deleteSearch(dialog.idToDelete) },
                )
            }

            // FOX <--

            is BrowseMangaSourceScreenModel.Dialog.ChangeMangaCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        navigator.push(CategoriesTab)
                        CategoriesTab.showMangaCategory()
                    },
                    onConfirm = { include, _ ->
                        screenModel.changeMangaFavorite(dialog.manga)
                        screenModel.moveMangaToCategories(dialog.manga, include)
                    },
                )
            }

            else -> {}
        }

        LaunchedEffect(Unit) {
            queryEvent.receiveAsFlow()
                .collectLatest {
                    when (it) {
                        is SearchType.Genre -> screenModel.searchGenre(it.txt)
                        is SearchType.Text -> screenModel.search(it.txt)
                    }
                }
        }
    }

    suspend fun search(query: String) = queryEvent.send(SearchType.Text(query))
    suspend fun searchGenre(name: String) = queryEvent.send(SearchType.Genre(name))

    companion object {
        private val queryEvent = Channel<SearchType>()
    }

    sealed class SearchType(val txt: String) {
        class Text(txt: String) : SearchType(txt)
        class Genre(txt: String) : SearchType(txt)
    }
}
