// FOX -->
// Update error list, ported from Komikku. It shows the anime whose last update failed, with the
// reason for each one. Tap an anime to open it, or delete the rows you do not need.
package eu.kanade.tachiyomi.ui.updates.anime

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.library.anime.AnimeUpdateError
import eu.kanade.tachiyomi.data.library.anime.AnimeUpdateErrorStore
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeSearchScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

class AnimeUpdateErrorScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        LaunchedEffect(Unit) {
            AnimeUpdateErrorStore.load(context)
        }
        val errors by AnimeUpdateErrorStore.errors.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.channel_errors),
                    navigateUp = navigator::pop,
                    actions = {
                        if (errors.isNotEmpty()) {
                            AppBarActions(
                                persistentListOf(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_delete),
                                        icon = Icons.Outlined.DeleteOutline,
                                        onClick = { AnimeUpdateErrorStore.clear(context) },
                                    ),
                                ),
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            if (errors.isEmpty()) {
                EmptyScreen(
                    message = stringResource(MR.strings.information_no_recent),
                    modifier = Modifier.padding(paddingValues),
                )
            } else {
                LazyColumn(contentPadding = paddingValues) {
                    errors.groupBy { it.message }.forEach { (message, group) ->
                        item(key = "header-$message") {
                            ListGroupHeader(text = message)
                        }
                        group.forEach { error ->
                            item(key = "error-${error.animeId}") {
                                AnimeUpdateErrorItem(
                                    error = error,
                                    onClick = { navigator.push(AnimeScreen(error.animeId)) },
                                    onMigrate = {
                                        navigator.push(MigrateAnimeSearchScreen(error.animeId))
                                    },
                                    onDelete = { AnimeUpdateErrorStore.remove(context, listOf(error.animeId)) },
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
private fun AnimeUpdateErrorItem(
    error: AnimeUpdateError,
    onClick: () -> Unit,
    onMigrate: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = MaterialTheme.padding.medium,
                end = MaterialTheme.padding.small,
                top = MaterialTheme.padding.small,
                bottom = MaterialTheme.padding.small,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = error.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // FOX --> migrate the failed anime to another source
        TextButton(onClick = onMigrate) {
            Text(text = stringResource(MR.strings.action_migrate))
        }
        // FOX <--
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(MR.strings.action_delete),
            )
        }
    }
}
// FOX <--
