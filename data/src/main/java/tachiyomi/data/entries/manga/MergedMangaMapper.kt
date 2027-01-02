package tachiyomi.data.entries.manga

import tachiyomi.domain.entries.manga.model.MergedMangaReference

// FOX --> merged entries, ported from Komikku
object MergedMangaMapper {
    fun map(
        id: Long,
        isInfoManga: Boolean,
        getChapterUpdates: Boolean,
        chapterSortMode: Long,
        chapterPriority: Long,
        downloadChapters: Boolean,
        mergeId: Long,
        mergeUrl: String,
        mangaId: Long?,
        mangaUrl: String,
        mangaSourceId: Long,
    ): MergedMangaReference {
        return MergedMangaReference(
            id = id,
            isInfoManga = isInfoManga,
            getChapterUpdates = getChapterUpdates,
            chapterSortMode = chapterSortMode.toInt(),
            chapterPriority = chapterPriority.toInt(),
            downloadChapters = downloadChapters,
            mergeId = mergeId,
            mergeUrl = mergeUrl,
            mangaId = mangaId,
            mangaUrl = mangaUrl,
            mangaSourceId = mangaSourceId,
        )
    }
}
// FOX <--
