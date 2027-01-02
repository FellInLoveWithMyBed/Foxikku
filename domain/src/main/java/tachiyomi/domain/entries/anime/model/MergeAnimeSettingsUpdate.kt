package tachiyomi.domain.entries.anime.model

// FOX --> merged entries, ported from Anikku/Komikku
data class MergeAnimeSettingsUpdate(
    val id: Long,
    val isInfoAnime: Boolean?,
    val getEpisodeUpdates: Boolean?,
    val episodePriority: Int?,
    val downloadEpisodes: Boolean?,
    val episodeSortMode: Int?,
)
// FOX <--
