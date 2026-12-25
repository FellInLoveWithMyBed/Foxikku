// FOX -->
// Grouped updates, ported from Komikku. Manga and anime share the rows and the grouping.
package eu.kanade.presentation.updates

import eu.kanade.tachiyomi.util.lang.toLocalDate
import java.time.LocalDate

/** Bundles the flags of one selection into one type. */
data class UpdateSelectionOptions(
    val selected: Boolean,
    val fromLongPress: Boolean = false,
    val isGroup: Boolean = false,
    val isExpanded: Boolean = false,
)

sealed interface UpdatesUiModel<out T> {
    data class Header<out T>(val date: LocalDate) : UpdatesUiModel<T>

    /** One entry row. [Leader] is the first row of a group and holds the collapse button. */
    sealed interface Row<out T> : UpdatesUiModel<T> {
        val item: T
    }

    data class Leader<out T>(override val item: T, val isExpandable: Boolean) : Row<T>

    data class Item<out T>(override val item: T) : Row<T>
}

/**
 * Groups the updates by day, and then by entry. One entry on one day is a group. The first row
 * of a group is the leader.
 */
fun <T> List<T>.toGroupedUpdatesUiModel(
    date: (T) -> LocalDate,
    groupId: (T) -> Long,
): List<UpdatesUiModel<T>> {
    return groupBy(date).flatMap { (day, dayItems) ->
        val rows = dayItems
            .groupBy(groupId)
            .values
            .flatMap { entryItems ->
                val isExpandable = entryItems.size > 1
                entryItems.mapIndexed { index, item ->
                    if (index == 0) {
                        UpdatesUiModel.Leader(item, isExpandable)
                    } else {
                        UpdatesUiModel.Item(item)
                    }
                }
            }
        listOf<UpdatesUiModel<T>>(UpdatesUiModel.Header(day)) + rows
    }
}

/**
 * Indices of the rows of the same entry on the same day as [index]. A tap on a collapsed group
 * leader selects them all.
 */
fun <T> List<T>.groupSelectionIndices(
    index: Int,
    groupId: (T) -> Long,
    dateFetch: (T) -> Long,
): List<Int> {
    val item = getOrNull(index) ?: return emptyList()
    val day = dateFetch(item).toLocalDate()
    return mapIndexedNotNull { otherIndex, other ->
        otherIndex.takeIf { groupId(other) == groupId(item) && dateFetch(other).toLocalDate() == day }
    }
}
// FOX <--
