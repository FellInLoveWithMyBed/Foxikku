package eu.kanade.tachiyomi.ui.player.loader

import eu.kanade.tachiyomi.animesource.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * The external track filter of Anikku's "skip invalid tracks" option, in a form that can run on
 * the JVM. Non-http tracks are kept, the reachable check runs in parallel for every track, a
 * cancellation is rethrown and a failed check drops the track.
 */
object TrackFilter {
    suspend fun filter(
        tracks: List<Track>,
        enabled: Boolean,
        isReachable: suspend (Track) -> Boolean,
    ): List<Track> {
        if (!enabled) return tracks

        return coroutineScope {
            tracks.map { track ->
                async {
                    if (!track.url.startsWith("http")) return@async track
                    try {
                        if (isReachable(track)) track else null
                    } catch (_: Exception) {
                        currentCoroutineContext().ensureActive()
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }
}
