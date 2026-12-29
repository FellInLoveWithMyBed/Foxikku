package eu.kanade.tachiyomi.data.library

import kotlinx.coroutines.CancellationException

/**
 * Decision for a scheduled library update. A skipped run returns success so WorkManager does not
 * retry the same run forever; the next scheduled run happens at the next interval.
 */
internal enum class AutoLibraryJobDecision {
    RUN,
    SKIP_OFFLINE,
    SKIP_MANUAL_RUNNING,
}

internal fun decideAutoLibraryJob(
    onlyOnWifi: Boolean,
    connectedToWifi: Boolean,
    manualRunning: Boolean,
): AutoLibraryJobDecision {
    return when {
        onlyOnWifi && !connectedToWifi -> AutoLibraryJobDecision.SKIP_OFFLINE
        manualRunning -> AutoLibraryJobDecision.SKIP_MANUAL_RUNNING
        else -> AutoLibraryJobDecision.RUN
    }
}

/**
 * Runs [onEntry] for every entry. A throw from one entry is passed to [onError] and does not stop
 * the other entries or the other sources. Cancellation still stops the run.
 */
internal suspend fun <T> updateEntriesCatching(
    entries: List<T>,
    onEntry: suspend (T) -> Unit,
    onError: (T, Throwable) -> Unit,
) {
    for (entry in entries) {
        try {
            onEntry(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            onError(entry, e)
        }
    }
}
