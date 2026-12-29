package eu.kanade.tachiyomi.data.notification

internal const val NO_NOTIFICATION_ID = -1

internal fun isValidNotificationId(notificationId: Int): Boolean = notificationId != NO_NOTIFICATION_ID

/**
 * Tells if the group summary must be cancelled after one of its notifications is dismissed.
 */
internal fun shouldCancelGroupSummary(
    activeGroupIds: Collection<Int>,
    dismissedId: Int,
    groupId: Int,
): Boolean = activeGroupIds.none { it != dismissedId && it != groupId }

/**
 * Ids of the old per-entry notifications that are no longer in the new update list.
 */
internal fun staleGroupNotificationIds(
    activeNotifications: List<Pair<Int, String?>>,
    keepIds: Set<Int>,
    summaryId: Int,
    group: String,
): List<Int> = activeNotifications
    .filter { (id, notificationGroup) -> notificationGroup == group && id != summaryId && id !in keepIds }
    .map { it.first }

internal fun notificationProgressFraction(progress: Int, maxAmount: Int): Float {
    if (maxAmount <= 0) return 0f
    return (progress.toFloat() / maxAmount).coerceIn(0f, 1f)
}

internal fun extensionUpdatesNotificationId(anime: Boolean): Int = if (anime) {
    Notifications.ID_UPDATES_TO_ANIME_EXTS
} else {
    Notifications.ID_UPDATES_TO_EXTS
}

internal fun shouldRequestNotificationPermission(
    sdkInt: Int,
    onboardingComplete: Boolean,
    alreadyRequested: Boolean,
    permissionGranted: Boolean,
): Boolean = sdkInt >= 33 && onboardingComplete && !alreadyRequested && !permissionGranted
