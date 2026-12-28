// FOX --> Chromecast, ported from Anikku (Apache-2.0)
package eu.kanade.tachiyomi.ui.player.cast.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.player.CastManager

@Composable
fun CastButton(
    castState: CastManager.CastState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (castState == CastManager.CastState.CONNECTED) {
                Icons.Default.CastConnected
            } else {
                Icons.Default.Cast
            },
            contentDescription = null,
            tint = LocalContentColor.current,
        )
    }
}
// FOX <--
