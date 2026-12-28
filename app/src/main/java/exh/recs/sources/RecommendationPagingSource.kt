// FOX -->
// Recommendations paging sources, ported from Komikku exh/recs/sources/RecommendationPagingSource.kt.
package exh.recs.sources

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.source.manga.SourcePagingSource
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.similar
import tachiyomi.i18n.fox.similar_titles
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy

class NoResultsException : Exception()

/**
 * General class for recommendation sources.
 */
abstract class RecommendationPagingSource(
    protected val manga: Manga,
    source: RecommendationSource = RecommendationSource(),
) : SourcePagingSource(source) {
    // Display name
    abstract val name: String

    // Localized category name
    open val category: StringResource = FXMR.strings.similar_titles

    /**
     * Recommendation sources that display results from a source extension
     * can override this property to associate results with a specific source.
     */
    open val associatedSourceId: Long? = null

    companion object {
        internal fun createSources(
            manga: Manga,
            recommendationSource: RecommendationSource,
        ): List<RecommendationPagingSource> {
            return buildList {
                add(AniListPagingSource(manga))
                add(MangaUpdatesCommunityPagingSource(manga))
                add(MangaUpdatesSimilarPagingSource(manga))
                add(MyAnimeListPagingSource(manga))

                // Only include Comick if the source manga is from there
                if (recommendationSource.isComickSource()) {
                    add(ComickPagingSource(manga, recommendationSource))
                }
            }.sortedWith(compareBy({ it.name }, { it.category.resourceId }))
        }
    }
}

/**
 * General class for recommendation sources backed by trackers.
 */
abstract class TrackerRecommendationPagingSource(
    protected val endpoint: String,
    manga: Manga,
) : RecommendationPagingSource(manga) {
    private val getTracks: GetMangaTracks by injectLazy()

    protected val trackerManager: TrackerManager by injectLazy()
    protected val client by lazy { Injekt.get<NetworkHelper>().client }
    protected val json by injectLazy<Json>()

    /**
     * Tracker id associated with the recommendation source.
     *
     * If not null and the tracker is attached to the source manga,
     * the remote id will be used to directly identify the manga on the tracker.
     * Otherwise, a search is done with the manga title.
     */
    abstract val associatedTrackerId: Long?

    abstract suspend fun getRecsBySearch(search: String): List<SManga>
    abstract suspend fun getRecsById(id: String): List<SManga>

    override suspend fun requestNextPage(currentPage: Int): MangasPage {
        val tracks = getTracks.await(manga.id)

        val recs = try {
            val id = tracks.find { it.trackerId == associatedTrackerId }?.remoteId
            val results = if (id != null) {
                getRecsById(id.toString())
            } else {
                getRecsBySearch(manga.title)
            }
            logcat { name + " > Results: " + results.size }

            results.ifEmpty { throw NoResultsException() }
        } catch (e: Exception) {
            // 'No results' should not be logged as it happens frequently and is expected
            if (e !is NoResultsException) {
                logcat(LogPriority.ERROR, e) { name }
            }
            throw e
        }

        return MangasPage(recs, false)
    }
}

class RecommendationSource(
    override val id: Long = RECOMMENDS_SOURCE,
    sourceManager: MangaSourceManager = Injekt.get(),
) : CatalogueSource {
    private val delegate by lazy {
        sourceManager.get(id) as? CatalogueSource
    }

    override val name: String by lazy { delegate?.name ?: "Recommends Source" }
    override val lang: String by lazy { delegate?.lang ?: "all" }
    override val supportsLatest: Boolean by lazy { delegate?.supportsLatest ?: false }

    fun isComickSource(): Boolean =
        id in ComickPagingSource.COMICK_IDS || name.contains("comick", ignoreCase = true)

    override suspend fun getPopularManga(page: Int): MangasPage =
        delegate?.getPopularManga(page)
            ?: throw UnsupportedOperationException()

    override suspend fun getLatestUpdates(page: Int): MangasPage =
        delegate?.getLatestUpdates(page)
            ?: throw UnsupportedOperationException()

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        delegate?.getSearchManga(page, query, filters)
            ?: throw UnsupportedOperationException()

    override fun getFilterList(): FilterList =
        delegate?.getFilterList()
            ?: FilterList()
}

const val RECOMMENDS_SOURCE = -1L
// FOX <--
