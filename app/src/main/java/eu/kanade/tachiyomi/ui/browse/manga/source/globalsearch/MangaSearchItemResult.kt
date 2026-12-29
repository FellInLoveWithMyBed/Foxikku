package eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch

import eu.kanade.tachiyomi.source.CatalogueSource

/**
 * Small pure helpers for the global search state, so unit tests can cover the counts and
 * visibility rules without starting a screen model or a source.
 */
object MangaSearchStateLogic {
    fun progress(items: Map<CatalogueSource, MangaSearchItemResult>): Int =
        items.count { it.value !is MangaSearchItemResult.Loading }

    fun total(items: Map<CatalogueSource, MangaSearchItemResult>): Int = items.size

    fun filteredItems(
        items: Map<CatalogueSource, MangaSearchItemResult>,
        onlyShowHasResults: Boolean,
    ): Map<CatalogueSource, MangaSearchItemResult> =
        items.filter { (_, result) -> result.isVisible(onlyShowHasResults) }
}
