// FOX --> source category tabs, added for item 13 (categories on both source screens).
package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.source_category_all
import tachiyomi.i18n.fox.source_category_default
import tachiyomi.presentation.core.components.material.TabText
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SourceCategoryTabs(
    categories: ImmutableList<String>,
    selectedCategory: String,
    categoryAllKey: String,
    categoryDefaultKey: String,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allLabel = stringResource(FXMR.strings.source_category_all)
    val defaultLabel = stringResource(FXMR.strings.source_category_default)
    val keys = remember(categories, categoryAllKey, categoryDefaultKey) {
        listOf(categoryAllKey, categoryDefaultKey) + categories
    }
    val selectedIndex = keys.indexOf(selectedCategory).coerceAtLeast(0)
    Column(modifier = modifier) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedIndex,
            edgePadding = 0.dp,
            divider = {},
        ) {
            keys.forEachIndexed { index, key ->
                val label = when (key) {
                    categoryAllKey -> allLabel
                    categoryDefaultKey -> defaultLabel
                    else -> key
                }
                Tab(
                    selected = selectedIndex == index,
                    onClick = { onSelectCategory(key) },
                    text = { TabText(text = label) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        HorizontalDivider()
    }
}
// FOX <--
