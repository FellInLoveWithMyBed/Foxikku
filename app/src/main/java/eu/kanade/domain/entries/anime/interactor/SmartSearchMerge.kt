package eu.kanade.domain.entries.anime.interactor

import eu.kanade.domain.entries.anime.model.copyFrom
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.tachiyomi.animesource.model.FetchType
import exh.source.MERGED_SOURCE_ID
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetMergedAnimeReferencesById
import tachiyomi.domain.entries.anime.interactor.InsertMergedAnimeReference
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.MergedAnimeReference
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> merged entries, ported from Anikku/Komikku (SmartSearchMerge)
class SmartSearchMerge(
    private val getAnime: GetAnime = Injekt.get(),
    private val getMergedAnimeReferencesById: GetMergedAnimeReferencesById = Injekt.get(),
    private val insertMergedAnimeReference: InsertMergedAnimeReference = Injekt.get(),
    private val networkToLocalAnime: NetworkToLocalAnime = Injekt.get(),
    private val getAnimeCategories: GetAnimeCategories = Injekt.get(),
    private val setAnimeCategories: SetAnimeCategories = Injekt.get(),
) {
    /**
     * Links [anime] to [originalAnimeId].
     *
     * @param originalAnimeId ID of an existing merged entry, or of the anime that will be the
     * first entry and the info entry of a new merged entry.
     * @param anime The anime to merge into the entry.
     */
    suspend fun smartSearchMerge(anime: Anime, originalAnimeId: Long): Anime {
        val originalAnime = getAnime.await(originalAnimeId)
            ?: throw IllegalArgumentException("Unknown anime $originalAnimeId")
        if (originalAnime.id == anime.id) return originalAnime

        if (originalAnime.source == MERGED_SOURCE_ID) {
            val children = getMergedAnimeReferencesById.await(originalAnimeId)
            if (children.any { it.animeSourceId == anime.source && it.animeUrl == anime.url }) {
                return originalAnime
            }

            val references = mutableListOf(
                MergedAnimeReference(
                    id = -1,
                    isInfoAnime = false,
                    getEpisodeUpdates = true,
                    episodeSortMode = 0,
                    episodePriority = 0,
                    downloadEpisodes = true,
                    mergeId = originalAnime.id,
                    mergeUrl = originalAnime.url,
                    animeId = anime.id,
                    animeUrl = anime.url,
                    animeSourceId = anime.source,
                ),
            )
            if (children.none { it.animeSourceId == MERGED_SOURCE_ID }) {
                references += markerReference(originalAnime)
            }
            insertMergedAnimeReference.awaitAll(references)
            return originalAnime
        }

        var mergedAnime = Anime.create()
            .copy(
                url = originalAnime.url,
                source = MERGED_SOURCE_ID,
            )
            .copyFrom(originalAnime.toSAnime())
            .copy(
                favorite = true,
                lastUpdate = originalAnime.lastUpdate,
                viewerFlags = originalAnime.viewerFlags,
                episodeFlags = originalAnime.episodeFlags,
                dateAdded = System.currentTimeMillis(),
                fetchType = FetchType.Episodes,
            )

        val existingAnime = getAnime.await(mergedAnime.url, mergedAnime.source)
        if (existingAnime != null) {
            mergedAnime = existingAnime
        } else {
            mergedAnime = networkToLocalAnime.await(mergedAnime)
        }

        getAnimeCategories.await(originalAnimeId)
            .let { categories -> setAnimeCategories.await(mergedAnime.id, categories.map { it.id }) }

        insertMergedAnimeReference.awaitAll(
            listOf(
                MergedAnimeReference(
                    id = -1,
                    isInfoAnime = true,
                    getEpisodeUpdates = true,
                    episodeSortMode = 0,
                    episodePriority = 0,
                    downloadEpisodes = true,
                    mergeId = mergedAnime.id,
                    mergeUrl = mergedAnime.url,
                    animeId = originalAnime.id,
                    animeUrl = originalAnime.url,
                    animeSourceId = originalAnime.source,
                ),
                MergedAnimeReference(
                    id = -1,
                    isInfoAnime = false,
                    getEpisodeUpdates = true,
                    episodeSortMode = 0,
                    episodePriority = 0,
                    downloadEpisodes = true,
                    mergeId = mergedAnime.id,
                    mergeUrl = mergedAnime.url,
                    animeId = anime.id,
                    animeUrl = anime.url,
                    animeSourceId = anime.source,
                ),
                markerReference(mergedAnime),
            ),
        )
        return mergedAnime
    }

    private fun markerReference(mergedAnime: Anime): MergedAnimeReference {
        return MergedAnimeReference(
            id = -1,
            isInfoAnime = false,
            getEpisodeUpdates = false,
            episodeSortMode = 0,
            episodePriority = -1,
            downloadEpisodes = false,
            mergeId = mergedAnime.id,
            mergeUrl = mergedAnime.url,
            animeId = mergedAnime.id,
            animeUrl = mergedAnime.url,
            animeSourceId = MERGED_SOURCE_ID,
        )
    }
}
// FOX <--
