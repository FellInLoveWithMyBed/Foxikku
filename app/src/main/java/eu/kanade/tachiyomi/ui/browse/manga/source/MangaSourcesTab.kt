package eu.kanade.tachiyomi.ui.browse.manga.source

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.SourceCategoryDialog
import eu.kanade.presentation.browse.manga.MangaSourceOptionsDialog
import eu.kanade.presentation.browse.manga.MangaSourcesScreen
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen
import eu.kanade.tachiyomi.ui.category.sources.SourceCategoryScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_edit_categories
import tachiyomi.i18n.action_filter
import tachiyomi.i18n.action_global_search
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.label_manga_sources
import tachiyomi.i18n.internal_error
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun Screen.mangaSourcesTab(): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = rememberScreenModel { MangaSourcesScreenModel() }
    val state by screenModel.state.collectAsState()

    return TabContent(
        titleRes = AYMR.strings.label_manga_sources,
        actions = persistentListOf(
            AppBar.Action(
                title = stringResource(MR.strings.action_global_search),
                icon = Icons.Outlined.TravelExplore,
                onClick = { navigator.push(GlobalMangaSearchScreen()) },
            ),
            AppBar.Action(
                title = stringResource(MR.strings.action_filter),
                icon = Icons.Outlined.FilterList,
                onClick = { navigator.push(MangaSourcesFilterScreen()) },
            ),
            // FOX --> source categories
            AppBar.Action(
                title = stringResource(MR.strings.action_edit_categories),
                icon = Icons.Outlined.Edit,
                onClick = { navigator.push(SourceCategoryScreen(isAnime = false)) },
            ),
            // FOX <--
        ),
        content = { contentPadding, snackbarHostState ->
            MangaSourcesScreen(
                state = state,
                contentPadding = contentPadding,
                onClickItem = { source, listing ->
                    navigator.push(BrowseMangaSourceScreen(source.id, listing.query))
                },
                onClickPin = screenModel::togglePin,
                onLongClickItem = screenModel::showSourceDialog,
                // FOX --> source categories
                onSelectCategory = screenModel::selectCategory,
                // FOX <--
            )

            state.dialog?.let { dialog ->
                val source = dialog.source
                // FOX --> source categories
                if (dialog.showCategories) {
                    SourceCategoryDialog(
                        sourceName = source.visualName,
                        currentCategory = source.category,
                        categories = state.categories,
                        onSelect = { screenModel.updateSourceCategory(source, it) },
                        onDismissRequest = screenModel::closeDialog,
                    )
                    return@let
                }
                // FOX <--
                MangaSourceOptionsDialog(
                    source = source,
                    onClickPin = {
                        screenModel.togglePin(source)
                        screenModel.closeDialog()
                    },
                    onClickDisable = {
                        screenModel.toggleSource(source)
                        screenModel.closeDialog()
                    },
                    onClickToggleDataSaver = {
                        screenModel.toggleExcludeFromMangaDataSaver(source)
                        screenModel.closeDialog()
                    }.takeIf { state.dataSaverEnabled },
                    // FOX --> source categories
                    onClickSetCategories = {
                        screenModel.showSourceCategoryDialog(source)
                    }.takeIf { state.categories.isNotEmpty() },
                    // FOX <--
                    onDismiss = screenModel::closeDialog,
                )
            }

            val internalErrString = stringResource(MR.strings.internal_error)
            LaunchedEffect(Unit) {
                screenModel.events.collectLatest { event ->
                    when (event) {
                        MangaSourcesScreenModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                    }
                }
            }
        },
    )
}
