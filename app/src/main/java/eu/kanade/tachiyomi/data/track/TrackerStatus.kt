package eu.kanade.tachiyomi.data.track

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Safe value for a tracker status the app does not know (Ranger round 7 L4 / round 8 L2).
 * Logs the value and returns [fallback], so one unusual entry does not fail a whole sync.
 */
fun unknownTrackerStatus(status: Any?, fallback: Long): Long {
    Logger.logcat(LogPriority.WARN) { "Unknown tracker status: $status, using $fallback" }
    return fallback
}

private object Logger
