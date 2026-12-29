package eu.kanade.tachiyomi.ui.browse

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

/**
 * Copies the values of a filter sheet into a fresh default list from the source.
 * The pager gets a new list object, so changing a filter value later cannot hide the change
 * from the `distinctUntilChanged()` that reloads the listing.
 */
object SourceFilterCopy {

    fun manga(from: FilterList, into: FilterList): FilterList {
        from.zip(into).forEach { (source, target) -> copyMangaFilter(source, target) }
        return into
    }

    private fun copyMangaFilter(from: Filter<*>, to: Filter<*>) {
        when {
            from is Filter.Text && to is Filter.Text -> to.state = from.state

            from is Filter.CheckBox && to is Filter.CheckBox -> to.state = from.state

            from is Filter.TriState && to is Filter.TriState -> to.state = from.state

            from is Filter.Select<*> && to is Filter.Select<*> -> {
                to.state = if (to.values.isEmpty()) 0 else from.state.coerceIn(0, to.values.lastIndex)
            }

            from is Filter.Sort && to is Filter.Sort -> {
                val selection = from.state
                to.state = if (selection == null) {
                    null
                } else {
                    val index = if (to.values.isEmpty()) 0 else selection.index.coerceIn(0, to.values.lastIndex)
                    Filter.Sort.Selection(index, selection.ascending)
                }
            }

            from is Filter.Group<*> && to is Filter.Group<*> -> {
                val fromFilters = from.state.filterIsInstance<Filter<*>>()
                val toFilters = (to as Filter.Group<Filter<*>>).state.filterIsInstance<Filter<*>>()
                fromFilters.zip(toFilters).forEach { (source, target) ->
                    copyMangaFilter(source, target)
                }
            }
        }
    }

    fun anime(from: AnimeFilterList, into: AnimeFilterList): AnimeFilterList {
        from.zip(into).forEach { (source, target) -> copyAnimeFilter(source, target) }
        return into
    }

    private fun copyAnimeFilter(from: AnimeFilter<*>, to: AnimeFilter<*>) {
        when {
            from is AnimeFilter.Text && to is AnimeFilter.Text -> to.state = from.state

            from is AnimeFilter.CheckBox && to is AnimeFilter.CheckBox -> to.state = from.state

            from is AnimeFilter.TriState && to is AnimeFilter.TriState -> to.state = from.state

            from is AnimeFilter.Select<*> && to is AnimeFilter.Select<*> -> {
                to.state = if (to.values.isEmpty()) 0 else from.state.coerceIn(0, to.values.lastIndex)
            }

            from is AnimeFilter.Sort && to is AnimeFilter.Sort -> {
                val selection = from.state
                to.state = if (selection == null) {
                    null
                } else {
                    val index = if (to.values.isEmpty()) 0 else selection.index.coerceIn(0, to.values.lastIndex)
                    AnimeFilter.Sort.Selection(index, selection.ascending)
                }
            }

            from is AnimeFilter.Group<*> && to is AnimeFilter.Group<*> -> {
                val fromFilters = from.state.filterIsInstance<AnimeFilter<*>>()
                val toFilters = (to as AnimeFilter.Group<AnimeFilter<*>>).state
                    .filterIsInstance<AnimeFilter<*>>()
                fromFilters.zip(toFilters).forEach { (source, target) ->
                    copyAnimeFilter(source, target)
                }
            }
        }
    }
}
