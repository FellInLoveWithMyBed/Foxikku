// FOX --> Discord Rich Presence: episode timestamps from the player position
package eu.kanade.tachiyomi.data.connections.discord

internal object PlayerPresence {
    /**
     * Start and end of the Discord timestamp for an episode that is at [positionSeconds] of
     * [durationSeconds]. Discord wants milliseconds since the epoch; the player reports seconds.
     * The end is null when the duration is not known yet.
     */
    fun timestamps(positionSeconds: Float, durationSeconds: Float, nowMs: Long): Pair<Long?, Long?> {
        val positionMs = (positionSeconds.coerceAtLeast(0f) * 1000).toLong()
        val durationMs = (durationSeconds.coerceAtLeast(0f) * 1000).toLong()
        val start = nowMs - positionMs
        val end = if (durationMs > 0) start + durationMs else null
        return start to end
    }
}
// FOX <--
