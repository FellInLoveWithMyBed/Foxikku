package eu.kanade.tachiyomi.data.track.kitsu

import eu.kanade.tachiyomi.data.database.models.anime.AnimeTrack
import eu.kanade.tachiyomi.data.database.models.manga.MangaTrack

// FOX --> unknown status falls back to planned instead of throwing (Ranger round 8 L2)
fun MangaTrack.toApiStatus() = when (status) {
    Kitsu.READING -> "current"
    Kitsu.COMPLETED -> "completed"
    Kitsu.ON_HOLD -> "on_hold"
    Kitsu.DROPPED -> "dropped"
    Kitsu.PLAN_TO_READ -> "planned"
    else -> "planned"
}

fun AnimeTrack.toApiStatus() = when (status) {
    Kitsu.WATCHING -> "current"
    Kitsu.COMPLETED -> "completed"
    Kitsu.ON_HOLD -> "on_hold"
    Kitsu.DROPPED -> "dropped"
    Kitsu.PLAN_TO_WATCH -> "planned"
    else -> "planned"
}

fun MangaTrack.toApiScore(): String? {
    return if (score > 0) (score * 2).toInt().toString() else null
}

fun AnimeTrack.toApiScore(): String? {
    return if (score > 0) (score * 2).toInt().toString() else null
}
