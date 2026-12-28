// FOX --> per-source category dialog, adapted from Anikku SourceCategoriesDialog (one category per source).
package eu.kanade.presentation.browse.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.source_category_default
import tachiyomi.i18n.fox.source_category_set
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SourceCategoryDialog(
    sourceName: String,
    currentCategory: String?,
    categories: ImmutableList<String>,
    onSelect: (String?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = sourceName) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(FXMR.strings.source_category_set),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                CategoryOptionRow(
                    label = stringResource(FXMR.strings.source_category_default),
                    selected = currentCategory == null,
                    onClick = {
                        onSelect(null)
                        onDismissRequest()
                    },
                )
                categories.forEach { category ->
                    CategoryOptionRow(
                        label = category,
                        selected = currentCategory == category,
                        onClick = {
                            onSelect(category)
                            onDismissRequest()
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun CategoryOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, modifier = Modifier.padding(start = 8.dp))
    }
}
// FOX <--
