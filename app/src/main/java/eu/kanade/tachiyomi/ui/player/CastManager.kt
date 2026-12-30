// FOX --> Chromecast, ported from Anikku (Apache-2.0)
package eu.kanade.tachiyomi.ui.player

import android.content.Context
import com.google.android.gms.cast.MediaLoadOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.ui.player.cast.CastLocalServer
import eu.kanade.tachiyomi.ui.player.cast.CastMediaBuilder
import eu.kanade.tachiyomi.ui.player.cast.CastNetwork
import eu.kanade.tachiyomi.ui.player.cast.CastSessionListener
import eu.kanade.tachiyomi.ui.player.cast.CastUrlResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Chromecast support for the player, ported from Anikku and reduced to one stream:
 * pick a device, send the episode, play and pause it, seek, and stop.
 *
 * Local files and phone links (the torrent server on 127.0.0.1) are served by a small HTTP server
 * on the phone while a session is connected, so the TV can load them over the local network.
 *
 * A queue, subtitle settings, a volume panel and the in-app device sheet are not ported yet.
 */
class CastManager(context: Context) {

    enum class CastState {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
    }

    /** How a cast load ended, so the player can show a clear message when it did not start. */
    enum class LoadResult {
        LOADED,
        NO_SESSION,
        NOTHING_TO_CAST,
        NOT_SUPPORTED,
        NO_LOCAL_NETWORK,
    }

    data class CastRequest(
        val video: Video,
        val title: String,
        val subtitle: String,
        val thumbnailUrl: String?,
        val durationMs: Long,
        val positionMs: Long,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mediaBuilder = CastMediaBuilder()
    private val listener = CastSessionListener(this)
    private val localServer = CastLocalServer.forContext(context.applicationContext)
    private val urlResolver = CastUrlResolver(localServer) { CastNetwork.localIpv4() }

    private val _castState = MutableStateFlow(CastState.DISCONNECTED)
    val castState: StateFlow<CastState> = _castState.asStateFlow()

    private var castContext: CastContext? = null

    /** Builds what to send to the device. The player sets it. */
    var mediaProvider: (suspend () -> CastRequest?)? = null

    /** Called on the main thread when a cast load did not start, with the reason. */
    var onLoadFailed: ((LoadResult) -> Unit)? = null

    val isAvailable: Boolean
        get() = castContext != null

    val currentSession: CastSession?
        get() = castContext?.sessionManager?.currentCastSession

    init {
        castContext = try {
            if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) ==
                ConnectionResult.SUCCESS
            ) {
                CastContext.getSharedInstance(context)
            } else {
                null
            }
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Cast is not available: ${e.message}" }
            null
        }
    }

    fun registerListener() {
        castContext?.sessionManager?.addSessionManagerListener(listener, CastSession::class.java)
        currentSession?.let { if (it.isConnected) _castState.value = CastState.CONNECTED }
    }

    fun release() {
        castContext?.sessionManager?.removeSessionManagerListener(listener, CastSession::class.java)
        localServer.stop()
        scope.cancel()
    }

    fun onSessionConnected(session: CastSession) {
        _castState.value = CastState.CONNECTED
        val client = session.remoteMediaClient ?: return
        // A resumed session keeps what it plays
        if (client.mediaStatus?.playerState == MediaStatus.PLAYER_STATE_PLAYING) return

        scope.launch {
            val request = mediaProvider?.invoke()
            if (request == null) {
                onLoadFailed?.invoke(LoadResult.NOTHING_TO_CAST)
                return@launch
            }
            val result = load(request)
            if (result != LoadResult.LOADED) {
                onLoadFailed?.invoke(result)
            }
        }
    }

    fun onSessionEnded() {
        _castState.value = CastState.DISCONNECTED
        localServer.stop()
    }

    suspend fun load(request: CastRequest): LoadResult {
        val client = currentSession?.remoteMediaClient ?: return LoadResult.NO_SESSION
        val video = when (val prepared = urlResolver.prepare(request.video)) {
            is CastUrlResolver.Result.Ready -> prepared.video
            CastUrlResolver.Result.NotSupported -> return LoadResult.NOT_SUPPORTED
            CastUrlResolver.Result.NoLocalNetwork -> return LoadResult.NO_LOCAL_NETWORK
        }
        val mediaInfo = mediaBuilder.buildMediaInfo(
            video = video,
            title = request.title,
            subtitle = request.subtitle,
            thumbnailUrl = request.thumbnailUrl,
            durationMs = request.durationMs,
        ) ?: return LoadResult.NOT_SUPPORTED

        client.load(
            mediaInfo,
            MediaLoadOptions.Builder()
                .setAutoplay(true)
                .setPlayPosition(request.positionMs)
                .build(),
        )
        return LoadResult.LOADED
    }

    fun pause() {
        currentSession?.remoteMediaClient?.pause()
    }

    fun resume() {
        currentSession?.remoteMediaClient?.play()
    }

    fun togglePlayPause() {
        val client = currentSession?.remoteMediaClient ?: return
        when (client.playerState) {
            MediaStatus.PLAYER_STATE_PLAYING -> client.pause()
            MediaStatus.PLAYER_STATE_PAUSED, MediaStatus.PLAYER_STATE_IDLE -> client.play()
        }
    }

    fun seekBy(positionMs: Long) {
        val client = currentSession?.remoteMediaClient ?: return
        client.seek((client.approximateStreamPosition + positionMs).coerceAtLeast(0))
    }

    fun seekTo(positionMs: Long) {
        val client = currentSession?.remoteMediaClient ?: return
        client.seek(positionMs.coerceAtLeast(0))
    }

    fun stopCasting() {
        castContext?.sessionManager?.endCurrentSession(true)
    }
}
// FOX <--
