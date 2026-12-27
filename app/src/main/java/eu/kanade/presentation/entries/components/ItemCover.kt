package eu.kanade.presentation.entries.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import coil3.compose.AsyncImage
import eu.kanade.presentation.util.rememberResourceBitmapPainter
import eu.kanade.tachiyomi.R

enum class ItemCover(val ratio: Float) {
    Square(1f / 1f),
    Book(2f / 3f),
    Thumb(16f / 9f),

    // FOX --> panorama cover, ported from Komikku/Anikku
    Panorama(3f / 2f),
    // FOX <--
    ;

    @Composable
    operator fun invoke(
        data: Any?,
        modifier: Modifier = Modifier,
        contentDescription: String = "",
        shape: Shape = MaterialTheme.shapes.extraSmall,
        onClick: (() -> Unit)? = null,
    ) {
        AsyncImage(
            model = data,
            placeholder = ColorPainter(CoverPlaceholderColor),
            error = rememberResourceBitmapPainter(id = R.drawable.cover_error),
            contentDescription = contentDescription,
            modifier = modifier
                .aspectRatio(ratio)
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentScale = ContentScale.Crop,
        )
    }
}

private val CoverPlaceholderColor = Color(0x1F888888)

// FOX --> panorama cover, ported from Komikku/Anikku

/** A cover is wide when height / width is at or below this value. */
internal const val RATIO_SWITCH_TO_PANORAMA = 0.75f

/**
 * Draws the cover as [ItemCover.Book], or as [ItemCover.Panorama] when the image is wide
 * and [usePanoramaCover] is true. Stores the loaded image ratio in [coverRatio].
 */
@Composable
fun PanoramaAwareCover(
    data: Any?,
    usePanoramaCover: Boolean,
    coverRatio: MutableFloatState,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
    shape: Shape = MaterialTheme.shapes.extraSmall,
    onClick: (() -> Unit)? = null,
) {
    val cover = if (usePanoramaCover && coverRatio.floatValue <= RATIO_SWITCH_TO_PANORAMA) {
        ItemCover.Panorama
    } else {
        ItemCover.Book
    }
    AsyncImage(
        model = data,
        placeholder = ColorPainter(CoverPlaceholderColor),
        error = rememberResourceBitmapPainter(id = R.drawable.cover_error),
        contentDescription = contentDescription,
        onSuccess = { state ->
            val image = state.result.image
            if (image.width > 0) {
                coverRatio.floatValue = image.height.toFloat() / image.width
            }
        },
        modifier = modifier
            .aspectRatio(cover.ratio)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        contentScale = ContentScale.Crop,
    )
}
// FOX <--
