package eu.kanade.tachiyomi.ui.player.cast

import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CastMediaBuilderTest {

    @Test
    fun `only subtitle tracks go to the TV and audio tracks are left out`() {
        val video = Video(
            videoUrl = "https://cdn.example/ep.mp4",
            subtitleTracks = listOf(
                Track("https://cdn.example/en.vtt", "en"),
                Track("https://cdn.example/it.srt", "it"),
            ),
            audioTracks = listOf(
                Track("https://cdn.example/jp.m3u8", "ja"),
                Track("https://cdn.example/it.m3u8", "it"),
            ),
        )

        val tracks = castTextTracks(video)

        tracks shouldContainExactly listOf(
            CastTextTrack("https://cdn.example/en.vtt", "en", "text/vtt"),
            CastTextTrack("https://cdn.example/it.srt", "it", "application/x-subrip"),
        )
    }

    @Test
    fun `a video with only audio tracks sends no media track`() {
        val video = Video(
            videoUrl = "https://cdn.example/ep.m3u8",
            audioTracks = listOf(Track("https://cdn.example/jp.m3u8", "ja")),
        )

        castTextTracks(video) shouldBe emptyList()
    }
}
