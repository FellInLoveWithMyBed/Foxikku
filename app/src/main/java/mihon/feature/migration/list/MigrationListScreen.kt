// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.feature.migration.list

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeSearchScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mihon.feature.migration.config.MigrationConfigScreenSheet
import mihon.feature.migration.list.model.MigratingAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.action_settings
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.mass_migration_copy_now
import tachiyomi.i18n.fox.mass_migration_dialog_copy_title
import tachiyomi.i18n.fox.mass_migration_dialog_skipped
import tachiyomi.i18n.fox.mass_migration_dialog_title
import tachiyomi.i18n.fox.mass_migration_exit_title
import tachiyomi.i18n.fox.mass_migration_latest_episode
import tachiyomi.i18n.fox.mass_migration_list_progress
import tachiyomi.i18n.fox.mass_migration_list_title
import tachiyomi.i18n.fox.mass_migration_migrate_now
import tachiyomi.i18n.fox.mass_migration_no_match
import tachiyomi.i18n.fox.mass_migration_search_manually
import tachiyomi.i18n.fox.mass_migration_searching
import tachiyomi.i18n.fox.mass_migration_skip
import tachiyomi.i18n.fox.mass_migration_stop
import tachiyomi.i18n.fox.mass_migration_type_mismatch
import tachiyomi.i18n.fox.mass_migration_unknown
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Screen that shows each anime with the match found on the new source,
 * and runs the migration for the entries the user confirms.
 */
class MigrationListScreen(
    private val animeIds: Collection<Long>,
    private val extraSearchQuery: String?,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { MigrationListScreenModel(animeIds, extraSearchQuery) }
        val state by screenModel.state.collectAsState()

        LaunchedEffect(screenModel) {
            screenModel.navigateBackEvent.collect {
                navigator.pop()
            }
        }

        MigrationListScreenContent(
            items = state.items,
            migrationComplete = state.migrationComplete,
            finishedCount = state.finishedCount,
            onItemClick = { navigator.push(AnimeScreen(it.id, true)) },
            onSearchManually = { navigator.push(MigrateAnimeSearchScreen(it.anime.id)) },
            onSkip = { screenModel.removeAnime(it) },
            onMigrate = { screenModel.migrateNow(animeId = it, replace = true) },
            onCopy = { screenModel.migrateNow(animeId = it, replace = false) },
            openMigrationDialog = screenModel::showMigrateDialog,
            onCancel = { screenModel.cancelAnime(it) },
            openOptionsDialog = screenModel::openOptionsDialog,
        )

        when (val dialog = state.dialog) {
            is MigrationListScreenModel.Dialog.Migrate -> {
                MigrationMangaDialog(
                    onDismissRequest = screenModel::dismissDialog,
                    copy = dialog.copy,
                    totalCount = dialog.totalCount,
                    skippedCount = dialog.skippedCount,
                    onMigrate = {
                        if (dialog.copy) {
                            screenModel.copyAnimeList()
                        } else {
                            screenModel.migrateAnimeList()
                        }
                    },
                )
            }

            is MigrationListScreenModel.Dialog.Progress -> {
                MigrationProgressDialog(
                    progress = dialog.progress,
                    exitMigration = screenModel::cancelMigrate,
                )
            }

            MigrationListScreenModel.Dialog.Exit -> {
                MigrationExitDialog(
                    onDismissRequest = screenModel::dismissDialog,
                    exitMigration = navigator::pop,
                )
            }

            MigrationListScreenModel.Dialog.Options -> {
                MigrationConfigScreenSheet(
                    preferences = screenModel.preferences,
                    onDismissRequest = screenModel::dismissDialog,
                    onStartMigration = { _ ->
                        screenModel.dismissDialog()
                        screenModel.updateOptions()
                    },
                    fullSettings = false,
                )
            }

            null -> Unit
        }

        // FOX fix: back during a migration must not open the exit dialog under the progress dialog.
        BackHandler(state.dialog !is MigrationListScreenModel.Dialog.Progress) {
            screenModel.showExitDialog()
        }
    }
}

