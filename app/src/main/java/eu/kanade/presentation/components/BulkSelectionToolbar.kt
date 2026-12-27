// FOX -->
// Bulk favourite toolbar, ported from Komikku.
package eu.kanade.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_select_all
import tachiyomi.i18n.action_select_inverse
import tachiyomi.i18n.add_to_library
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun BulkSelectionToolbar(
    selectedCount: Int,
    isRunning: Boolean,
    onClickClearSelection: () -> Unit,
    onChangeCategoryClick: () -> Unit,
    onSelectAll: (() -> Unit)? = null,
    onReverseSelection: (() -> Unit)? = null,
) {
    AppBar(
        titleContent = { Text(text = "$selectedCount") },
        actions = {
            AppBarActions(
                actions = persistentListOf<AppBar.AppBarAction>().builder().apply {
                    if (onSelectAll != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_all),
                                icon = Icons.Filled.SelectAll,
                                onClick = onSelectAll,
                            ),
                        )
                    }
                    if (onReverseSelection != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_inverse),
                                icon = Icons.Outlined.FlipToBack,
                                onClick = onReverseSelection,
                            ),
                        )
                    }
                    if (isRunning) {
                        // Aniyomi's AppBar has no slot for a custom composable action, so the button
                        // is disabled while the work runs.
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.add_to_library),
                                icon = Icons.Filled.Favorite,
                                onClick = {},
                                enabled = false,
                            ),
                        )
                    } else {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.add_to_library),
                                icon = Icons.Filled.Favorite,
                                onClick = {
                                    if (selectedCount > 0) {
                                        onChangeCategoryClick()
                                    }
                                },
                            ),
                        )
                    }
                }.build(),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickClearSelection,
    )
}
// FOX <--
