// FOX --> Chromecast: route the player controls to the TV while a cast session is active
package eu.kanade.tachiyomi.ui.player

/** The controls of the active cast session that the phone player passes on to the TV. */
interface CastSessionControl {
    fun play()

    fun pause()

    fun seekBy(positionMs: Long)

    fun seekTo(positionMs: Long)

    fun stop()
}

/**
 * Sends play, pause, seek and stop to the cast session while [cast] is set (a device is connected),
 * and keeps them on the phone player otherwise.
 *
 * The player works with seconds (mpv time), the cast API with milliseconds.
 */
class CastPlaybackRouter {
    /** The connected cast session, or null while nothing is cast. */
    @Volatile
    var cast: CastSessionControl? = null

    val isCasting: Boolean
        get() = cast != null

    /** Returns true when the cast session took the command. */
    fun play(): Boolean {
        val session = cast ?: return false
        session.play()
        return true
    }

    fun pause(): Boolean {
        val session = cast ?: return false
        session.pause()
        return true
    }

    fun seekBy(seconds: Int): Boolean {
        val session = cast ?: return false
        session.seekBy(seconds * 1000L)
        return true
    }

    fun seekTo(seconds: Int): Boolean {
        val session = cast ?: return false
        session.seekTo(seconds * 1000L)
        return true
    }

    fun stop(): Boolean {
        val session = cast ?: return false
        session.stop()
        return true
    }
}
// FOX <--
