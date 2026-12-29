package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class VideoAspectTest {

    @Test
    fun `fit shows the whole video with no pan or stretch`() {
        VideoAspect.Fit.panscanValue() shouldBe 0.0
        VideoAspect.Fit.aspectOverrideValue(2400, 1080) shouldBe -1.0
    }

    @Test
    fun `crop zooms the video to fill the screen`() {
        VideoAspect.Crop.panscanValue() shouldBe 1.0
        VideoAspect.Crop.aspectOverrideValue(2400, 1080) shouldBe -1.0
    }

    @Test
    fun `stretch overrides the aspect ratio with the screen ratio`() {
        VideoAspect.Stretch.panscanValue() shouldBe 0.0
        VideoAspect.Stretch.aspectOverrideValue(2400, 1080) shouldBe 2400 / 1080.0
    }
}
