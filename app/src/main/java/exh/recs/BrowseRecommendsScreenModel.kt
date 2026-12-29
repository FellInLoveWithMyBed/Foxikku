// FOX -->
// Per-source recommendations list, based on Komikku exh/recs/BrowseRecommendsScreenModel.kt.
package exh.recs

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.manga.model.toDomainManga
import exh.recs.sources.RECOMMENDS_SOURCE
import exh.recs.sources.RecommendationPagingSource
import exh.recs.sources.RecommendationSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class BrowseRecommendsScreenModel(
    private val mangaId: Long,
    private val sourceId: Long,
    private val recommendationSourceName: String,
    private val getManga: GetManga = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
) : StateScreenModel<BrowseRecommendsScreenModel.State>(State()) {

    private val mangas = MutableStateFlow<Flow<PagingData<Manga>>>(emptyFlow())
    val mangaPagerFlowFlow: StateFlow<Flow<PagingData<Manga>>> = mangas

    init {
        screenModelScope.launch {
            // FOX --> do not return with recSource == null: the screen would spin forever. Mark it
            // as not found and show a message instead
            // FOX --> a failed load must not leave recSource null and notFound false (spinner forever)
            val manga = try {
                getManga.await(mangaId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                null
            }
            // FOX <--
            val recSource = manga?.let { m ->
                RecommendationPagingSource.createSources(
                    m,
                    RecommendationSource(sourceId),
                ).firstOrNull {
                    it::class.qualifiedName == recommendationSourceName
                }
            }
            if (recSource == null) {
                mutableState.update { it.copy(notFound = true) }
                return@launch
            }
            // FOX <--

            mutableState.update { it.copy(recSource = recSource) }

            val recSourceId = recSource.associatedSourceId
            val pagerFlow = Pager(PagingConfig(pageSize = 25)) {
                recSource
            }.flow
                .map { pagingData ->
                    pagingData.map { smanga ->
                        if (recSourceId != null) {
                            networkToLocalManga.await(smanga.toDomainManga(recSourceId))
                        } else {
                            smanga.toDomainManga(RECOMMENDS_SOURCE)
                        }
                    }
                }
                .cachedIn(screenModelScope)

            mangas.value = pagerFlow
        }
    }

    data class State(
        val recSource: RecommendationPagingSource? = null,
        // FOX --> the manga or the recommendation source is gone
        val notFound: Boolean = false,
        // FOX <--
    )
}
// FOX <--
