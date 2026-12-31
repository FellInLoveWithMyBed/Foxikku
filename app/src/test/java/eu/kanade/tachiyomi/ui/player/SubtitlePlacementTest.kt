package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.roundToInt

class SubtitlePlacementTest {

    // Picture 607 px high on a 1080x2340 screen with 420 dpi (density 2.625).
    private val portrait = SubtitlePlacement.margins(
        pictureHeightPx = 607,
        topLetterboxPx = 866,
        bottomLetterboxPx = 866,
        density = 2.625f,
        controlsShown = true,
    )
    private val landscape = SubtitlePlacement.margins(
        pictureHeightPx = 1080,
        topLetterboxPx = 0,
        bottomLetterboxPx = 0,
        density = 2.625f,
        controlsShown = true,
    )

    @Test
    fun `portrait letterbox keeps both margins inside the picture`() {
        portrait.bottomPx shouldBe 49
        portrait.topPx shouldBe 49
    }

    @Test
    fun `landscape fullscreen moves the lines clear of the controls`() {
        landscape.bottomPx shouldBe 315
        landscape.topPx shouldBe 189
    }

    @Test
    fun `hidden controls use the picture margin in landscape`() {
        val hidden = SubtitlePlacement.margins(1080, 0, 0, 2.625f, controlsShown = false)

        hidden.bottomPx shouldBe 86
        hidden.topPx shouldBe 86
    }

    @Test
    fun `portrait letterbox does not move the lines for controls in the black bar`() {
        val shown = SubtitlePlacement.margins(607, 866, 866, 2.625f, controlsShown = true)

        shown.bottomPx shouldBe 49
        shown.topPx shouldBe 49
        shown shouldBe portrait
    }

    @Test
    fun `landscape letterbox with controls takes the black bar off the controls margin`() {
        // 1032 px picture on a 1080 px landscape window: 24 px black bar at the top and bottom.
        // The bottom controls need 112 + 8 dp (315 px), the bar covers 24 px, so the line
        // sits 291 px inside the picture; the top line sits 189 - 24 = 165 px inside.
        val letterboxed = SubtitlePlacement.margins(
            pictureHeightPx = 1032,
            topLetterboxPx = 24,
            bottomLetterboxPx = 24,
            density = 2.625f,
            controlsShown = true,
        )

        letterboxed.bottomPx shouldBe 291
        letterboxed.topPx shouldBe 165
    }

    @Test
    fun `sub-margin-y gives the wanted margin in both orientations`() {
        val portraitY = SubtitlePlacement.subMarginY(607, portrait.bottomPx)
        val landscapeY = SubtitlePlacement.subMarginY(1080, landscape.bottomPx)

        SubtitlePlacement.marginPx(607, portraitY) shouldBe 49
        SubtitlePlacement.marginPx(1080, landscapeY) shouldBe 315
    }

    @Test
    fun `secondary position gives the same share of the picture in both orientations`() {
        val portraitPos = SubtitlePlacement.secondarySubPos(
            pictureHeightPx = 600,
            bottomMarginPx = 48,
            topMarginPx = 48,
            fontSize = 55,
            fontScale = 1f,
        )
        val landscapePos = SubtitlePlacement.secondarySubPos(
            pictureHeightPx = 1200,
            bottomMarginPx = 96,
            topMarginPx = 96,
            fontSize = 55,
            fontScale = 1f,
        )

        (portraitPos * 100).roundToInt() shouldBe 1866
        (landscapePos * 100).roundToInt() shouldBe 1866
    }

    @Test
    fun `secondary position stays in range and follows the font size and the top margin`() {
        val small = SubtitlePlacement.secondarySubPos(607, 49, 49, 55, 1f)
        val big = SubtitlePlacement.secondarySubPos(607, 49, 49, 100, 2f)
        val raised = SubtitlePlacement.secondarySubPos(607, 49, 120, 55, 1f)

        (big in 0f..150f) shouldBe true
        (big > small) shouldBe true
        (raised > small) shouldBe true
    }

    @Test
    fun `restored backup font size and scale are clamped to readable minimums`() {
        SubtitlePlacement.clampFontSize(10) shouldBe 50
        SubtitlePlacement.clampFontScale(0.47f) shouldBe 0.8f
        SubtitlePlacement.clampFontSize(55) shouldBe 55
        SubtitlePlacement.clampFontScale(1f) shouldBe 1f
        SubtitlePlacement.clampFontSize(500) shouldBe 100
        SubtitlePlacement.clampFontScale(50f) shouldBe 5f
    }
}
