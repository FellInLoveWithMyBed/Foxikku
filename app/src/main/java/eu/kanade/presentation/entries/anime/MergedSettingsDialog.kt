// FOX --> merged entries: merged anime settings dialog
package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.domain.entries.anime.model.MergedAnimeReference
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_ok
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.action_delete_merge
import tachiyomi.i18n.fox.merged_download_new
import tachiyomi.i18n.fox.merged_edit_settings
import tachiyomi.i18n.fox.merged_get_updates
import tachiyomi.i18n.fox.merged_info_entry
import tachiyomi.i18n.fox.merged_priority
import tachiyomi.i18n.fox.merged_sort_mode_episodes
import tachiyomi.i18n.fox.merged_sort_mode_highest_episode
import tachiyomi.i18n.fox.merged_sort_mode_most_episodes
import tachiyomi.i18n.fox.merged_sort_mode_none
import tachiyomi.i18n.fox.merged_sort_mode_priority
import tachiyomi.presentation.core.i18n.stringResource

@Immutable
data class MergedSettingsEntry(
    val id: Long,
    val title: String,
    val sourceName: String,
    val isInfo: Boolean,
    val getUpdates: Boolean,
    val downloadNew: Boolean,
)

@Composable
fun MergedSettingsDialog(
    entries: List<MergedSettingsEntry>,
    sortMode: Int,
    onDismissRequest: () -> Unit,
    onSelectInfo: (Long) -> Unit,
    onToggleGetUpdates: (Long, Boolean) -> Unit,
    onToggleDownloadNew: (Long, Boolean) -> Unit,
    onMovePriority: (Long, Boolean) -> Unit,
    onSortModeChange: (Int) -> Unit,
    onRemoveEntry: (Long) -> Unit,
) {
    val sortModes = listOf(
        MergedAnimeReference.EPISODE_SORT_NONE to stringResource(FXMR.strings.merged_sort_mode_none),
        MergedAnimeReference.EPISODE_SORT_PRIORITY to stringResource(FXMR.strings.merged_sort_mode_priority),
        MergedAnimeReference.EPISODE_SORT_MOST_EPISODES to
            stringResource(FXMR.strings.merged_sort_mode_most_episodes),
        MergedAnimeReference.EPISODE_SORT_HIGHEST_EPISODE_NUMBER to
            stringResource(FXMR.strings.merged_sort_mode_highest_episode),
    )

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(FXMR.strings.merged_edit_settings)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(FXMR.strings.merged_info_entry),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                val infoEntryLabel = stringResource(FXMR.strings.merged_info_entry)
                entries.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = entry.isInfo,
                            onClick = { onSelectInfo(entry.id) },
                            modifier = Modifier.semantics {
                                contentDescription = infoEntryLabel + ": " + entry.title
                            },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entry.sourceName,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onRemoveEntry(entry.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(FXMR.strings.action_delete_merge),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = entry.getUpdates,
                                onCheckedChange = { onToggleGetUpdates(entry.id, it) },
                            )
                            Text(
                                text = stringResource(FXMR.strings.merged_get_updates),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = entry.downloadNew,
                                onCheckedChange = { onToggleDownloadNew(entry.id, it) },
                            )
                            Text(
                                text = stringResource(FXMR.strings.merged_download_new),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(FXMR.strings.merged_priority) + " " + (index + 1),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onMovePriority(entry.id, true) },
                            enabled = index > 0,
                        ) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null)
                        }
                        IconButton(
                            onClick = { onMovePriority(entry.id, false) },
                            enabled = index < entries.lastIndex,
                        ) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                        }
                    }
                    HorizontalDivider()
                }
                Text(
                    text = stringResource(FXMR.strings.merged_sort_mode_episodes),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                sortModes.forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSortModeChange(mode) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = sortMode == mode, onClick = { onSortModeChange(mode) })
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}
// FOX <--
