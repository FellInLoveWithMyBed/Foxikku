// FOX --> related manga suggestions screen, ported from Anikku RelatedMangasScreen.kt
package eu.kanade.presentation.entries.manga

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.InLibraryBadge
import eu.kanade.presentation.entries.manga.components.RelatedMangaLoadingRow
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.library.components.EntryComfortableGridItem
import eu.kanade.tachiyomi.ui.entries.manga.RelatedManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.related_mangas_more
import tachiyomi.i18n.fox.related_mangas_website_suggestions
import tachiyomi.i18n.no_results_found
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

/**
 * Shows the related manga groups found by the source for one manga.
 * Each group has a header: the keyword, "Website Suggestions" or "More like these...".
 */
@Composable
fun RelatedMangasContent(
    mangaTitle: String,
    relatedMangas: List<RelatedManga>?,
    getMangaState: @Composable (Manga) -> State<Manga>,
    contentPadding: PaddingValues,
    onMangaClick: (Manga) -> Unit,
    onKeywordClick: (String) -> Unit,
) {
    if (relatedMangas == null) {
        LoadingScreen(modifier = Modifier.padding(contentPadding))
        return
    }

    val groups = relatedMangas.filterIsInstance<RelatedManga.Success>().filter { it.mangaList.isNotEmpty() }
    val isLoading = relatedMangas.any { it is RelatedManga.Loading }

    if (groups.isEmpty() && !isLoading) {
        EmptyScreen(
            modifier = Modifier.padding(contentPadding),
            message = stringResource(MR.strings.no_results_found),
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 96.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        groups.forEach { group ->
            item(
                key = "related-header-${group.keyword}",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                val title = when {
                    group.keyword.isEmpty() -> stringResource(FXMR.strings.related_mangas_website_suggestions)

                    group.keyword.equals(
                        mangaTitle,
                        ignoreCase = true,
                    ) -> stringResource(FXMR.strings.related_mangas_more)

                    else -> group.keyword
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MaterialTheme.padding.small),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (group.keyword.isEmpty()) {
                                    Modifier
                                } else {
                                    Modifier.clickable { onKeywordClick(group.keyword) }
                                },
                            )
                            .padding(horizontal = MaterialTheme.padding.medium),
                    )
                }
            }
            items(
                items = group.mangaList,
                key = { "${group.keyword}-${it.id}" },
            ) { manga ->
                val item by getMangaState(manga)
                RelatedMangaGridItem(
                    manga = item,
                    onClick = { onMangaClick(item) },
                )
            }
        }
        if (isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                RelatedMangaLoadingRow()
            }
        }
    }
}

@Composable
private fun RelatedMangaGridItem(
    manga: Manga,
    onClick: () -> Unit,
) {
    val coverRatio = remember { mutableFloatStateOf(1f) }
    val cover = manga.asMangaCover()
    EntryComfortableGridItem(
        isSelected = false,
        usePanoramaCover = false,
        coverRatio = coverRatio,
        title = manga.title,
        titleMaxLines = 3,
        coverData = cover,
        coverBadgeStart = {
            InLibraryBadge(enabled = manga.favorite)
        },
        coverAlpha = if (manga.favorite) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f,
        onClick = onClick,
        onLongClick = onClick,
    )
}
// FOX <--
