package eu.kanade.domain.entries.anime.interactor

import eu.kanade.domain.entries.anime.model.copyFrom
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.tachiyomi.animesource.model.FetchType
import exh.source.MERGED_SOURCE_ID
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetMergedAnimeReferencesById
import tachiyomi.domain.entries.anime.interactor.GetMergedIdByAnimeId
import tachiyomi.domain.entries.anime.interactor.InsertMergedAnimeReference
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.MergedAnimeReference
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> merged entries, ported from Anikku/Komikku (SmartSearchMerge)
class SmartSearchMerge(
    private val getAnime: GetAnime = Injekt.get(),
    private val getMergedIdByAnimeId: GetMergedIdByAnimeId = Injekt.get(),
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

        // FOX --> a child of a merge keeps its real source, so find the merge that owns it
        val originalMerge = if (originalAnime.source == MERGED_SOURCE_ID) {
            originalAnime
        } else {
            getMergedIdByAnimeId.await(originalAnime.id)?.let { getAnime.await(it) }
        }
        val duplicateMerge = if (anime.source == MERGED_SOURCE_ID) {
            anime
        } else {
            getMergedIdByAnimeId.await(anime.id)?.let { getAnime.await(it) }
        }
        val targetMerge = originalMerge ?: duplicateMerge
        if (targetMerge != null) {
            // a child that already belongs to another merge must not join a second merge
            val childToAdd = when {
                originalMerge == null && duplicateMerge != null -> originalAnime
                duplicateMerge == null || duplicateMerge.id == originalMerge?.id -> anime
                else -> null
            }
            if (childToAdd != null) {
                val references = planMergedReferences(
                    existing = getMergedAnimeReferencesById.await(targetMerge.id),
                    mergedAnime = targetMerge,
                    animes = listOf(childToAdd),
                    infoAnimeId = null,
                )
                if (references.isNotEmpty()) {
                    insertMergedAnimeReference.awaitAll(references)
                }
            }
            return targetMerge
        }
        // FOX <--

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
        val existingReferences = if (existingAnime != null) {
            mergedAnime = existingAnime
            getMergedAnimeReferencesById.await(existingAnime.id)
        } else {
            mergedAnime = networkToLocalAnime.await(mergedAnime)
            emptyList()
        }

        getAnimeCategories.await(originalAnimeId)
            .let { categories -> setAnimeCategories.await(mergedAnime.id, categories.map { it.id }) }

        insertMergedAnimeReference.awaitAll(
            planMergedReferences(
                existing = existingReferences,
                mergedAnime = mergedAnime,
                animes = listOf(originalAnime, anime),
                infoAnimeId = originalAnime.id,
            ),
        )
        return mergedAnime
    }
}

// FOX --> merged entries: rows to add for [animes], skipping children already in the merge
internal fun planMergedReferences(
    existing: List<MergedAnimeReference>,
    mergedAnime: Anime,
    animes: List<Anime>,
    infoAnimeId: Long?,
): List<MergedAnimeReference> {
    val knownIds = existing.mapNotNull { it.animeId }.toSet()
    val knownUrls = existing.map { it.animeSourceId to it.animeUrl }.toSet()
    val references = animes
        .filterNot { it.id in knownIds || (it.source to it.url) in knownUrls }
        .map { anime ->
            MergedAnimeReference(
                id = -1,
                isInfoAnime = anime.id == infoAnimeId,
                getEpisodeUpdates = true,
                episodeSortMode = 0,
                episodePriority = 0,
                downloadEpisodes = true,
                mergeId = mergedAnime.id,
                mergeUrl = mergedAnime.url,
                animeId = anime.id,
                animeUrl = anime.url,
                animeSourceId = anime.source,
            )
        }
        .toMutableList()
    if (references.isEmpty()) return references
    if (existing.none { it.animeSourceId == MERGED_SOURCE_ID } &&
        references.none { it.animeSourceId == MERGED_SOURCE_ID }
    ) {
        references += markerReference(mergedAnime)
    }
    return references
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
// FOX <--
