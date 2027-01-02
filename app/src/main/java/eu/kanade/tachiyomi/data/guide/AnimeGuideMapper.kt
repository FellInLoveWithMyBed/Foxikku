/*
 * Foxikku - Mapping and match logic for the parents guide and cast.
 *
 * The severity resolution is ported from Nuvio:
 * https://github.com/NuvioMedia/NuvioMobile
 * (composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/ParentalGuideRepository.kt).
 *
 * Nuvio is free software, licensed under the GNU General Public License v3.0.
 * Foxikku is free software, licensed under the GNU General Public License v3.0.
 * See <https://www.gnu.org/licenses/>.
 */

package eu.kanade.tachiyomi.data.guide

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs

private val nonAlphanumeric = Regex("[^a-z0-9]+")
private val allowedTitleTypes = setOf("tvseries", "tvminiseries", "movie", "tvmovie", "tvspecial")
private const val MAX_CAST = 20
private const val EXTRA_VOICES = "additional voices"

internal fun mapParentsGuideResponse(response: ParentsGuideResponse): ParentsGuide? {
    if (response.parentsGuide.isEmpty()) return null
    return mapParentsGuideCategories(response.parentsGuide)
}

internal fun mapParentsGuideCategories(categories: List<ParentsGuideCategory>): ParentsGuide {
    val byCategory = categories.associateBy { it.category.uppercase() }
    return ParentsGuide(
        nudity = resolveSeverity(byCategory["SEXUAL_CONTENT"]?.severityBreakdowns),
        violence = resolveSeverity(byCategory["VIOLENCE"]?.severityBreakdowns),
        profanity = resolveSeverity(byCategory["PROFANITY"]?.severityBreakdowns),
        alcoholDrugs = resolveSeverity(byCategory["ALCOHOL_DRUGS"]?.severityBreakdowns),
        frightening = resolveSeverity(byCategory["FRIGHTENING_INTENSE_SCENES"]?.severityBreakdowns),
    )
}

internal fun resolveSeverity(breakdowns: List<SeverityBreakdown>?): GuideSeverity {
    if (breakdowns.isNullOrEmpty()) return GuideSeverity.NONE
    val noneVotes = breakdowns
        .firstOrNull { it.severityLevel.equals("none", ignoreCase = true) }
        ?.voteCount ?: 0
    val dominant = breakdowns
        .filter { !it.severityLevel.equals("none", ignoreCase = true) }
        .maxByOrNull { it.voteCount }
    if (dominant == null || dominant.voteCount <= noneVotes) return GuideSeverity.NONE
    return when (dominant.severityLevel.lowercase()) {
        "mild" -> GuideSeverity.MILD
        "moderate" -> GuideSeverity.MODERATE
        "severe" -> GuideSeverity.SEVERE
        else -> GuideSeverity.NONE
    }
}

internal fun mapCreditsResponse(response: CreditsResponse): List<CastMember> {
    return response.credits
        .asSequence()
        .filter { it.category.equals("actor", ignoreCase = true) || it.category.equals("actress", ignoreCase = true) }
        .mapNotNull { credit ->
            val name = credit.name?.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val characters = credit.characters.orEmpty()
                .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
            if (characters.isNotEmpty() && characters.all { it.equals(EXTRA_VOICES, ignoreCase = true) }) {
                return@mapNotNull null
            }
            CastMember(
                name = name,
                character = characters.joinToString(", ").takeIf { it.isNotEmpty() },
                photoUrl = credit.name.primaryImage?.url?.takeIf { it.isNotBlank() },
            )
        }
        .distinctBy { it.name.lowercase() }
        .take(MAX_CAST)
        .toList()
}

internal fun normalizeTitle(title: String): String {
    return title.lowercase()
        .replace(nonAlphanumeric, " ")
        .trim()
}

/**
 * Find a confident IMDb id for the anime title and year hint.
 * Returns null when the match is missing or ambiguous.
 */
internal fun matchImdbId(
    queryTitle: String,
    year: Int?,
    candidates: List<ImdbTitle>,
): String? {
    val query = normalizeTitle(queryTitle)
    if (query.isEmpty()) return null

    val exact = candidates.filter { candidate ->
        if (candidate.id.isBlank()) return@filter false
        val type = candidate.type?.lowercase()
        val typeAllowed = type == null || type in allowedTitleTypes
        typeAllowed &&
            (
                normalizeTitle(candidate.primaryTitle) == query ||
                    normalizeTitle(candidate.originalTitle.orEmpty()) == query
                )
    }
    if (exact.isEmpty()) return null

    val matching = if (year != null) {
        exact.filter { it.matchesYear(year) }
    } else {
        exact
    }
    if (matching.isEmpty()) return null

    val ids = matching.map { it.id }.distinct()
    return ids.singleOrNull()
}

private fun ImdbTitle.matchesYear(year: Int): Boolean {
    val start = startYear ?: return false
    val end = endYear
    return if (end != null && end > start) {
        year in start..end
    } else {
        abs(year - start) <= 1
    }
}

/** Year hint from an episode upload date. Handles seconds and milliseconds. */
internal fun yearFromTimestamp(timestamp: Long?): Int? {
    val value = timestamp?.takeIf { it > 0 } ?: return null
    val millis = if (value < 100_000_000_000L) value * 1000L else value
    return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).year
}
