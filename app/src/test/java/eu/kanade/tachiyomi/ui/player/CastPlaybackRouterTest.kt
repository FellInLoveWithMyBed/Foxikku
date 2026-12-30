package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CastPlaybackRouterTest {

    private class RecordingCast : CastSessionControl {
        val calls = mutableListOf<String>()

        override fun play() {
            calls += "play"
        }

        override fun pause() {
            calls += "pause"
        }

        override fun seekBy(positionMs: Long) {
            calls += "seekBy:$positionMs"
        }

        override fun seekTo(positionMs: Long) {
            calls += "seekTo:$positionMs"
        }

        override fun stop() {
            calls += "stop"
        }
    }

    @Test
    fun `without a cast session nothing goes to the TV`() {
        val router = CastPlaybackRouter()

        router.isCasting shouldBe false
        router.play() shouldBe false
        router.pause() shouldBe false
        router.seekBy(10) shouldBe false
        router.seekTo(120) shouldBe false
        router.stop() shouldBe false
    }

    @Test
    fun `play pause and stop go to the cast session`() {
        val cast = RecordingCast()
        val router = CastPlaybackRouter()
        router.cast = cast

        router.isCasting shouldBe true
        router.pause() shouldBe true
        router.play() shouldBe true
        router.stop() shouldBe true

        cast.calls shouldBe listOf("pause", "play", "stop")
    }

    @Test
    fun `seek converts the player seconds to cast milliseconds`() {
        val cast = RecordingCast()
        val router = CastPlaybackRouter()
        router.cast = cast

        router.seekBy(-10) shouldBe true
        router.seekBy(30) shouldBe true
        router.seekTo(600) shouldBe true

        cast.calls shouldBe listOf("seekBy:-10000", "seekBy:30000", "seekTo:600000")
    }

    @Test
    fun `after the session ends the controls stay on the phone`() {
        val cast = RecordingCast()
        val router = CastPlaybackRouter()
        router.cast = cast

        router.cast = null

        router.isCasting shouldBe false
        router.pause() shouldBe false
        cast.calls shouldBe emptyList()
    }
}
