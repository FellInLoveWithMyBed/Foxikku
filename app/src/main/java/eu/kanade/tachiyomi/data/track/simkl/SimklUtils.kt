package eu.kanade.tachiyomi.data.track.simkl

import eu.kanade.tachiyomi.data.database.models.anime.AnimeTrack
import eu.kanade.tachiyomi.data.track.unknownTrackerStatus

// FOX --> unknown status falls back to plan to watch instead of throwing (Ranger round 7 L4)
fun AnimeTrack.toSimklStatus() = when (status) {
    Simkl.WATCHING -> "watching"
    Simkl.COMPLETED -> "completed"
    Simkl.ON_HOLD -> "hold"
    Simkl.NOT_INTERESTING -> "notinteresting"
    Simkl.PLAN_TO_WATCH -> "plantowatch"
    else -> "plantowatch"
}

fun toTrackStatus(status: String) = when (status) {
    "watching" -> Simkl.WATCHING
    "completed" -> Simkl.COMPLETED
    "hold" -> Simkl.ON_HOLD
    "dropped", "notinteresting" -> Simkl.NOT_INTERESTING
    "plantowatch" -> Simkl.PLAN_TO_WATCH
    else -> unknownTrackerStatus(status, Simkl.PLAN_TO_WATCH)
}
