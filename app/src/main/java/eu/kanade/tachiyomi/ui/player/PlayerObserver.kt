package eu.kanade.tachiyomi.ui.player

import eu.kanade.tachiyomi.data.download.sessionFailureReason
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

class PlayerObserver(val activity: PlayerActivity) :
    MPV.EventObserver,
    MPV.LogObserver {

    override fun eventProperty(property: String) {
        activity.runOnUiThread { activity.onObserverEvent(property) }
    }

    override fun eventProperty(property: String, value: Long) {
        activity.runOnUiThread { activity.onObserverEvent(property, value) }
    }

    override fun eventProperty(property: String, value: Boolean) {
        activity.runOnUiThread { activity.onObserverEvent(property, value) }
    }

    override fun eventProperty(property: String, value: String) {
        activity.runOnUiThread { activity.onObserverEvent(property, value) }
    }

    override fun eventProperty(property: String, value: Double) {
        activity.runOnUiThread { activity.onObserverEvent(property, value) }
    }

    override fun eventProperty(property: String, value: MPVNode) {
        activity.runOnUiThread { activity.onObserverEvent(property, value) }
    }

    override fun event(eventId: Int, data: MPVNode) {
        activity.runOnUiThread { activity.event(eventId, data) }
    }

    var httpError: String? = null

    // FOX --> keep the last error lines of mpv, so a failed load can show the real cause
    // (for example a TLS certificate error) instead of only "loading failed"
    private val errorLines = ArrayDeque<String>()

    fun failureReason(): String? {
        if (errorLines.isEmpty()) return null
        val reason = sessionFailureReason(null, errorLines.joinToString("\n"), null)
        return reason.takeIf { it.isNotBlank() && it != "unknown error" }
    }

    fun clearFailureDetails() {
        errorLines.clear()
        httpError = null
    }
    // FOX <--

    override fun logMessage(prefix: String, level: Int, text: String) {
        // FOX --> collect the error lines before the END_FILE event names the failure
        if (
            (level == MPV.mpvLogLevel.MPV_LOG_LEVEL_ERROR || level == MPV.mpvLogLevel.MPV_LOG_LEVEL_FATAL) &&
            text.isNotBlank()
        ) {
            errorLines.addLast(text)
            while (errorLines.size > MAX_ERROR_LINES) errorLines.removeFirst()
        }
        // FOX <--
        if (level == MPV.mpvLogLevel.MPV_LOG_LEVEL_ERROR && text.startsWith(TRACK_LOAD_FAILURE)) {
            val url = text.removePrefix(TRACK_LOAD_FAILURE).substringBeforeLast(".")
            activity.onTrackLoadedFailure(url)
        }

        val logPriority = when (level) {
            MPV.mpvLogLevel.MPV_LOG_LEVEL_FATAL, MPV.mpvLogLevel.MPV_LOG_LEVEL_ERROR -> LogPriority.ERROR
            MPV.mpvLogLevel.MPV_LOG_LEVEL_WARN -> LogPriority.WARN
            MPV.mpvLogLevel.MPV_LOG_LEVEL_INFO -> LogPriority.INFO
            else -> LogPriority.VERBOSE
        }
        if (text.contains("HTTP error")) httpError = text.removePrefix("http: ")
        logcat.logcat("mpv/$prefix", logPriority) { text }
        // FOX --> make the libass font lines easy to find and let the player fall back if
        // fontconfig cannot be used on this device
        if (text.contains("fontselect") || text.contains("font provider") || text.contains("fontconfig")) {
            logcat.logcat("SubtitleFonts", logPriority) { text }
            activity.runOnUiThread { activity.onSubtitleFontLog(text) }
        }
        // FOX <--
    }

    companion object {
        const val TRACK_LOAD_FAILURE = "Can not open external file "
        private const val MAX_ERROR_LINES = 20
    }
}
