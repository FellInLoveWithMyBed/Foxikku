/*
 * Foxikku - Parents guide overlay for the player.
 *
 * The data model and severity mapping are ported from Nuvio:
 * https://github.com/NuvioMedia/NuvioMobile
 * (composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/ParentalGuideRepository.kt).
 *
 * Nuvio is free software, licensed under the GNU General Public License v3.0.
 * Foxikku is free software, licensed under the GNU General Public License v3.0.
 * See <https://www.gnu.org/licenses/>.
 */

package eu.kanade.tachiyomi.ui.player.controls.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.entries.anime.components.topicLabel
import eu.kanade.tachiyomi.data.guide.AnimeGuideRepository
import eu.kanade.tachiyomi.data.guide.GuideSeverity
import eu.kanade.tachiyomi.data.guide.GuideTopic
import eu.kanade.tachiyomi.data.guide.ParentsGuide
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.parents_guide
import tachiyomi.i18n.fox.rating_mild
import tachiyomi.i18n.fox.rating_moderate
import tachiyomi.i18n.fox.rating_none
import tachiyomi.i18n.fox.rating_severe
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun PlayerParentsGuideOverlay(
    animeTitle: String,
    yearHint: Int?,
    modifier: Modifier = Modifier,
) {
    val repository = remember { Injekt.get<AnimeGuideRepository>() }
    val guide by produceState<ParentsGuide?>(initialValue = null, animeTitle, yearHint) {
        value = if (animeTitle.isBlank()) {
            null
        } else {
            repository.getParentsGuide(animeTitle, yearHint)
        }
    }
    val data = guide ?: return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Column {
            Text(
                text = stringResource(FXMR.strings.parents_guide),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GuideTopic.entries.forEach { topic ->
                    val severity = data.severity(topic)
                    Text(
                        text = "${topicLabel(topic)}: ${severityLabel(severity)}",
                        color = severityColor(severity),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun severityLabel(severity: GuideSeverity): String = stringResource(
    when (severity) {
        GuideSeverity.NONE -> FXMR.strings.rating_none
        GuideSeverity.MILD -> FXMR.strings.rating_mild
        GuideSeverity.MODERATE -> FXMR.strings.rating_moderate
        GuideSeverity.SEVERE -> FXMR.strings.rating_severe
    },
)

private fun severityColor(severity: GuideSeverity) = when (severity) {
    GuideSeverity.NONE -> Color.White.copy(alpha = 0.75f)
    GuideSeverity.MILD -> Color(0xFF81C784)
    GuideSeverity.MODERATE -> Color(0xFFFFB74D)
    GuideSeverity.SEVERE -> Color(0xFFE57373)
}
