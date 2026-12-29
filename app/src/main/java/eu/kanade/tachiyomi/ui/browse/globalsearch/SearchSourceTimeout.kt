package eu.kanade.tachiyomi.ui.browse.globalsearch

import kotlinx.coroutines.withTimeout

internal const val SEARCH_SOURCE_TIMEOUT_MS = 30_000L

/**
 * Runs one source search with a time limit, so one slow source cannot keep the whole search open.
 */
internal suspend fun <T> runSourceSearchWithTimeout(
    timeoutMs: Long = SEARCH_SOURCE_TIMEOUT_MS,
    block: suspend () -> T,
): T = withTimeout(timeoutMs) { block() }
