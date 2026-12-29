package eu.kanade.tachiyomi.ui.player.loader

import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.HosterState
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Checks the automatic server and quality choice of the player: the preferred video wins, then
 * the first video with a URL, and a list with no usable video reports no choice.
 */
class HosterLoaderTest {

    private fun video(url: String, title: String = "", preferred: Boolean = false) =
        Video(videoUrl = url, videoTitle = title, preferred = preferred)

    private fun ready(name: String, videos: List<Video>, states: List<Video.State>) =
        HosterState.Ready(name, videos, states)

    @Test
    fun `preferred video is chosen first`() {
        val hosters = listOf(
            ready(
                "Hoster A",
                listOf(video("a-720"), video("a-1080", preferred = true)),
                listOf(Video.State.QUEUE, Video.State.QUEUE),
            ),
            ready("Hoster B", listOf(video("b-720", preferred = true)), listOf(Video.State.QUEUE)),
        )
        HosterLoader.selectBestVideo(hosters) shouldBe Pair(0, 1)
    }

    @Test
    fun `first video with a url is chosen when none is preferred`() {
        val hosters = listOf(
            ready(
                "Hoster A",
                listOf(video(""), video("a-720")),
                listOf(Video.State.QUEUE, Video.State.QUEUE),
            ),
            ready("Hoster B", listOf(video("b-720")), listOf(Video.State.QUEUE)),
        )
        HosterLoader.selectBestVideo(hosters) shouldBe Pair(0, 1)
    }

    @Test
    fun `videos in error or loading states are skipped`() {
        val hosters = listOf(
            ready("Hoster A", listOf(video("a-720")), listOf(Video.State.ERROR)),
            ready("Hoster B", listOf(video("b-720")), listOf(Video.State.LOAD_VIDEO)),
            ready("Hoster C", listOf(video("c-720")), listOf(Video.State.READY)),
        )
        HosterLoader.selectBestVideo(hosters) shouldBe Pair(2, 0)
    }

    @Test
    fun `a ready video with an empty url is not chosen`() {
        val hosters = listOf(
            ready("Hoster A", listOf(video("")), listOf(Video.State.READY)),
            ready("Hoster B", listOf(video("")), listOf(Video.State.QUEUE)),
        )
        HosterLoader.selectBestVideo(hosters) shouldBe Pair(-1, -1)
    }

    @Test
    fun `loading idle and error hosters only means no video is available`() {
        val hosters = listOf(
            HosterState.Loading("Hoster A"),
            HosterState.Idle("Hoster B"),
            HosterState.Error("Hoster C"),
        )
        HosterLoader.selectBestVideo(hosters) shouldBe Pair(-1, -1)
    }

    @Test
    fun `empty hoster list has no choice`() {
        HosterLoader.selectBestVideo(emptyList()) shouldBe Pair(-1, -1)
    }
}
