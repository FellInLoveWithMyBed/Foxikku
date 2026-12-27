// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.feature.migration.list.search

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.SAnime

class SmartAnimeSearchEngine(extraSearchParams: String?) : BaseSmartSearchEngine<SAnime>(extraSearchParams) {

    override fun getTitle(result: SAnime) = result.title

    suspend fun regularSearch(source: AnimeCatalogueSource, title: String): SAnime? {
        return regularSearch(makeSearchAction(source), title)
    }

    suspend fun deepSearch(source: AnimeCatalogueSource, title: String): SAnime? {
        return deepSearch(makeSearchAction(source), title)
    }

    private fun makeSearchAction(source: AnimeCatalogueSource): SearchAction<SAnime> = { query ->
        source.getSearchAnime(1, query, source.getFilterList()).animes
    }
}
// FOX <--