@Composable
private fun MigrationListScreenContent(
    items: ImmutableList<MigratingAnime>,
    migrationComplete: Boolean,
    finishedCount: Int,
    onItemClick: (Anime) -> Unit,
    onSearchManually: (MigratingAnime) -> Unit,
    onSkip: (Long) -> Unit,
    onMigrate: (Long) -> Unit,
    onCopy: (Long) -> Unit,
    openMigrationDialog: (Boolean) -> Unit,
    onCancel: (Long) -> Unit,
    openOptionsDialog: () -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = if (items.isNotEmpty()) {
                    stringResource(FXMR.strings.mass_migration_list_progress, finishedCount, items.size)
                } else {
                    stringResource(FXMR.strings.mass_migration_list_title)
                },
                actions = {
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_settings),
                                icon = Icons.Outlined.Settings,
                                onClick = openOptionsDialog,
                            ),
                            AppBar.Action(
                                title = stringResource(FXMR.strings.mass_migration_copy_now),
                                icon = if (items.size == 1) Icons.Outlined.ContentCopy else Icons.Outlined.CopyAll,
                                onClick = { openMigrationDialog(true) },
                                enabled = migrationComplete,
                            ),
                            AppBar.Action(
                                title = stringResource(FXMR.strings.mass_migration_migrate_now),
                                icon = if (items.size == 1) Icons.Outlined.Done else Icons.Outlined.DoneAll,
                                onClick = { openMigrationDialog(false) },
                                enabled = migrationComplete,
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding(),
            ),
        ) {
            items(items, key = { it.anime.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MigrationListItem(
                        modifier = Modifier.weight(1f),
                        anime = item.anime,
                        source = item.source,
                        episodeCount = item.episodeCount,
                        latestEpisode = item.latestEpisode,
                        onClick = { onItemClick(item.anime) },
                    )

                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )

                    val result by item.searchResult.collectAsState()
                    MigrationListItemResult(
                        modifier = Modifier.weight(1f),
                        result = result,
                        onItemClick = onItemClick,
                    )

                    MigrationListItemAction(
                        result = result,
                        onSearchManually = { onSearchManually(item) },
                        onSkip = { onSkip(item.anime.id) },
                        onMigrate = { onMigrate(item.anime.id) },
                        onCopy = { onCopy(item.anime.id) },
                        onCancel = { onCancel(item.anime.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MigrationListItem(
    modifier: Modifier,
    anime: Anime,
    source: String,
    episodeCount: Int,
    latestEpisode: Double?,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = anime.title,
            overflow = TextOverflow.Ellipsis,
            maxLines = 2,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = source,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = episodeCount.toString(),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = stringResource(
                FXMR.strings.mass_migration_latest_episode,
                latestEpisode?.let(::formatEpisodeNumber) ?: stringResource(FXMR.strings.mass_migration_unknown),
            ),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun MigrationListItemResult(
    modifier: Modifier,
    result: MigratingAnime.SearchResult,
    onItemClick: (Anime) -> Unit,
) {
    Box(modifier) {
        when (result) {
            MigratingAnime.SearchResult.Searching -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(FXMR.strings.mass_migration_searching),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            MigratingAnime.SearchResult.NotFound -> {
                Text(
                    text = stringResource(FXMR.strings.mass_migration_no_match),
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            is MigratingAnime.SearchResult.MismatchedFetchType -> {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = result.anime.title,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 2,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.clickable { onItemClick(result.anime) },
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(FXMR.strings.mass_migration_type_mismatch),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            is MigratingAnime.SearchResult.Success -> {
                MigrationListItem(
                    modifier = Modifier.fillMaxWidth(),
                    anime = result.anime,
                    source = result.source,
                    episodeCount = result.episodeCount,
                    latestEpisode = result.latestEpisode,
                    onClick = { onItemClick(result.anime) },
                )
            }
        }
    }
}

@Composable
private fun MigrationListItemAction(
    result: MigratingAnime.SearchResult,
    onSearchManually: () -> Unit,
    onSkip: () -> Unit,
    onMigrate: () -> Unit,
    onCopy: () -> Unit,
    onCancel: () -> Unit,
) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    val closeMenu = { menuExpanded = false }
    Box {
        when (result) {
            MigratingAnime.SearchResult.Searching -> {
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                    )
                }
            }

            MigratingAnime.SearchResult.NotFound,
            is MigratingAnime.SearchResult.MismatchedFetchType,
            is MigratingAnime.SearchResult.Success,
            -> {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = null,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = closeMenu,
                    offset = DpOffset(8.dp, (-56).dp),
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(FXMR.strings.mass_migration_search_manually)) },
                        onClick = {
                            closeMenu()
                            onSearchManually()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(FXMR.strings.mass_migration_skip)) },
                        onClick = {
                            closeMenu()
                            onSkip()
                        },
                    )
                    if (result is MigratingAnime.SearchResult.Success) {
                        DropdownMenuItem(
                            text = { Text(stringResource(FXMR.strings.mass_migration_migrate_now)) },
                            onClick = {
                                closeMenu()
                                onMigrate()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(FXMR.strings.mass_migration_copy_now)) },
                            onClick = {
                                closeMenu()
                                onCopy()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MigrationExitDialog(
    onDismissRequest: () -> Unit,
    exitMigration: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(FXMR.strings.mass_migration_exit_title)) },
        confirmButton = {
            TextButton(onClick = exitMigration) {
                Text(text = stringResource(FXMR.strings.mass_migration_stop))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun MigrationMangaDialog(
    onDismissRequest: () -> Unit,
    copy: Boolean,
    totalCount: Int,
    skippedCount: Int,
    onMigrate: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = stringResource(
                    resource = if (copy) {
                        FXMR.strings.mass_migration_dialog_copy_title
                    } else {
                        FXMR.strings.mass_migration_dialog_title
                    },
                    totalCount,
                ),
            )
        },
        text = {
            if (skippedCount > 0) {
                Text(
                    text = stringResource(FXMR.strings.mass_migration_dialog_skipped, skippedCount),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onMigrate) {
                Text(
                    text = stringResource(
                        resource = if (copy) {
                            FXMR.strings.mass_migration_copy_now
                        } else {
                            FXMR.strings.mass_migration_migrate_now
                        },
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun MigrationProgressDialog(
    progress: Float,
    exitMigration: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {
            TextButton(onClick = exitMigration) {
                Text(text = stringResource(FXMR.strings.mass_migration_stop))
            }
        },
        text = {
            if (!progress.isNaN()) {
                val progressAnimated by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                    label = "migration_progress",
                )
                LinearProgressIndicator(
                    progress = { progressAnimated },
                )
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    )
}
// FOX <--
