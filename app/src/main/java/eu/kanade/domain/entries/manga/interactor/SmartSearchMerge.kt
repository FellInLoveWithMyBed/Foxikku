package eu.kanade.domain.entries.manga.interactor

import eu.kanade.domain.entries.manga.model.copyFrom
import eu.kanade.domain.entries.manga.model.toSManga
import exh.source.MERGED_SOURCE_ID
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.interactor.GetManga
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

        if (originalManga.source == MERGED_SOURCE_ID) {
            val children = getMergedReferencesById.await(originalMangaId)
            if (children.any { it.mangaSourceId == manga.source && it.mangaUrl == manga.url }) {
                return originalManga
            }

            val references = mutableListOf(
                MergedMangaReference(
                    id = -1,
                    isInfoManga = false,
                    getChapterUpdates = true,
                    chapterSortMode = 0,
                    chapterPriority = 0,
                    downloadChapters = true,
                    mergeId = originalManga.id,
                    mergeUrl = originalManga.url,
                    mangaId = manga.id,
                    mangaUrl = manga.url,
                    mangaSourceId = manga.source,
                ),
            )
            if (children.none { it.mangaSourceId == MERGED_SOURCE_ID }) {
                references += markerReference(originalManga)
            }
            insertMergedReference.awaitAll(references)
            return originalManga
        }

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
        if (existingManga != null) {
            mergedManga = existingManga
        } else {
            mergedManga = networkToLocalManga.await(mergedManga)
        }

        getMangaCategories.await(originalMangaId)
            .let { categories -> setMangaCategories.await(mergedManga.id, categories.map { it.id }) }

        insertMergedReference.awaitAll(
            listOf(
                MergedMangaReference(
                    id = -1,
                    isInfoManga = true,
                    getChapterUpdates = true,
                    chapterSortMode = 0,
                    chapterPriority = 0,
                    downloadChapters = true,
                    mergeId = mergedManga.id,
                    mergeUrl = mergedManga.url,
                    mangaId = originalManga.id,
                    mangaUrl = originalManga.url,
                    mangaSourceId = originalManga.source,
                ),
                MergedMangaReference(
                    id = -1,
                    isInfoManga = false,
                    getChapterUpdates = true,
                    chapterSortMode = 0,
                    chapterPriority = 0,
                    downloadChapters = true,
                    mergeId = mergedManga.id,
                    mergeUrl = mergedManga.url,
                    mangaId = manga.id,
                    mangaUrl = manga.url,
                    mangaSourceId = manga.source,
                ),
                markerReference(mergedManga),
            ),
        )
        return mergedManga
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
}
// FOX <--
