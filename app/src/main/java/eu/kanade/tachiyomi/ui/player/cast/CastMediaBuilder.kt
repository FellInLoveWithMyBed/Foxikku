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

        val subtitleTracks = castTextTracks(video).mapIndexed { index, track ->
            MediaTrack.Builder(index.toLong(), MediaTrack.TYPE_TEXT)
                .setContentId(track.url)
                .setContentType(track.contentType)
                .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                .setName(track.lang)
                .build()
        }

        // FOX --> Chromecast: the default receiver (CC1AD845) supports only text tracks from the
        // API. A side-loaded audio track plays as its own stream, so after a seek the video moves
        // and the audio stays behind. Send no audio tracks: the receiver plays the audio inside
        // the video stream, which always seeks together with the picture.
        return MediaInfo.Builder(videoUrl)
            .setContentType(contentType)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setMetadata(metadata)
            .setStreamDuration(durationMs)
            .apply { if (subtitleTracks.isNotEmpty()) setMediaTracks(subtitleTracks) }
            .build()
        // FOX <--
    }
}

// FOX --> Chromecast: the default receiver (CC1AD845) supports only text tracks from the API.
// A side-loaded audio track plays as its own stream, so after a seek the video moves and the
// audio stays behind. Only subtitle tracks are sent; the audio inside the video stream always
// seeks together with the picture.
internal data class CastTextTrack(
    val url: String,
    val lang: String,
    val contentType: String,
)

internal fun castTextTracks(video: Video): List<CastTextTrack> =
    video.subtitleTracks.map { track ->
        CastTextTrack(
            url = track.url,
            lang = track.lang,
            contentType = CastUrlPolicy.subtitleContentType(track.url),
        )
    }
// FOX <--
