package eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch

import eu.kanade.tachiyomi.animesource.AnimeSource
import kotlinx.coroutines.flow.update

class GlobalAnimeSearchScreenModel(
    initialQuery: String = "",
    initialExtensionFilter: String? = null,
) : AnimeSearchScreenModel(
    State(
        searchQuery = initialQuery,
    ),
) {

    init {
        extensionFilter = initialExtensionFilter
        if (!initialExtensionFilter.isNullOrBlank()) {
            // The extension route always searches all its sources, without changing the saved filter.
            mutableState.update { it.copy(sourceFilter = AnimeSourceFilter.All) }
        }
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            search()
        }
    }

    override fun getEnabledSources(): List<AnimeSource> {
        return super.getEnabledSources()
            .filter { state.value.sourceFilter != AnimeSourceFilter.PinnedOnly || "${it.id}" in pinnedSources }
    }
}
