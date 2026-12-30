// FOX --> Chromecast, ported from Anikku (Apache-2.0)
package eu.kanade.tachiyomi.ui.player.cast

import androidx.core.net.toUri
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.common.images.WebImage
import eu.kanade.tachiyomi.animesource.model.Video
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Turns the episode that the phone plays into a Cast [MediaInfo].
 *
 * Note: only links the TV can open (http/https, not the phone itself) are sent here. Local files
 * and phone links are first rewritten by [CastUrlResolver].
 */
class CastMediaBuilder {

    fun buildMediaInfo(
        video: Video,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
        durationMs: Long,
    ): MediaInfo? {
        val videoUrl = video.videoUrl
        if (CastUrlPolicy.kindOf(videoUrl) != CastUrlPolicy.Kind.DIRECT) {
            logcat(LogPriority.WARN) { "Cast skipped, the stream is not a network link: $videoUrl" }
            return null
        }

        val contentType = CastUrlPolicy.videoContentType(videoUrl)

        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, title)
            putString(MediaMetadata.KEY_SUBTITLE, subtitle)
            thumbnailUrl?.let { addImage(WebImage(it.toUri())) }
        }

        val subtitleTracks = video.subtitleTracks.mapIndexed { index, track ->
            MediaTrack.Builder(index.toLong(), MediaTrack.TYPE_TEXT)
                .setContentId(track.url)
                .setContentType(CastUrlPolicy.subtitleContentType(track.url))
                .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                .setName(track.lang)
                .build()
        }

        val audioTracks = video.audioTracks.mapIndexed { index, track ->
            MediaTrack.Builder((subtitleTracks.size + index).toLong(), MediaTrack.TYPE_AUDIO)
                .setContentId(track.url)
                .setName(track.lang)
                .setContentType(CastUrlPolicy.videoContentType(track.url))
                .build()
        }

        return MediaInfo.Builder(videoUrl)
            .setContentType(contentType)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setMetadata(metadata)
            .setStreamDuration(durationMs)
            .setMediaTracks(subtitleTracks + audioTracks)
            .build()
    }
}
// FOX <--
