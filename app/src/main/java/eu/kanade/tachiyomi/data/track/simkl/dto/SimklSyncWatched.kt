package eu.kanade.tachiyomi.data.track.simkl.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SimklSyncWatched(
    val result: Boolean?,
    // FOX --> Simkl last watched time fix (Anikku v0.2.1)
    @SerialName("last_watched_at")
    val lastWatchedAt: String?,
    // FOX <--
    val list: String?,
)
