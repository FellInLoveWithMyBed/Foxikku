package eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch

import eu.kanade.tachiyomi.source.CatalogueSource
import kotlinx.coroutines.flow.update

class GlobalMangaSearchScreenModel(
    initialQuery: String = "",
    initialExtensionFilter: String? = null,
) : MangaSearchScreenModel(
    State(
        searchQuery = initialQuery,
    ),
) {

    init {
        extensionFilter = initialExtensionFilter
        if (!initialExtensionFilter.isNullOrBlank()) {
            // The extension route always searches all its sources, without changing the saved filter.
            mutableState.update { it.copy(sourceFilter = MangaSourceFilter.All) }
        }
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            search()
        }
    }

    override fun getEnabledSources(): List<CatalogueSource> {
        return super.getEnabledSources()
            .filter { state.value.sourceFilter != MangaSourceFilter.PinnedOnly || "${it.id}" in pinnedSources }
    }
}
