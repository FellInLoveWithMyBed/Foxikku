package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.tachiyomi.source.model.SManga
import exh.recs.sources.NoResultsException

internal class FeedFetchResult(
    val mangas: List<SManga>,
    val error: Throwable?,
)

/**
 * Runs one feed page request. A "no results" answer from the source is an empty list, not an
 * error. Every other failure keeps the error, so the feed row shows a message and Retry.
 */
internal suspend fun fetchFeed(page: suspend () -> List<SManga>): FeedFetchResult {
    return try {
        FeedFetchResult(page(), null)
    } catch (e: NoResultsException) {
        FeedFetchResult(emptyList(), null)
    } catch (e: Exception) {
        FeedFetchResult(emptyList(), e)
    }
}
