// FOX --> keep the app's uncaught exception handler while the player is open
package eu.kanade.tachiyomi.ui.player

/**
 * Installs a temporary default uncaught exception handler for the player and gives the previous
 * one back in [restore].
 *
 * The player's handler runs the crash callback first and then passes the same crash to the
 * previous handler (the app's [eu.kanade.tachiyomi.crash.GlobalExceptionHandler]), so the crash
 * screen and the crash file still work while the player is open and after it closes.
 */
internal class DefaultExceptionHandlerGuard {
    private var previous: Thread.UncaughtExceptionHandler? = null
    private var installed: Thread.UncaughtExceptionHandler? = null

    /** Replaces the default handler. Returns false when this guard already installed one. */
    fun install(onCrash: (Thread, Throwable) -> Unit): Boolean {
        if (installed != null) return false
        val old = Thread.getDefaultUncaughtExceptionHandler()
        previous = old
        val handler = Thread.UncaughtExceptionHandler { thread, throwable ->
            onCrash(thread, throwable)
            old?.uncaughtException(thread, throwable)
        }
        installed = handler
        Thread.setDefaultUncaughtExceptionHandler(handler)
        return true
    }

    /** Puts the previous handler back when ours is still the default one. */
    fun restore(): Boolean {
        val own = installed ?: return false
        if (Thread.getDefaultUncaughtExceptionHandler() === own) {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
        installed = null
        previous = null
        return true
    }
}
// FOX <--
