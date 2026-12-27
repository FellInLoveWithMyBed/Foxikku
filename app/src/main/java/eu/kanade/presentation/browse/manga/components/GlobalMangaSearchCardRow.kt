package eu.kanade.presentation.browse.manga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
// FOX --> panorama cover, ported from Komikku/Anikku
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
// FOX <--
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
// FOX --> panorama cover, ported from Komikku/Anikku
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.components.RatioSwitchToPanorama
// FOX <--
import eu.kanade.presentation.browse.InLibraryBadge
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.library.components.EntryComfortableGridItem
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.no_results_found
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
// FOX --> panorama cover, ported from Komikku/Anikku
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
// FOX <--

@Composable
fun GlobalMangaSearchCardRow(
    titles: List<Manga>,
    getManga: @Composable (Manga) -> State<Manga>,
    onClick: (Manga) -> Unit,
    onLongClick: (Manga) -> Unit,
    // FOX --> bulk favourite, ported from Komikku
    selectionIds: Set<Long> = emptySet(),
    // FOX <--
) {
    if (titles.isEmpty()) {
        EmptyResultItem()
        return
    }

    // FOX --> panorama cover, ported from Komikku/Anikku
    val usePanoramaCover by remember { Injekt.get<UiPreferences>().usePanoramaCoverFlow() }.collectAsState()
    // FOX <--

    LazyRow(
        contentPadding = PaddingValues(MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
    ) {
        items(titles) {
            val title by getManga(it)
            MangaItem(
                title = title.title,
                cover = title.asMangaCover(),
                isFavorite = title.favorite,
                onClick = { onClick(title) },
                onLongClick = { onLongClick(title) },
                isSelected = title.id in selectionIds,
                // FOX --> panorama cover, ported from Komikku/Anikku
                usePanoramaCover = usePanoramaCover,
                // FOX <--
            )
        }
    }
}

@Composable
private fun MangaItem(
    title: String,
    cover: MangaCover,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    // FOX --> bulk favourite, ported from Komikku
    isSelected: Boolean = false,
    // FOX <--
    // FOX --> panorama cover, ported from Komikku/Anikku
    usePanoramaCover: Boolean = false,
    // FOX <--
) {
    // FOX --> panorama cover, ported from Komikku/Anikku
    val coverRatio = remember { mutableFloatStateOf(1f) }
    val coverIsWide = coverRatio.floatValue <= RatioSwitchToPanorama
    val cardWidth = if (usePanoramaCover && coverIsWide) 205.dp else 96.dp
    // FOX <--
    Box(modifier = Modifier.width(cardWidth)) {
        EntryComfortableGridItem(
            isSelected = isSelected,
            // FOX --> panorama cover, ported from Komikku/Anikku
            usePanoramaCover = usePanoramaCover,
            coverRatio = coverRatio,
            // FOX <--
            title = title,
            titleMaxLines = 3,
            coverData = cover,
            coverBadgeStart = {
                InLibraryBadge(enabled = isFavorite)
            },
            coverAlpha = if (isFavorite) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

@Composable
private fun EmptyResultItem() {
    Text(
        text = stringResource(MR.strings.no_results_found),
        modifier = Modifier
            .padding(
                horizontal = MaterialTheme.padding.medium,
                vertical = MaterialTheme.padding.small,
            ),
    )
}
