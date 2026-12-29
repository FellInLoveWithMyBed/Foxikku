package eu.kanade.tachiyomi.ui.player

import android.content.pm.ActivityInfo
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PlayerOrientationTest {

    @Test
    fun `player orientation flags match the selected choice`() {
        PlayerOrientation.Free.toActivityOrientation() shouldBe ActivityInfo.SCREEN_ORIENTATION_SENSOR
        PlayerOrientation.Portrait.toActivityOrientation() shouldBe ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        PlayerOrientation.ReversePortrait.toActivityOrientation() shouldBe
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
        PlayerOrientation.SensorPortrait.toActivityOrientation() shouldBe
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        PlayerOrientation.Landscape.toActivityOrientation() shouldBe ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        PlayerOrientation.SensorLandscape.toActivityOrientation() shouldBe
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    @Test
    fun `reverse landscape is not reverse portrait`() {
        PlayerOrientation.ReverseLandscape.toActivityOrientation() shouldBe
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
    }
}
