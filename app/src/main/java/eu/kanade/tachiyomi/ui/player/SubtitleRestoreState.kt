// FOX --> state of a two-step subtitle track reload: tracks off, then tracks back on.
package eu.kanade.tachiyomi.ui.player

/**
 * Keeps the selected subtitle tracks while the restore is between its two steps.
 * The tracks are switched off first and switched back on after a short delay.
 * The state stays until the second step runs or the player is destroyed, so a pause or a stop
 * of the activity cannot leave subtitles off.
 */
internal class SubtitleRestoreState {
    private var tracks: Pair<Int, Int>? = null

    /** Remember the tracks that must be switched back on. Returns false when no track is selected. */
    @Synchronized
    fun begin(primary: Int, secondary: Int): Boolean {
        if (primary < 0 && secondary < 0) return false
        tracks = primary to secondary
        return true
    }

    /** Returns the tracks to switch back on and clears the state. */
    @Synchronized
    fun take(): Pair<Int, Int>? {
        val current = tracks
        tracks = null
        return current
    }

    /** Called when the player is destroyed. */
    @Synchronized
    fun cancel() {
        tracks = null
    }
}
// FOX <--
