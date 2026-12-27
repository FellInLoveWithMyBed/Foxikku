// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.feature.migration.list.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import tachiyomi.domain.entries.anime.model.Anime
import kotlin.coroutines.CoroutineContext

/** One anime in the migration list: the old entry and the match found on the new source. */
class MigratingAnime(
    val anime: Anime,
    val episodeCount: Int,
    val latestEpisode: Double?,
    val source: String,
    parentContext: CoroutineContext,
) {
    val migrationScope = CoroutineScope(parentContext + SupervisorJob() + Dispatchers.Default)

    var searchingJob: Deferred<Pair<Anime, ChapterInfo>?>? = null

    val searchResult = MutableStateFlow<SearchResult>(SearchResult.Searching)

    sealed interface SearchResult {
        data object Searching : SearchResult
        data object NotFound : SearchResult

        data class MismatchedFetchType(
            val anime: Anime,
            val episodeCount: Int,
            val source: String,
        ) : SearchResult

        data class Success(
            val anime: Anime,
            val episodeCount: Int,
            val latestEpisode: Double?,
            val source: String,
        ) : SearchResult
    }
}

data class ChapterInfo(
    val latestEpisode: Double?,
    val episodeCount: Int,
)
// FOX <--
