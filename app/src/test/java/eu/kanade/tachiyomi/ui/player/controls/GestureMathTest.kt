package eu.kanade.tachiyomi.ui.player.controls

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class GestureMathTest {

    @Test
    fun `vertical drag up raises the value and drag down lowers it`() {
        calculateNewVerticalGestureValue(50, startingY = 500f, newY = 400f, sensitivity = 0.5f) shouldBe 100
        calculateNewVerticalGestureValue(50, startingY = 500f, newY = 600f, sensitivity = 0.5f) shouldBe 0
    }

    @Test
    fun `vertical drag keeps the original value on the same position`() {
        calculateNewVerticalGestureValue(0.4f, startingY = 300f, newY = 300f, sensitivity = 0.002f) shouldBe 0.4f
    }

    @Test
    fun `horizontal drag right seeks forward and drag left seeks back`() {
        calculateNewHorizontalGestureValue(120, startingX = 100f, newX = 200f, sensitivity = 0.5f) shouldBe 170
        calculateNewHorizontalGestureValue(120, startingX = 100f, newX = 0f, sensitivity = 0.5f) shouldBe 70
    }

    @Test
    fun `horizontal drag keeps the original value on the same position`() {
        calculateNewHorizontalGestureValue(30f, startingX = 40f, newX = 40f, sensitivity = 0.15f) shouldBe 30f
    }
}
