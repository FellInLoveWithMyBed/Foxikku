package tachiyomi.domain.entries.anime.model

// FOX --> merged entries, ported from Anikku/Komikku
data class MergedAnimeReference(
    // Tag identifier, unique
    val id: Long,

    // The anime where it grabs the updated anime info
    val isInfoAnime: Boolean,

    // If false the anime will not grab episode updates
    val getEpisodeUpdates: Boolean,

    // The mode in which the episodes are handled, only set in the main merge reference
    val episodeSortMode: Int,

    // Episode priority the deduplication uses
    val episodePriority: Int,

    // Set if you want it to download new episodes
    val downloadEpisodes: Boolean,

    // Merged anime this reference is attached to
    val mergeId: Long?,

    // Merged anime url this reference is attached to
    val mergeUrl: String,

    // Anime id included in the merge this reference is attached to
    val animeId: Long?,

    // Anime url included in the merge this reference is attached to
    val animeUrl: String,

    // Source of the anime that is merged into this merge
    val animeSourceId: Long,
) {
    companion object {
        const val EPISODE_SORT_NONE = 0
        const val EPISODE_SORT_PRIORITY = 1
        const val EPISODE_SORT_MOST_EPISODES = 2
        const val EPISODE_SORT_HIGHEST_EPISODE_NUMBER = 3
    }
}
// FOX <--
