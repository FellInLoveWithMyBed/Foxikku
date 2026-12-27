// FOX --> ported from komikku-app/komikku, mass migration. Adapted for manga.
package mihon.feature.migration.list.search

import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.SManga

class SmartMangaSearchEngine(extraSearchParams: String?) : BaseSmartSearchEngine<SManga>(extraSearchParams) {

    override fun getTitle(result: SManga) = result.title

    suspend fun regularSearch(source: CatalogueSource, title: String): SManga? {
        return regularSearch(makeSearchAction(source), title)
    }

    suspend fun deepSearch(source: CatalogueSource, title: String): SManga? {
        return deepSearch(makeSearchAction(source), title)
    }

    private fun makeSearchAction(source: CatalogueSource): SearchAction<SManga> = { query ->
        source.getSearchManga(1, query, source.getFilterList()).mangas
    }
}
// FOX <--
