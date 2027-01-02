/*
 * Foxikku - Parents guide and cast section for the anime details screen.
 *
 * The data model and severity mapping are ported from Nuvio:
 * https://github.com/NuvioMedia/NuvioMobile
 * (composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/ParentalGuideRepository.kt)
 * and https://github.com/NuvioMedia/NuvioTV
 * (app/src/main/java/com/nuvio/tv/data/repository/ParentalGuideRepository.kt).
 *
 * Nuvio is free software, licensed under the GNU General Public License v3.0.
 * Foxikku is free software, licensed under the GNU General Public License v3.0.
 * See <https://www.gnu.org/licenses/>.
 */

package eu.kanade.presentation.entries.anime.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.data.guide.AnimeGuide
import eu.kanade.tachiyomi.data.guide.AnimeGuideRepository
import eu.kanade.tachiyomi.data.guide.CastMember
import eu.kanade.tachiyomi.data.guide.GuideSeverity
import eu.kanade.tachiyomi.data.guide.GuideTopic
import eu.kanade.tachiyomi.data.guide.ParentsGuide
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.cast
import tachiyomi.i18n.fox.guide_alcohol_drugs
import tachiyomi.i18n.fox.guide_frightening
import tachiyomi.i18n.fox.guide_nudity
import tachiyomi.i18n.fox.guide_profanity
import tachiyomi.i18n.fox.guide_violence
import tachiyomi.i18n.fox.parents_guide
import tachiyomi.i18n.fox.rating_mild
import tachiyomi.i18n.fox.rating_moderate
import tachiyomi.i18n.fox.rating_none
import tachiyomi.i18n.fox.rating_severe
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private val CAST_PHOTO_SIZE = 72.dp
private val CAST_CARD_WIDTH = 96.dp

@Composable
fun AnimeGuideSection(
    animeTitle: String,
    yearHint: Int?,
    modifier: Modifier = Modifier,
) {
    val repository = remember { Injekt.get<AnimeGuideRepository>() }
    val guide by produceState<AnimeGuide?>(initialValue = null, animeTitle, yearHint) {
        value = if (animeTitle.isBlank()) {
            null
        } else {
            repository.getGuide(animeTitle, yearHint)
        }
    }
    val data = guide ?: return
    if (data.isEmpty) return

    Column(modifier = modifier) {
        data.parentsGuide?.let { ParentsGuideBlock(it) }
        if (data.cast.isNotEmpty()) {
            CastBlock(data.cast)
        }
    }
}

@Composable
private fun ParentsGuideBlock(guide: ParentsGuide) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MaterialTheme.padding.small)
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(FXMR.strings.parents_guide),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(MaterialTheme.padding.extraSmall))
        GuideTopic.entries.forEach { topic ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = topicLabel(topic),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val severity = guide.severity(topic)
                Text(
                    text = severityLabel(severity),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = severityColor(severity),
                )
            }
        }
    }
}

@Composable
private fun CastBlock(cast: List<CastMember>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MaterialTheme.padding.medium),
    ) {
        Text(
            text = stringResource(FXMR.strings.cast),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(MaterialTheme.padding.small))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            items(cast, key = { it.name }) { member ->
                CastCard(member)
            }
        }
    }
}

@Composable
private fun CastCard(member: CastMember) {
    Column(modifier = Modifier.width(CAST_CARD_WIDTH)) {
        Box(
            modifier = Modifier
                .size(CAST_PHOTO_SIZE)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (member.photoUrl != null) {
                AsyncImage(
                    model = member.photoUrl,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(Modifier.height(MaterialTheme.padding.extraSmall))
        Text(
            text = member.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!member.character.isNullOrBlank()) {
            Text(
                text = member.character,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun topicLabel(topic: GuideTopic): String = stringResource(
    when (topic) {
        GuideTopic.NUDITY -> FXMR.strings.guide_nudity
        GuideTopic.VIOLENCE -> FXMR.strings.guide_violence
        GuideTopic.PROFANITY -> FXMR.strings.guide_profanity
        GuideTopic.ALCOHOL_DRUGS -> FXMR.strings.guide_alcohol_drugs
        GuideTopic.FRIGHTENING -> FXMR.strings.guide_frightening
    },
)

@Composable
internal fun severityLabel(severity: GuideSeverity): String = stringResource(
    when (severity) {
        GuideSeverity.NONE -> FXMR.strings.rating_none
        GuideSeverity.MILD -> FXMR.strings.rating_mild
        GuideSeverity.MODERATE -> FXMR.strings.rating_moderate
        GuideSeverity.SEVERE -> FXMR.strings.rating_severe
    },
)

@Composable
internal fun severityColor(severity: GuideSeverity) = when (severity) {
    GuideSeverity.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    GuideSeverity.MILD -> MaterialTheme.colorScheme.primary
    GuideSeverity.MODERATE -> MaterialTheme.colorScheme.tertiary
    GuideSeverity.SEVERE -> MaterialTheme.colorScheme.error
}
