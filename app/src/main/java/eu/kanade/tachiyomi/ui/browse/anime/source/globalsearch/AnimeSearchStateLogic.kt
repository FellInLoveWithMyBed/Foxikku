package eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch

import eu.kanade.tachiyomi.animesource.AnimeSource

/**
 * Small pure helpers for the global search state, so unit tests can cover the counts and
 * visibility rules without starting a screen model or a source.
 */
object AnimeSearchStateLogic {
    fun progress(items: Map<AnimeSource, AnimeSearchItemResult>): Int =
        items.count { it.value !is AnimeSearchItemResult.Loading }

    fun total(items: Map<AnimeSource, AnimeSearchItemResult>): Int = items.size

    fun filteredItems(
        items: Map<AnimeSource, AnimeSearchItemResult>,
        onlyShowHasResults: Boolean,
    ): Map<AnimeSource, AnimeSearchItemResult> =
        items.filter { (_, result) -> result.isVisible(onlyShowHasResults) }
}
