package eu.kanade.presentation.updates.manga

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
// FOX --> panorama cover, ported from Komikku/Anikku
import androidx.compose.runtime.mutableFloatStateOf
// FOX <--
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entries.components.DotSeparatorText
import eu.kanade.presentation.entries.components.ItemCover
// FOX --> panorama cover, ported from Komikku/Anikku
import eu.kanade.presentation.entries.components.PanoramaAwareCover
// FOX <--
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.entries.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.updates.UpdateSelectionOptions
import eu.kanade.presentation.updates.UpdatesUiModel
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import eu.kanade.tachiyomi.util.lang.toLocalDate
import tachiyomi.domain.updates.manga.model.MangaUpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_filter_bookmarked
import tachiyomi.i18n.chapter_progress
import tachiyomi.i18n.unread
import tachiyomi.i18n.updates_last_update_info
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.selectedBackground

internal fun LazyListScope.mangaUpdatesLastUpdatedItem(
    lastUpdated: Long,
) {
    item(key = "mangaUpdates-lastUpdated") {
        Box(
            modifier = Modifier
                .animateItem(fadeInSpec = null, fadeOutSpec = null)
                .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        ) {
            Text(
                text = stringResource(MR.strings.updates_last_update_info, relativeTimeSpanString(lastUpdated)),
                fontStyle = FontStyle.Italic,
            )
        }
    }
}

internal fun LazyListScope.mangaUpdatesUiItems(
    uiModels: List<UpdatesUiModel<MangaUpdatesItem>>,
    selectionMode: Boolean,
    // FOX --> grouped updates, ported from Komikku
    expandedState: Set<String>,
    collapseToggle: (key: String) -> Unit,
    // FOX <--
    // FOX --> panorama cover, ported from Komikku/Anikku
    usePanoramaCover: Boolean = false,
    // FOX <--
    onUpdateSelected: (MangaUpdatesItem, UpdateSelectionOptions) -> Unit,
    onClickCover: (MangaUpdatesItem) -> Unit,
    onClickUpdate: (MangaUpdatesItem) -> Unit,
    onDownloadChapter: (List<MangaUpdatesItem>, ChapterDownloadAction) -> Unit,
) {
    items(
        items = uiModels,
        contentType = {
            when (it) {
                is UpdatesUiModel.Header -> "header"
                is UpdatesUiModel.Leader -> "item"
                is UpdatesUiModel.Item -> "item"
            }
        },
        key = {
            when (it) {
                is UpdatesUiModel.Header -> "mangaUpdatesHeader-${it.hashCode()}"
                is UpdatesUiModel.Leader -> "mangaUpdates-${it.item.update.mangaId}-${it.item.update.chapterId}"
                is UpdatesUiModel.Item -> "mangaUpdates-${it.item.update.mangaId}-${it.item.update.chapterId}"
            }
        },
    ) { item ->
        when (item) {
            is UpdatesUiModel.Header -> {
                ListGroupHeader(
                    modifier = Modifier.animateItemFastScroll(),
                    text = relativeDateText(item.date),
                )
            }

            is UpdatesUiModel.Leader -> {
                val updatesItem = item.item
                val expanded = expandedState.contains(updatesItem.groupKey())
                MangaUpdatesUiItem(
                    modifier = Modifier.animateItemFastScroll(),
                    update = updatesItem.update,
                    selected = updatesItem.selected,
                    // FOX --> grouped updates, ported from Komikku
                    isLeader = true,
                    isExpandable = item.isExpandable,
                    expanded = expanded,
                    collapseToggle = { collapseToggle(updatesItem.groupKey()) },
                    // FOX <--
                    // FOX --> panorama cover, ported from Komikku/Anikku
                    usePanoramaCover = usePanoramaCover,
                    // FOX <--
                    readProgress = updatesItem.update.lastPageRead
                        .takeIf { !updatesItem.update.read && it > 0L }
                        ?.let {
                            stringResource(
                                MR.strings.chapter_progress,
                                it + 1,
                            )
                        },
                    onLongClick = {
                        onUpdateSelected(
                            updatesItem,
                            // FOX --> grouped updates, ported from Komikku
                            UpdateSelectionOptions(
                                selected = !updatesItem.selected,
                                fromLongPress = true,
                                isGroup = item.isExpandable,
                                isExpanded = expanded,
                            ),
                            // FOX <--
                        )
                    },
                    onClick = {
                        when {
                            selectionMode -> onUpdateSelected(
                                updatesItem,
                                // FOX --> grouped updates, ported from Komikku
                                UpdateSelectionOptions(
                                    selected = !updatesItem.selected,
                                    fromLongPress = false,
                                    isGroup = item.isExpandable,
                                    isExpanded = expanded,
                                ),
                                // FOX <--
                            )

                            else -> onClickUpdate(updatesItem)
                        }
                    },
                    onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
                    onDownloadChapter = { action: ChapterDownloadAction ->
                        onDownloadChapter(listOf(updatesItem), action)
                    }.takeIf { !selectionMode },
                    downloadStateProvider = updatesItem.downloadStateProvider,
                    downloadProgressProvider = updatesItem.downloadProgressProvider,
                )
            }

            is UpdatesUiModel.Item -> {
                val updatesItem = item.item
                // FOX -->
                // Grouped updates, ported from Komikku: a chapter row of a group is drawn only
                // after the group is expanded.
                if (!expandedState.contains(updatesItem.groupKey())) return@items
                // FOX <--
                MangaUpdatesUiItem(
                    modifier = Modifier.animateItemFastScroll(),
                    update = updatesItem.update,
                    selected = updatesItem.selected,
                    // FOX --> every row of a group draws the cover and the title
                    isLeader = true,
                    isExpandable = false,
                    expanded = false,
                    collapseToggle = {},
                    // FOX <--
                    // FOX --> panorama cover, ported from Komikku/Anikku
                    usePanoramaCover = usePanoramaCover,
                    // FOX <--
                    readProgress = updatesItem.update.lastPageRead
                        .takeIf { !updatesItem.update.read && it > 0L }
                        ?.let {
                            stringResource(
                                MR.strings.chapter_progress,
                                it + 1,
                            )
                        },
                    // FOX --> grouped updates, ported from Komikku
                    onLongClick = {
                        onUpdateSelected(
                            updatesItem,
                            UpdateSelectionOptions(
                                selected = !updatesItem.selected,
                                fromLongPress = true,
                            ),
                        )
                    },
                    onClick = {
                        when {
                            selectionMode -> onUpdateSelected(
                                updatesItem,
                                UpdateSelectionOptions(
                                    selected = !updatesItem.selected,
                                    fromLongPress = false,
                                ),
                            )

                            else -> onClickUpdate(updatesItem)
                        }
                    },
                    // FOX <--
                    onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
                    onDownloadChapter = { action: ChapterDownloadAction ->
                        onDownloadChapter(listOf(updatesItem), action)
                    }.takeIf { !selectionMode },
                    downloadStateProvider = updatesItem.downloadStateProvider,
                    downloadProgressProvider = updatesItem.downloadProgressProvider,
                )
            }
        }
    }
}

