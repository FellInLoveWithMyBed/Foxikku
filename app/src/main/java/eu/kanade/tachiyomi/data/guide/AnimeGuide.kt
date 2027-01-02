/*
 * Foxikku - Parents guide and cast models.
 *
 * Ported from Nuvio:
 * https://github.com/NuvioMedia/NuvioMobile
 * (composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/ParentalGuideRepository.kt)
 * and https://github.com/NuvioMedia/NuvioTV
 * (app/src/main/java/com/nuvio/tv/core/tmdb/TmdbMetadataService.kt cast mapping).
 *
 * Nuvio is free software, licensed under the GNU General Public License v3.0.
 * Foxikku is free software, licensed under the GNU General Public License v3.0.
 * See <https://www.gnu.org/licenses/>.
 */

package eu.kanade.tachiyomi.data.guide

enum class GuideSeverity {
    NONE,
    MILD,
    MODERATE,
    SEVERE,
}

enum class GuideTopic {
    NUDITY,
    VIOLENCE,
    PROFANITY,
    ALCOHOL_DRUGS,
    FRIGHTENING,
}

data class ParentsGuide(
    val nudity: GuideSeverity = GuideSeverity.NONE,
    val violence: GuideSeverity = GuideSeverity.NONE,
    val profanity: GuideSeverity = GuideSeverity.NONE,
    val alcoholDrugs: GuideSeverity = GuideSeverity.NONE,
    val frightening: GuideSeverity = GuideSeverity.NONE,
) {
    fun severity(topic: GuideTopic): GuideSeverity = when (topic) {
        GuideTopic.NUDITY -> nudity
        GuideTopic.VIOLENCE -> violence
        GuideTopic.PROFANITY -> profanity
        GuideTopic.ALCOHOL_DRUGS -> alcoholDrugs
        GuideTopic.FRIGHTENING -> frightening
    }
}

data class CastMember(
    val name: String,
    val character: String?,
    val photoUrl: String?,
)

data class AnimeGuide(
    val parentsGuide: ParentsGuide?,
    val cast: List<CastMember>,
) {
    val isEmpty: Boolean
        get() = parentsGuide == null && cast.isEmpty()
}
