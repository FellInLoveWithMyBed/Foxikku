// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.feature.migration.config

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AdaptiveSheet
import dev.icerock.moko.resources.StringResource
import mihon.domain.migration.model.MigrationFlag
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.mass_migration_categories
import tachiyomi.i18n.fox.mass_migration_continue
import tachiyomi.i18n.fox.mass_migration_custom_background
import tachiyomi.i18n.fox.mass_migration_custom_cover
import tachiyomi.i18n.fox.mass_migration_data_header
import tachiyomi.i18n.fox.mass_migration_deep_search_summary
import tachiyomi.i18n.fox.mass_migration_deep_search_title
import tachiyomi.i18n.fox.mass_migration_episodes
import tachiyomi.i18n.fox.mass_migration_extra
import tachiyomi.i18n.fox.mass_migration_hide_unmatched
import tachiyomi.i18n.fox.mass_migration_hide_without_updates
import tachiyomi.i18n.fox.mass_migration_prioritize_summary
import tachiyomi.i18n.fox.mass_migration_prioritize_title
import tachiyomi.i18n.fox.mass_migration_remove_downloads
import tachiyomi.i18n.fox.mass_migration_tracking
import tachiyomi.i18n.fox.mass_migration_warning
import tachiyomi.presentation.core.components.material.Button
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Bottom sheet with the migration settings: the data to move and the search options.
 *
 * @param fullSettings false to show only the options that a running search can use.
 * @param onStartMigration called with the extra search text, when the user continues.
 */
@Composable
fun MigrationConfigScreenSheet(
    preferences: SourcePreferences,
    onDismissRequest: () -> Unit,
    onStartMigration: (extraSearchQuery: String?) -> Unit,
    fullSettings: Boolean = true,
) {
    var selectedFlags by remember {
        mutableStateOf(MigrationFlag.fromBit(preferences.migrationFlags().get()))
    }
    var hideUnmatched by remember { mutableStateOf(preferences.migrationHideUnmatched().get()) }
    var hideWithoutUpdates by remember { mutableStateOf(preferences.migrationHideWithoutUpdates().get()) }
    var deepSearch by remember { mutableStateOf(preferences.migrationDeepSearchMode().get()) }
    var prioritizeByEpisodes by remember { mutableStateOf(preferences.migrationPrioritizeByEpisodes().get()) }

    fun save() {
        preferences.migrationFlags().set(MigrationFlag.toBit(selectedFlags))
        preferences.migrationHideUnmatched().set(hideUnmatched)
        preferences.migrationHideWithoutUpdates().set(hideWithoutUpdates)
        preferences.migrationDeepSearchMode().set(deepSearch)
        preferences.migrationPrioritizeByEpisodes().set(prioritizeByEpisodes)
    }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 16.dp),
            ) {
                Text(
                    text = stringResource(FXMR.strings.mass_migration_data_header),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dataFlags.forEach { flag ->
                        val selected = flag in selectedFlags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedFlags = if (selected) {
                                    selectedFlags - flag
                                } else {
                                    selectedFlags + flag
                                }
                            },
                            label = { Text(stringResource(flag.getLabel())) },
                            leadingIcon = {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                    )
                                }
                            },
                        )
                    }
                }
                SheetSwitchItem(
                    title = stringResource(FXMR.strings.mass_migration_remove_downloads),
                    checked = MigrationFlag.REMOVE_DOWNLOAD in selectedFlags,
                    onClick = {
                        selectedFlags = if (MigrationFlag.REMOVE_DOWNLOAD in selectedFlags) {
                            selectedFlags - MigrationFlag.REMOVE_DOWNLOAD
                        } else {
                            selectedFlags + MigrationFlag.REMOVE_DOWNLOAD
                        }
                    },
                )
                SheetDividerItem()
                SheetSwitchItem(
                    title = stringResource(FXMR.strings.mass_migration_hide_unmatched),
                    checked = hideUnmatched,
                    onClick = { hideUnmatched = !hideUnmatched },
                )
                SheetSwitchItem(
                    title = stringResource(FXMR.strings.mass_migration_hide_without_updates),
                    checked = hideWithoutUpdates,
                    onClick = { hideWithoutUpdates = !hideWithoutUpdates },
                )
                if (fullSettings) {
                    SheetDividerItem()
                    SheetWarningItem(stringResource(FXMR.strings.mass_migration_warning))
                    SheetSwitchItem(
                        title = stringResource(FXMR.strings.mass_migration_deep_search_title),
                        subtitle = stringResource(FXMR.strings.mass_migration_deep_search_summary),
                        checked = deepSearch,
                        onClick = { deepSearch = !deepSearch },
                    )
                    SheetSwitchItem(
                        title = stringResource(FXMR.strings.mass_migration_prioritize_title),
                        subtitle = stringResource(FXMR.strings.mass_migration_prioritize_summary),
                        checked = prioritizeByEpisodes,
                        onClick = { prioritizeByEpisodes = !prioritizeByEpisodes },
                    )
                }
            }
            HorizontalDivider()
            Button(
                onClick = {
                    save()
                    onStartMigration(null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(text = stringResource(FXMR.strings.mass_migration_continue))
            }
        }
    }
}

private val dataFlags = listOf(
    MigrationFlag.EPISODES,
    MigrationFlag.CATEGORY,
    MigrationFlag.TRACK,
    MigrationFlag.CUSTOM_COVER,
    MigrationFlag.CUSTOM_BACKGROUND,
    MigrationFlag.EXTRA,
)

private fun MigrationFlag.getLabel(): StringResource = when (this) {
    MigrationFlag.EPISODES -> FXMR.strings.mass_migration_episodes
    MigrationFlag.CATEGORY -> FXMR.strings.mass_migration_categories
    MigrationFlag.TRACK -> FXMR.strings.mass_migration_tracking
    MigrationFlag.CUSTOM_COVER -> FXMR.strings.mass_migration_custom_cover
    MigrationFlag.CUSTOM_BACKGROUND -> FXMR.strings.mass_migration_custom_background
    MigrationFlag.EXTRA -> FXMR.strings.mass_migration_extra
    else -> FXMR.strings.mass_migration_data_header
}

@Composable
private fun SheetSwitchItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(text = title) },
        supportingContent = subtitle?.let { { Text(text = it) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun SheetDividerItem() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun SheetWarningItem(text: String) {
    ListItem(
        leadingContent = {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        headlineContent = {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.error,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
// FOX <--