// FOX --> grouped updates, ported from Komikku

/** Key of one manga group on one day. It says if that group is expanded. */
internal fun MangaUpdatesItem.groupKey(): String {
    return "${update.dateFetch.toLocalDate().toEpochDay()}-${update.mangaId}"
}
// FOX <--

@Composable
private fun MangaUpdatesUiItem(
    update: MangaUpdatesWithRelations,
    selected: Boolean,
    readProgress: String?,
    // FOX --> grouped updates, ported from Komikku
    isLeader: Boolean,
    isExpandable: Boolean,
    expanded: Boolean,
    collapseToggle: () -> Unit,
    // FOX <--
    // FOX --> panorama cover, ported from Komikku/Anikku
    usePanoramaCover: Boolean = false,
    // FOX <--
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickCover: (() -> Unit)?,
    onDownloadChapter: ((ChapterDownloadAction) -> Unit)?,
    // Download Indicator
    downloadStateProvider: () -> MangaDownload.State,
    downloadProgressProvider: () -> Int,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val textAlpha = if (update.read) DISABLED_ALPHA else 1f
    // FOX --> panorama cover, ported from Komikku/Anikku
    val coverRatio = remember { mutableFloatStateOf(1f) }
    // FOX <--

    Row(
        modifier = modifier
            .selectedBackground(selected)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    onLongClick()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            )
            .height(56.dp)
            .padding(horizontal = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // FOX --> panorama cover, ported from Komikku/Anikku
        PanoramaAwareCover(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .fillMaxHeight(),
            data = update.coverData,
            usePanoramaCover = usePanoramaCover,
            coverRatio = coverRatio,
            onClick = onClickCover,
        )
        // FOX <--
        Column(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium)
                .weight(1f),
        ) {
            Text(
                text = update.mangaTitle,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = textAlpha),
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                var textHeight by remember { mutableIntStateOf(0) }
                if (!update.read) {
                    Icon(
                        imageVector = Icons.Filled.Circle,
                        contentDescription = stringResource(MR.strings.unread),
                        modifier = Modifier
                            .height(8.dp)
                            .padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (update.bookmark) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                        modifier = Modifier
                            .sizeIn(
                                maxHeight = with(LocalDensity.current) { textHeight.toDp() - 2.dp },
                            ),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Text(
                    text = update.chapterName,
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = textAlpha),
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { textHeight = it.size.height },
                    modifier = Modifier
                        .weight(weight = 1f, fill = false),
                )
                if (readProgress != null) {
                    DotSeparatorText()
                    Text(
                        text = readProgress,
                        maxLines = 1,
                        color = LocalContentColor.current.copy(alpha = DISABLED_ALPHA),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // FOX --> grouped updates, ported from Komikku
        if (isLeader && isExpandable) {
            IconButton(
                onClick = collapseToggle,
                modifier = Modifier.size(40.dp),
            ) {
                val painter = rememberAnimatedVectorPainter(
                    AnimatedImageVector.animatedVectorResource(R.drawable.anim_caret_down),
                    !expanded,
                )
                Icon(
                    painter = painter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        // FOX <--

        ChapterDownloadIndicator(
            enabled = onDownloadChapter != null,
            modifier = Modifier.padding(start = 4.dp),
            downloadStateProvider = downloadStateProvider,
            downloadProgressProvider = downloadProgressProvider,
            onClick = { onDownloadChapter?.invoke(it) },
        )
    }
}
