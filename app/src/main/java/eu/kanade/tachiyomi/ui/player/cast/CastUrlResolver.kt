// FOX --> Chromecast: turn local files and phone links (torrent server) into links the TV can open
package eu.kanade.tachiyomi.ui.player.cast

import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import java.net.URLEncoder

/**
 * Rewrites the links of a [Video] into links on the phone's [CastLocalServer], so the TV can load
 * them over the local network. Plain network links are left as they are; a track that cannot be
 * cast is left out.
 */
class CastUrlResolver(
    private val server: CastLocalServer,
    private val localIp: () -> String?,
) {
    sealed interface Result {
        /** The video is ready for the TV; all its links are network links. */
        data class Ready(val video: Video) : Result

        /** The stream is not something the TV can open. */
        data object NotSupported : Result

        /** The phone is not on a local network, so the TV cannot reach it. */
        data object NoLocalNetwork : Result
    }

    fun prepare(video: Video): Result {
        val videoKind = CastUrlPolicy.kindOf(video.videoUrl)
        if (videoKind == CastUrlPolicy.Kind.UNSUPPORTED) return Result.NotSupported

        val subtitleKinds = video.subtitleTracks.map { CastUrlPolicy.kindOf(it.url) }
        val audioKinds = video.audioTracks.map { CastUrlPolicy.kindOf(it.url) }
        val needsServer = videoKind != CastUrlPolicy.Kind.DIRECT ||
            (subtitleKinds + audioKinds).any {
                it == CastUrlPolicy.Kind.LOOPBACK || it == CastUrlPolicy.Kind.LOCAL
            }

        val baseUrl = if (needsServer) {
            if (!server.ensureStarted()) return Result.NotSupported
            val ip = localIp() ?: return Result.NoLocalNetwork
            "http://$ip:${server.listeningPort}"
        } else {
            null
        }

        val castVideo = video.copy(
            videoUrl = castUrl(video.videoUrl, videoKind, baseUrl) ?: return Result.NotSupported,
            subtitleTracks = video.subtitleTracks.mapIndexedNotNull { index, track ->
                castTrack(track, subtitleKinds[index], baseUrl)
            },
            audioTracks = video.audioTracks.mapIndexedNotNull { index, track ->
                castTrack(track, audioKinds[index], baseUrl)
            },
        )
        return Result.Ready(castVideo)
    }

    private fun castTrack(track: Track, kind: CastUrlPolicy.Kind, baseUrl: String?): Track? {
        val url = castUrl(track.url, kind, baseUrl) ?: return null
        return track.copy(url = url)
    }

    private fun castUrl(url: String, kind: CastUrlPolicy.Kind, baseUrl: String?): String? = when (kind) {
        CastUrlPolicy.Kind.DIRECT -> url

        CastUrlPolicy.Kind.LOOPBACK -> baseUrl?.let { "$it/proxy?url=${URLEncoder.encode(url, "UTF-8")}" }

        CastUrlPolicy.Kind.LOCAL -> baseUrl?.let { base ->
            val path = server.registerFile(url, CastUrlPolicy.fileName(url)) ?: return null
            base + path
        }

        CastUrlPolicy.Kind.UNSUPPORTED -> null
    }
}
// FOX <--
