// FOX --> ported from komikku-app/komikku, mass migration. Adapted for manga.
package mihon.feature.migration.list.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import tachiyomi.domain.entries.manga.model.Manga
import kotlin.coroutines.CoroutineContext

/** One manga in the migration list: the old entry and the match found on the new source. */
class MigratingManga(
    val manga: Manga,
    val chapterCount: Int,
    val latestChapter: Double?,
    val source: String,
    parentContext: CoroutineContext,
) {
    val migrationScope = CoroutineScope(parentContext + SupervisorJob() + Dispatchers.Default)

    var searchingJob: Deferred<Pair<Manga, MangaChapterInfo>?>? = null

    val searchResult = MutableStateFlow<SearchResult>(SearchResult.Searching)

    sealed interface SearchResult {
        data object Searching : SearchResult
        data object NotFound : SearchResult

        data class Success(
            val manga: Manga,
            val chapterCount: Int,
            val latestChapter: Double?,
            val source: String,
        ) : SearchResult
    }
}

data class MangaChapterInfo(
    val chapterCount: Int,
    val latestChapter: Double?,
)
// FOX <--
