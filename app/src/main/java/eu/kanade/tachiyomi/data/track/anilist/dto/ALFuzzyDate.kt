package eu.kanade.tachiyomi.data.track.anilist.dto

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

@Serializable
data class ALFuzzyDate(
    val year: Int?,
    val month: Int?,
    val day: Int?,
) {
    fun toEpochMilli(): Long {
        // FOX --> AniList allows year-only dates; treat a missing year as unknown (Ranger round 7 L3)
        val year = year ?: return 0L
        val month = month ?: 1
        val day = day ?: 1
        // FOX <--
        return try {
            LocalDate.of(year, month, day)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            0L
        }
    }
}
