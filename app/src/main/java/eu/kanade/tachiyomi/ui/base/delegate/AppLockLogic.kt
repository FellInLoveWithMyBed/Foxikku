package eu.kanade.tachiyomi.ui.base.delegate

import eu.kanade.tachiyomi.core.security.SecurityPreferences

/**
 * Decides if the app must show the unlock screen when it comes to the foreground.
 *
 * [lockDelayMinutes]: -1 never, 0 always, positive minutes after the app went to background.
 */
internal fun shouldRequireUnlockOnAppStart(
    requireUnlock: Boolean,
    isAuthenticating: Boolean,
    lockDelayMinutes: Int,
    lastClosedAt: Long,
    now: Long,
): Boolean {
    // Cold start or closed in locked state
    if (requireUnlock) return true
    if (isAuthenticating) return false
    return when (lockDelayMinutes) {
        -1 -> false
        0 -> true
        else -> lastClosedAt + lockDelayMinutes * 60_000L <= now
    }
}

/**
 * Tells if the background time must be saved for a delayed lock.
 */
internal fun shouldSaveLastAppClosed(
    useAuthenticator: Boolean,
    isAuthenticating: Boolean,
    requireUnlock: Boolean,
    lockDelayMinutes: Int,
): Boolean = useAuthenticator && !isAuthenticating && !requireUnlock && lockDelayMinutes > 0

/**
 * The app lock must also block the recent-apps snapshot, even when the secure screen setting is off.
 */
internal fun shouldSecureScreenForAppLock(
    useAuthenticator: Boolean,
    secureScreen: SecurityPreferences.SecureScreenMode,
    incognitoMode: Boolean,
): Boolean = useAuthenticator ||
    secureScreen == SecurityPreferences.SecureScreenMode.ALWAYS ||
    (secureScreen == SecurityPreferences.SecureScreenMode.INCOGNITO && incognitoMode)
