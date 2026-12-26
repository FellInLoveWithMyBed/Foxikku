// FOX -->
// Update error list, ported from Komikku. Manga and anime share this screen. Each entry shows
// why its last update failed. Tap an entry to open it, migrate it to another source, or delete
// the rows you do not need.
package eu.kanade.presentation.updates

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.tachiyomi.data.library.UpdateError
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_delete
import tachiyomi.i18n.action_migrate
import tachiyomi.i18n.channel_errors
import tachiyomi.i18n.information_no_recent
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

@Composable
fun UpdateErrorContent(
    errors: List<UpdateError>,
    navigateUp: () -> Unit,
    onClear: () -> Unit,
    onOpenEntry: (entryId: Long) -> Unit,
    onMigrateEntry: (entryId: Long) -> Unit,
    onDeleteEntry: (entryId: Long) -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.channel_errors),
                navigateUp = navigateUp,
                actions = {
                    if (errors.isNotEmpty()) {
                        AppBarActions(
                            persistentListOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_delete),
                                    icon = Icons.Outlined.DeleteOutline,
                                    onClick = onClear,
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
                        item(key = "error-${error.entryId}") {
                            UpdateErrorItem(
                                error = error,
                                onClick = { onOpenEntry(error.entryId) },
                                onMigrate = { onMigrateEntry(error.entryId) },
                                onDelete = { onDeleteEntry(error.entryId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateErrorItem(
    error: UpdateError,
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
        TextButton(onClick = onMigrate) {
            Text(text = stringResource(MR.strings.action_migrate))
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(MR.strings.action_delete),
            )
        }
    }
}
// FOX <--
