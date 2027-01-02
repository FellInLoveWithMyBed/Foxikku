package eu.kanade.presentation.browse

import exh.recs.sources.NoResultsException

/**
 * Message shown under a source row in global search and migration search.
 * A source that returns no results throws [NoResultsException] with no text; show the
 * localized no-results message instead of the generic unknown error.
 */
internal fun globalSearchErrorMessage(throwable: Throwable?, noResultsMessage: String): String? =
    if (throwable is NoResultsException) noResultsMessage else throwable?.message
