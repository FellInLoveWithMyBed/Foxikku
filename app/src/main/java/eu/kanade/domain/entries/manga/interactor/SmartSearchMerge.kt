package eu.kanade.domain.entries.manga.interactor

import eu.kanade.domain.entries.manga.model.copyFrom
import eu.kanade.domain.entries.manga.model.toSManga
import exh.source.MERGED_SOURCE_ID
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.GetMergedIdByMangaId
import tachiyomi.domain.entries.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.entries.manga.interactor.InsertMergedReference
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MergedMangaReference
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> merged entries, ported from Komikku (SmartSearchMerge)
class SmartSearchMerge(
    private val getManga: GetManga = Injekt.get(),
    private val getMergedIdByMangaId: GetMergedIdByMangaId = Injekt.get(),
    private val getMergedReferencesById: GetMergedReferencesById = Injekt.get(),
    private val insertMergedReference: InsertMergedReference = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val getMangaCategories: GetMangaCategories = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
) {
    /**
     * Links [manga] to [originalMangaId].
     *
     * @param originalMangaId ID of an existing merged entry, or of the manga that will be the
     * first entry and the info entry of a new merged entry.
     * @param manga The manga to merge into the entry.
     */
    suspend fun smartSearchMerge(manga: Manga, originalMangaId: Long): Manga {
        val originalManga = getManga.await(originalMangaId)
            ?: throw IllegalArgumentException("Unknown manga $originalMangaId")
        if (originalManga.id == manga.id) return originalManga

        // FOX --> a child of a merge keeps its real source, so find the merge that owns it
        val originalMerge = if (originalManga.source == MERGED_SOURCE_ID) {
            originalManga
        } else {
            getMergedIdByMangaId.await(originalManga.id)?.let { getManga.await(it) }
        }
        val duplicateMerge = if (manga.source == MERGED_SOURCE_ID) {
            manga
        } else {
            getMergedIdByMangaId.await(manga.id)?.let { getManga.await(it) }
        }
        val targetMerge = originalMerge ?: duplicateMerge
        if (targetMerge != null) {
            // a child that already belongs to another merge must not join a second merge
            val childToAdd = when {
                originalMerge == null && duplicateMerge != null -> originalManga
                duplicateMerge == null || duplicateMerge.id == originalMerge?.id -> manga
                else -> null
            }
            if (childToAdd != null) {
                val references = planMergedReferences(
                    existing = getMergedReferencesById.await(targetMerge.id),
                    mergedManga = targetMerge,
                    mangas = listOf(childToAdd),
                    infoMangaId = null,
                )
                if (references.isNotEmpty()) {
                    insertMergedReference.awaitAll(references)
                }
            }
            return targetMerge
        }
        // FOX <--

        var mergedManga = Manga.create()
            .copy(
                url = originalManga.url,
                ogTitle = originalManga.title,
                source = MERGED_SOURCE_ID,
            )
            .copyFrom(originalManga.toSManga())
            .copy(
                ogThumbnailUrl = originalManga.thumbnailUrl,
                favorite = true,
                lastUpdate = originalManga.lastUpdate,
                viewerFlags = originalManga.viewerFlags,
                chapterFlags = originalManga.chapterFlags,
                dateAdded = System.currentTimeMillis(),
            )

        val existingManga = getManga.await(mergedManga.url, mergedManga.source)
        val existingReferences = if (existingManga != null) {
            mergedManga = existingManga
            getMergedReferencesById.await(existingManga.id)
        } else {
            mergedManga = networkToLocalManga.await(mergedManga)
            emptyList()
        }

        getMangaCategories.await(originalMangaId)
            .let { categories -> setMangaCategories.await(mergedManga.id, categories.map { it.id }) }

        insertMergedReference.awaitAll(
            planMergedReferences(
                existing = existingReferences,
                mergedManga = mergedManga,
                mangas = listOf(originalManga, manga),
                infoMangaId = originalManga.id,
            ),
        )
        return mergedManga
    }
}

// FOX --> merged entries: rows to add for [mangas], skipping children already in the merge
internal fun planMergedReferences(
    existing: List<MergedMangaReference>,
    mergedManga: Manga,
    mangas: List<Manga>,
    infoMangaId: Long?,
): List<MergedMangaReference> {
    val knownIds = existing.mapNotNull { it.mangaId }.toSet()
    val knownUrls = existing.map { it.mangaSourceId to it.mangaUrl }.toSet()
    val references = mangas
        .filterNot { it.id in knownIds || (it.source to it.url) in knownUrls }
        .map { manga ->
            MergedMangaReference(
                id = -1,
                isInfoManga = manga.id == infoMangaId,
                getChapterUpdates = true,
                chapterSortMode = 0,
                chapterPriority = 0,
                downloadChapters = true,
                mergeId = mergedManga.id,
                mergeUrl = mergedManga.url,
                mangaId = manga.id,
                mangaUrl = manga.url,
                mangaSourceId = manga.source,
            )
        }
        .toMutableList()
    if (references.isEmpty()) return references
    if (existing.none { it.mangaSourceId == MERGED_SOURCE_ID } &&
        references.none { it.mangaSourceId == MERGED_SOURCE_ID }
    ) {
        references += markerReference(mergedManga)
    }
    return references
}

private fun markerReference(mergedManga: Manga): MergedMangaReference {
    return MergedMangaReference(
        id = -1,
        isInfoManga = false,
        getChapterUpdates = false,
        chapterSortMode = 0,
        chapterPriority = -1,
        downloadChapters = false,
        mergeId = mergedManga.id,
        mergeUrl = mergedManga.url,
        mangaId = mergedManga.id,
        mangaUrl = mergedManga.url,
        mangaSourceId = MERGED_SOURCE_ID,
    )
}
// FOX <--
