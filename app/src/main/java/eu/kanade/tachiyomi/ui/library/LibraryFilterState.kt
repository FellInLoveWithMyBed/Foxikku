package eu.kanade.tachiyomi.ui.library

import tachiyomi.core.common.preference.TriState

/**
 * Returns true when any library filter is active, including the global downloaded-only switch.
 */
internal fun hasActiveLibraryFilters(
    globalFilterDownloaded: Boolean,
    filters: List<TriState>,
): Boolean = globalFilterDownloaded || filters.any { it != TriState.DISABLED }
