// FOX --> subtitle placement and minimum size that work in portrait and landscape
package eu.kanade.tachiyomi.ui.player

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Rules for the place and size of subtitles.
 *
 * With sub-use-margins=no mpv draws plain text subtitles inside the video picture. Its
 * sub-margin-y and secondary-sub-pos values are relative to the picture height, so the same
 * rule gives a correct margin in a letterboxed portrait video and in a fullscreen landscape
 * video.
 */
internal object SubtitlePlacement {
    /** Distance from the picture edge for the primary line (bottom) and the secondary line (top). */
    const val MARGIN_RATIO = 0.08f

    // FOX --> a restored backup with font size 10 and sub-scale 0.47 must stay readable
    const val MIN_FONT_SIZE = 50
    const val MAX_FONT_SIZE = 100
    const val MIN_FONT_SCALE = 0.8f
    const val MAX_FONT_SCALE = 5f
    // FOX <--

    // FOX --> player controls at the bottom and top of the screen, in dp from the screen edge
    const val CONTROLS_BOTTOM_DP = 112f
    const val CONTROLS_TOP_DP = 64f
    const val CONTROLS_GAP_DP = 8f
    // FOX <--

    /** mpv default sub-margin-y; used before the first real picture size is known. */
    const val DEFAULT_SUB_MARGIN_Y = 34

    /** Default secondary-sub-pos for font size 55 and scale 1 with the picture margin. */
    const val DEFAULT_SECONDARY_SUB_POS = 18.7f

    private const val REFERENCE_HEIGHT = 720f
    private const val LINE_HEIGHT_RATIO = 1.2f

    data class Margins(val bottomPx: Int, val topPx: Int)

    fun clampFontSize(size: Int): Int = size.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)

    fun clampFontScale(scale: Float): Float = scale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)

    /**
     * Bottom margin for the primary line and top margin for the secondary line, in picture pixels.
     * Both sit [MARGIN_RATIO] of the picture height inside the picture. When the controls are visible
     * and cover the picture (landscape fullscreen), the lines move clear of the controls.
     */
    fun margins(
        pictureHeightPx: Int,
        topLetterboxPx: Int,
        bottomLetterboxPx: Int,
        density: Float,
        controlsShown: Boolean,
    ): Margins {
        if (pictureHeightPx <= 0) return Margins(0, 0)
        val base = (pictureHeightPx * MARGIN_RATIO).roundToInt()
        if (!controlsShown) return Margins(base, base)
        val gap = (CONTROLS_GAP_DP * density).roundToInt()
        val bottom = max(base, (CONTROLS_BOTTOM_DP * density).roundToInt() + gap - bottomLetterboxPx)
        val top = max(base, (CONTROLS_TOP_DP * density).roundToInt() + gap - topLetterboxPx)
        return Margins(bottom, top)
    }

    /** mpv sub-margin-y (scaled pixels at a window height of 720) for [bottomMarginPx] of the picture. */
    fun subMarginY(pictureHeightPx: Int, bottomMarginPx: Int): Int {
        if (pictureHeightPx <= 0) return DEFAULT_SUB_MARGIN_Y
        return (bottomMarginPx * REFERENCE_HEIGHT / pictureHeightPx).roundToInt()
    }

    /** Pixels from [subMarginY] when mpv draws it for a picture of [pictureHeightPx] pixels. */
    fun marginPx(pictureHeightPx: Int, subMarginY: Int): Int {
        if (pictureHeightPx <= 0) return 0
        return (subMarginY * pictureHeightPx / REFERENCE_HEIGHT).roundToInt()
    }

    /**
     * mpv secondary-sub-pos value (0..150) that puts the top edge of the secondary line
     * [topMarginPx] inside the picture. mpv moves the line by a share of the space above the
     * primary bottom margin, and the line height itself must be added to the share.
     */
    fun secondarySubPos(
        pictureHeightPx: Int,
        bottomMarginPx: Int,
        topMarginPx: Int,
        fontSize: Int,
        fontScale: Float,
    ): Float {
        if (pictureHeightPx <= 0) return 0f
        val lineHeight = clampFontSize(fontSize) * clampFontScale(fontScale) *
            LINE_HEIGHT_RATIO * pictureHeightPx / REFERENCE_HEIGHT
        val span = pictureHeightPx - bottomMarginPx
        if (span <= lineHeight) return 0f
        return (100f * (topMarginPx + lineHeight) / span).coerceIn(0f, 150f)
    }
}
// FOX <--
